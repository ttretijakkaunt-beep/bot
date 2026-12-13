package com.heartstrings.quest;

import com.heartstrings.Girls;
import com.heartstrings.Heartstrings;
import com.heartstrings.ModEntities;
import com.heartstrings.ModItems;
import com.heartstrings.data.HeartAttachments;
import com.heartstrings.data.HeartData;
import com.heartstrings.entity.GirlEntity;
import com.heartstrings.net.ModPayloads;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.Level;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/**
 * Серверная логика квестов и появления девушек.
 * Тикает каждый тик сервера: старение игроков, спавн, проверка шагов,
 * бонусы за брак и периодическая синхронизация HUD.
 */
public final class QuestManager {
	private static int tickCounter = 0;

	private QuestManager() {
	}

	// ============================ тик ============================

	public static void tick(MinecraftServer server) {
		boolean periodic = (++tickCounter % 100 == 0);

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			HeartData data = HeartAttachments.get(player);
			data.bumpAge();

			checkSpawns(player, data);
			checkActiveQuest(player, data, periodic);
			checkQuips(player, data);
			applyMarriageBuff(player, data);
		}
	}

	// ================= появление девушек =================

	private static void checkSpawns(ServerPlayer player, HeartData data) {
		for (int i = 0; i < Girls.COUNT; i++) {
			if (data.getSpawned(i)) {
				continue;
			}
			if (data.getAge() < Heartstrings.SPAWN_DAYS[i] * 24000L) {
				continue;
			}
			data.setSpawned(i);

			if (!(player.level() instanceof ServerLevel level)) {
				continue;
			}

			int mask = HeartAttachments.getWorldMask(level);
			boolean exists = (mask & (1 << i)) != 0;
			if (!exists) {
				spawnGirl(level, player, i);
				HeartAttachments.setWorldMask(level, mask | (1 << i));
			}

			player.displayClientMessage(Component.translatable("heartstrings.spawned", Girls.name(i)), false);
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 1.1F);
		}
	}

	public static void spawnGirl(ServerLevel level, ServerPlayer player, int index) {
		RandomSource random = RandomSource.create();
		double angle = random.nextDouble() * Math.PI * 2.0;
		double distance = 8.0 + random.nextDouble() * 12.0;
		int x = Mth.floor(player.getX() + Math.cos(angle) * distance);
		int z = Mth.floor(player.getZ() + Math.sin(angle) * distance);
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);

		GirlEntity girl = new GirlEntity(ModEntities.GIRL, level);
		girl.setGirlIndex(index);
		girl.setCustomName(Girls.name(index));
		girl.setCustomNameVisible(true);
		girl.setPersistenceRequired();
		girl.snapTo(x + 0.5, y, z + 0.5, random.nextFloat() * 360.0F, 0.0F);
		level.addFreshEntity(girl);

		level.sendParticles(ParticleTypes.HEART,
			girl.getX(), girl.getY() + 2.0, girl.getZ(), 12, 0.4, 0.4, 0.4, 0.05);
		Heartstrings.LOGGER.info("Девушка {} появилась на {}, {}, {}", Girls.key(index), x, y, z);
	}

	// ================= активный квест =================

	private static void checkActiveQuest(ServerPlayer player, HeartData data, boolean periodic) {
		int girlIndex = data.getQuestGirl();
		if (girlIndex < 0) {
			return;
		}

		Quests.Quest quest = Quests.get(girlIndex, data.getQuestChapter());
		if (data.isQuestReady()) {
			return;
		}
		if (data.getQuestStep() >= quest.steps().size()) {
			data.setQuestReady(true);
			sync(player);
			return;
		}

		Quests.Step step = quest.steps().get(data.getQuestStep());
		switch (step.type()) {
			case "reach" -> {
				double dx = player.getX() - data.getQuestX();
				double dz = player.getZ() - data.getQuestZ();
				if (dx * dx + dz * dz <= 20.0 * 20.0) {
					player.displayClientMessage(Component.translatable("heartstrings.quest.arrived"), true);
					advance(player, data, null);
				}
			}
			case "wait" -> {
				if (data.getAge() >= data.getQuestStart() + step.count()) {
					player.displayClientMessage(Component.translatable("heartstrings.quest.step_done"), true);
					advance(player, data, null);
				}
			}
			case "collect" -> {
				// Количество предметов в инвентаре может меняться — периодически обновляем HUD.
				if (periodic) {
					sync(player);
				}
			}
			default -> {
			}
		}
	}

	// ================= боевые шаги =================

	public static void onKill(ServerPlayer player, LivingEntity killed) {
		HeartData data = HeartAttachments.get(player);
		int girlIndex = data.getQuestGirl();
		if (girlIndex < 0 || data.isQuestReady()) {
			return;
		}

		Quests.Quest quest = Quests.get(girlIndex, data.getQuestChapter());
		if (data.getQuestStep() >= quest.steps().size()) {
			return;
		}
		Quests.Step step = quest.steps().get(data.getQuestStep());
		if (!"kill".equals(step.type())) {
			return;
		}

		var killedId = BuiltInRegistries.ENTITY_TYPE.getKey(killed.getType());
		if (killedId == null || !step.target().equals(killedId.toString())) {
			return;
		}

		int count = data.getQuestCount() + 1;
		data.setQuestCount(count);
		if (count >= step.count()) {
			player.displayClientMessage(Component.translatable("heartstrings.quest.step_done"), true);
			advance(player, data, null);
		} else {
			sync(player);
		}
	}

	// ================= управление квестом =================

	/** Начать следующую доступную главу для девушки. */
	public static void startQuest(ServerPlayer player, GirlEntity girl) {
		HeartData data = HeartAttachments.get(player);
		int index = girl.getGirlIndex();
		int chapter = data.getStage(index);

		data.setQuestGirl(index);
		data.setQuestChapter(chapter);
		data.setQuestStep(0);
		data.setQuestCount(0);
		data.setQuestReady(false);
		activateStep(player, data, Quests.get(index, chapter).steps().get(0), girl);
		sync(player);
	}

	/** Завершить главу: награда близости, для финальной главы — медальон. */
	public static void completeQuest(ServerPlayer player, GirlEntity girl) {
		HeartData data = HeartAttachments.get(player);
		int index = girl.getGirlIndex();
		int chapter = data.getQuestChapter();
		Quests.Quest quest = Quests.get(index, chapter);

		data.addAffinity(index, quest.reward());
		data.setStage(index, chapter + 1);

		if (chapter == Quests.CHAPTERS - 1) {
			player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.MEDALLION));
			player.playSound(SoundEvents.PLAYER_LEVELUP, 1.0F, 1.0F);
			if (player.level() instanceof ServerLevel level) {
				level.sendParticles(ParticleTypes.HEART,
					player.getX(), player.getY() + 1.5, player.getZ(), 20, 0.5, 0.5, 0.5, 0.05);
			}
		}

		data.clearQuest();
		sync(player);
	}

	/** Шаг «поговорить» завершается при выборе диалога; для остальных типов — по условию. */
	public static boolean tryTalkStep(ServerPlayer player) {
		HeartData data = HeartAttachments.get(player);
		int girlIndex = data.getQuestGirl();
		if (girlIndex < 0 || data.isQuestReady()) {
			return false;
		}
		Quests.Quest quest = Quests.get(girlIndex, data.getQuestChapter());
		if (data.getQuestStep() >= quest.steps().size()) {
			return false;
		}
		Quests.Step step = quest.steps().get(data.getQuestStep());
		if (!"talk".equals(step.type())) {
			return false;
		}
		advance(player, data, null);
		return true;
	}

	/** Есть ли у игрока активный квест этого типа с недостающими предметами. */
	public static boolean tryCollectStep(ServerPlayer player) {
		HeartData data = HeartAttachments.get(player);
		int girlIndex = data.getQuestGirl();
		if (girlIndex < 0 || data.isQuestReady()) {
			return false;
		}
		Quests.Quest quest = Quests.get(girlIndex, data.getQuestChapter());
		if (data.getQuestStep() >= quest.steps().size()) {
			return false;
		}
		Quests.Step step = quest.steps().get(data.getQuestStep());
		if (!"collect".equals(step.type())) {
			return false;
		}

		int have = countItems(player, step.target());
		if (have < step.count()) {
			return false;
		}
		consumeItems(player, step.target(), step.count());
		player.displayClientMessage(Component.translatable("heartstrings.quest.step_done"), true);
		advance(player, data, null);
		return true;
	}

	private static void advance(ServerPlayer player, HeartData data, GirlEntity girl) {
		Quests.Quest quest = Quests.get(data.getQuestGirl(), data.getQuestChapter());
		int next = data.getQuestStep() + 1;
		if (next >= quest.steps().size()) {
			data.setQuestReady(true);
		} else {
			data.setQuestStep(next);
			data.setQuestCount(0);
			activateStep(player, data, quest.steps().get(next), girl);
		}
		sync(player);
	}

	/** Подготовка нового шага: точка для reach, отсчёт для wait. */
	private static void activateStep(ServerPlayer player, HeartData data, Quests.Step step, GirlEntity girl) {
		switch (step.type()) {
			case "reach" -> {
				RandomSource random = RandomSource.create();
				double angle = random.nextDouble() * Math.PI * 2.0;
				double distance = 96.0 + random.nextDouble() * 64.0;
				double originX = girl != null ? girl.getX() : player.getX();
				double originZ = girl != null ? girl.getZ() : player.getZ();
				int x = Mth.floor(originX + Math.cos(angle) * distance);
				int z = Mth.floor(originZ + Math.sin(angle) * distance);
				data.setQuestTarget(x, z);
				player.displayClientMessage(Component.translatable("heartstrings.quest.reach_set",
					String.valueOf(x), String.valueOf(z)), true);
			}
			case "wait" -> data.setQuestStart(data.getAge());
			default -> {
			}
		}
	}

	// ================= синхронизация HUD =================

	public static void sync(ServerPlayer player) {
		HeartData data = HeartAttachments.get(player);
		int girlIndex = data.getQuestGirl();

		ModPayloads.SyncQuest payload;
		if (girlIndex < 0) {
			payload = ModPayloads.SyncQuest.empty();
		} else {
			Quests.Quest quest = Quests.get(girlIndex, data.getQuestChapter());
			if (data.isQuestReady()) {
				payload = new ModPayloads.SyncQuest(quest.titleKey(), quest.readyKey(), "", 1, 1);
			} else if (data.getQuestStep() >= quest.steps().size()) {
				payload = new ModPayloads.SyncQuest(quest.titleKey(), quest.readyKey(), "", 1, 1);
			} else {
				Quests.Step step = quest.steps().get(data.getQuestStep());
				int target = "wait".equals(step.type()) ? 1 : step.count();
				payload = new ModPayloads.SyncQuest(quest.titleKey(), step.descKey(), "",
					progressOf(player, data, step), target);
			}
		}
		ServerPlayNetworking.send(player, payload);
	}

	private static int progressOf(ServerPlayer player, HeartData data, Quests.Step step) {
		return switch (step.type()) {
			case "collect" -> Math.min(countItems(player, step.target()), step.count());
			case "kill" -> Math.min(data.getQuestCount(), step.count());
			case "wait" -> Math.min((data.getAge() - data.getQuestStart()) / 24000, 1);
			default -> Math.min(data.getQuestCount(), step.count());
		};
	}

	// ================= прикольные реплики в чате =================

	/** Сколько реплик есть у каждой девушки (см. lang: heartstrings.quip.<girl>.N). */
	private static final int QUIP_LINES = 6;
	/** Радиус, в котором игроки слышат реплику. */
	private static final double QUIP_RADIUS = 32.0;

	/**
	 * Периодические шуточки от девушек в чате: если рядом есть хотя бы одна
	 * из них, случайная репля уходит всем игрокам в радиусе 32 блоков.
	 */
	private static void checkQuips(ServerPlayer player, HeartData data) {
		int age = data.getAge();
		if (age < data.getQuipAt()) {
			return;
		}
		if (data.getQuipAt() < 0) {
			// Первая настройка таймера — не спамим сразу при входе.
			data.setQuipAt(age + 3600 + RandomSource.create().nextInt(3600));
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}

		RandomSource random = RandomSource.create();
		var near = level.getEntitiesOfClass(GirlEntity.class, player.getBoundingBox().inflate(QUIP_RADIUS));
		if (near.isEmpty()) {
			// Рядом никого — пробуем снова через 3 минуты.
			data.setQuipAt(age + 3600);
			return;
		}

		GirlEntity girl = near.get(random.nextInt(near.size()));
		int index = girl.getGirlIndex();

		// Случайная репля без повтора предыдущей.
		int pick = random.nextInt(QUIP_LINES - 1);
		if (pick >= data.getLastQuip(index)) {
			pick++;
		}
		data.setLastQuip(index, pick);

		Component text = Component.translatable("heartstrings.quip." + Girls.key(index) + "." + pick);
		Component message = Component.literal("[").withStyle(ChatFormatting.GRAY)
			.append(Girls.name(index).copy().withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
			.append(Component.literal("] ").withStyle(ChatFormatting.GRAY))
			.append(text);

		for (ServerPlayer listener : level.players()) {
			if (listener.distanceToSqr(girl) <= QUIP_RADIUS * QUIP_RADIUS) {
				listener.displayClientMessage(message, false);
			}
		}

		// Следующая репля через 4.5–9 минут, если рядом есть девушка.
		data.setQuipAt(age + 5400 + random.nextInt(5400));
	}

	// ================= бонусы за брак =================

	private static void applyMarriageBuff(ServerPlayer player, HeartData data) {
		int married = data.marriedIndex();
		if (married < 0 || tickCounter % 100 != 0) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}

		var girls = level.getEntitiesOfClass(GirlEntity.class, player.getBoundingBox().inflate(8.0));
		for (GirlEntity girl : girls) {
			if (girl.getGirlIndex() == married) {
				player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
					net.minecraft.world.effect.MobEffects.REGENERATION, 120, 0));
				break;
			}
		}
	}

	// ================= инвентарь =================

	/** Считает предметы в инвентаре по строковому id ("minecraft:poppy"). */
	public static int countItems(ServerPlayer player, String itemId) {
		int count = 0;
		for (ItemStack stack : player.getInventory()) {
			if (matches(stack, itemId)) {
				count += stack.getCount();
			}
		}
		return count;
	}

	private static void consumeItems(ServerPlayer player, String itemId, int amount) {
		int remaining = amount;
		for (ItemStack stack : player.getInventory()) {
			if (remaining <= 0) {
				return;
			}
			if (matches(stack, itemId)) {
				int take = Math.min(stack.getCount(), remaining);
				stack.shrink(take);
				remaining -= take;
			}
		}
	}

	private static boolean matches(ItemStack stack, String itemId) {
		if (stack.isEmpty()) {
			return false;
		}
		var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		return id != null && itemId.equals(id.toString());
	}
}
