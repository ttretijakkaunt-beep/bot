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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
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
			ensureDaily(player, data);
			checkDailyProgress(player, data);
			checkWalk(player, data);
			checkQuips(player, data);
			checkContextQuips(player, data);
			checkWife(player, data, periodic);
			data.setPrevHealth(player.getHealth());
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

		// Дневное задание «победить N мобов» (работает и без сюжетного квеста).
		if (data.getDailyType() == 2 && !data.isDailyDone() && data.getDailyGirl() >= 0) {
			var dailyId = BuiltInRegistries.ENTITY_TYPE.getKey(killed.getType());
			if (dailyId != null && data.getDailyTarget().equals(dailyId.toString())) {
				int progress = data.getDailyProgress() + 1;
				data.setDailyProgress(progress);
				if (progress >= data.getDailyCount()) {
					finishDaily(player, data);
				} else {
					sync(player);
				}
			}
		}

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
			// Сюжетного квеста нет — показываем дневное задание, если оно есть.
			if (data.getDailyGirl() >= 0 && data.getDailyType() >= 0 && !data.isDailyDone()) {
				String stepKey = switch (data.getDailyType()) {
					case 0 -> "heartstrings.daily.step.talk";
					case 1 -> "heartstrings.daily.step.collect";
					case 2 -> "heartstrings.daily.step.kill";
					default -> "heartstrings.daily.step.reach";
				};
				payload = new ModPayloads.SyncQuest("heartstrings.daily.title", stepKey, "",
					data.getDailyProgress(), data.getDailyCount());
			} else {
				payload = ModPayloads.SyncQuest.empty();
			}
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
		int mood = data.updateMood(index, age / 24000);

		Component text;
		if (mood == 3) {
			// Обижена — ворчит вместо шуток.
			text = Component.translatable("heartstrings.quip.angry." + random.nextInt(3));
		} else if (girl.hasHome() && random.nextInt(10) < 3) {
			// Домашняя реплика: живёт у себя дома.
			text = Component.translatable("heartstrings.quip.home." + random.nextInt(3));
		} else {
			// Случайная репля без повтора предыдущей.
			int pick = random.nextInt(QUIP_LINES - 1);
			if (pick >= data.getLastQuip(index)) {
				pick++;
			}
			data.setLastQuip(index, pick);
			text = Component.translatable("heartstrings.quip." + Girls.key(index) + "." + pick);
		}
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

	// ================= контекстные реплики =================

	/**
	 * Реплики на обстановку: раны, голод, гром, дождь, ночь.
	 * Срабатывают раз в 2-3 минуты на ближайшую девушку, если та не обижена.
	 */
	private static void checkContextQuips(ServerPlayer player, HeartData data) {
		int age = data.getAge();
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		GirlEntity girl = null;
		double best = QUIP_RADIUS * QUIP_RADIUS;
		for (GirlEntity candidate : level.getEntitiesOfClass(GirlEntity.class,
				player.getBoundingBox().inflate(QUIP_RADIUS))) {
			double dist = candidate.distanceToSqr(player);
			if (dist < best) {
				best = dist;
				girl = candidate;
			}
		}
		if (girl == null) {
			return;
		}
		int index = girl.getGirlIndex();
		if (age < data.getCtxAt(index)) {
			return;
		}
		if (data.updateMood(index, age / 24000) == 3) {
			return;
		}

		String key = null;
		if (data.getPrevHealth() >= 0 && player.getHealth() < data.getPrevHealth() - 0.5F) {
			key = pickLine("heartstrings.ctx.hurt", 2);
		} else if (player.getFoodData().getFoodLevel() <= 6) {
			key = pickLine("heartstrings.ctx.hunger", 2);
		} else if (level.isThundering()) {
			key = "heartstrings.ctx.thunder.0";
		} else if (level.isRaining()) {
			key = pickLine("heartstrings.ctx.rain", 2);
		} else if (isNight(level)) {
			key = pickLine("heartstrings.ctx.night", 2);
		}
		if (key == null) {
			return;
		}
		data.setCtxAt(index, age + 2400 + RandomSource.create().nextInt(1200));

		Component text = Component.translatable(key);
		Component message = Component.literal("[").withStyle(ChatFormatting.GRAY)
			.append(Girls.name(index).copy().withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
			.append(Component.literal("] ").withStyle(ChatFormatting.GRAY))
			.append(text);
		player.displayClientMessage(message, false);
	}

	private static String pickLine(String base, int count) {
		return base + "." + RandomSource.create().nextInt(count);
	}

	/** Ночь по игровому времени суток (в 1.21.11 у Level нет isNight). */
	private static boolean isNight(ServerLevel level) {
		long time = level.getDayTime() % 24000L;
		return time >= 13000L && time < 23000L;
	}

	// ================= свидания и дневные задания =================

	/** Прогулка: накопить 100 блоков за 5 минут → +5 близости. */
	private static void checkWalk(ServerPlayer player, HeartData data) {
		int index = data.getWalkGirl();
		if (index < 0) {
			return;
		}
		int age = data.getAge();

		if (age > data.getWalkUntil()) {
			data.setWalkGirl(-1);
			player.displayClientMessage(Component.translatable("heartstrings.walk.timeout"), true);
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		GirlEntity girl = findGirlNearby(player, level, index, 96.0);
		if (girl == null) {
			return;
		}
		if (girl.distanceToSqr(player) > 24.0 * 24.0) {
			data.setWalkGirl(-1);
			player.displayClientMessage(Component.translatable("heartstrings.walk.lost"), true);
			return;
		}

		double stepSq = girl.position().distanceToSqr(
			new Vec3(data.getWalkX(), data.getWalkY(), data.getWalkZ()));
		if (stepSq > 0.01) {
			data.addWalkDist(Math.sqrt(stepSq));
		}
		data.setWalkPos(girl.getX(), girl.getY(), girl.getZ());

		if (data.getWalkDist() >= 100.0) {
			data.setWalkGirl(-1);
			data.addAffinity(index, 5);
			data.setMood(index, 1);
			data.setActDay(index, age / 24000);
			player.displayClientMessage(
				Component.translatable("heartstrings.walk.done", Girls.name(index)), true);
			level.sendParticles(ParticleTypes.HEART,
				girl.getX(), girl.getY() + 1.8, girl.getZ(), 10, 0.4, 0.4, 0.4, 0.03);
		}
	}

	/** Предметы и мобы для дневных заданий. */
	private static final String[] DAILY_KILLS = {
		"minecraft:zombie", "minecraft:skeleton", "minecraft:creeper", "minecraft:spider"};
	private static final String[] DAILY_COLLECT = {
		"minecraft:poppy", "minecraft:apple", "minecraft:cobblestone",
		"minecraft:sweet_berries", "minecraft:egg"};

	/** Новое дневное задание на каждый игровой день (пока есть хотя бы одна девушка). */
	private static void ensureDaily(ServerPlayer player, HeartData data) {
		int day = data.getAge() / 24000;
		if (data.getDailyDay() == day) {
			return;
		}
		data.setDailyDay(day);
		data.setDailyDone(false);
		data.setDailyGirl(-1);
		data.setDailyType(-1);

		boolean anySpawned = false;
		for (int i = 0; i < Girls.COUNT; i++) {
			if (data.getSpawned(i)) {
				anySpawned = true;
				break;
			}
		}
		if (!anySpawned) {
			return;
		}

		RandomSource random = RandomSource.create();
		int girl;
		do {
			girl = random.nextInt(Girls.COUNT);
		} while (!data.getSpawned(girl));
		int type = random.nextInt(4);
		data.setDailyGirl(girl);
		data.setDailyType(type);
		data.setDailyProgress(0);

		switch (type) {
			case 1 -> {
				data.setDailyTarget(DAILY_COLLECT[random.nextInt(DAILY_COLLECT.length)]);
				data.setDailyCount(4 + random.nextInt(5));
			}
			case 2 -> {
				data.setDailyTarget(DAILY_KILLS[random.nextInt(DAILY_KILLS.length)]);
				data.setDailyCount(3 + random.nextInt(3));
			}
			case 3 -> {
				data.setDailyTarget("");
				data.setDailyCount(1);
				double angle = random.nextDouble() * Math.PI * 2.0;
				double distance = 80.0 + random.nextDouble() * 80.0;
				data.setDailyPos((int) Math.round(player.getX() + Math.cos(angle) * distance),
					(int) Math.round(player.getZ() + Math.sin(angle) * distance));
			}
			default -> {
				data.setDailyTarget("");
				data.setDailyCount(1);
			}
		}

		player.displayClientMessage(Component.translatable("heartstrings.daily.new", Girls.name(girl)), true);
		sync(player);
	}

	/** Периодическая проверка дневных заданий: сбор предметов и дойти до точки. */
	private static void checkDailyProgress(ServerPlayer player, HeartData data) {
		int type = data.getDailyType();
		if (type < 0 || data.isDailyDone() || data.getDailyGirl() < 0) {
			return;
		}
		boolean complete = false;
		if (type == 1) {
			int have = Math.min(countItems(player, data.getDailyTarget()), data.getDailyCount());
			if (have != data.getDailyProgress()) {
				data.setDailyProgress(have);
				sync(player);
			}
			complete = have >= data.getDailyCount();
		} else if (type == 3) {
			double dx = player.getX() - data.getDailyX();
			double dz = player.getZ() - data.getDailyZ();
			complete = dx * dx + dz * dz <= 16.0 * 16.0;
		}
		if (complete) {
			finishDaily(player, data);
		}
	}

	/** Дневное задание «поговорить с девушкой» (вызывается из диалога). */
	public static void dailyTalk(ServerPlayer player, int girlIndex) {
		HeartData data = HeartAttachments.get(player);
		if (data.getDailyType() != 0 || data.isDailyDone() || data.getDailyGirl() != girlIndex) {
			return;
		}
		data.setDailyProgress(1);
		finishDaily(player, data);
	}

	/** Награда за дневное задание: +4 близости и хорошее настроение. */
	private static void finishDaily(ServerPlayer player, HeartData data) {
		int girl = data.getDailyGirl();
		data.setDailyDone(true);
		data.addAffinity(girl, 4);
		data.setMood(girl, 1);
		data.setActDay(girl, data.getAge() / 24000);
		player.displayClientMessage(Component.translatable("heartstrings.daily.done", Girls.name(girl)), true);
		if (player.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.HEART,
				player.getX(), player.getY() + 1.5, player.getZ(), 12, 0.5, 0.5, 0.5, 0.05);
		}
		sync(player);
	}

	// ================= дом, семья и перки =================

	/**
	 * Женатый быт: раз в сутки пассивная близость или случайная ссора;
	 * пока жена рядом и не обижена — её перк (у Ники — насыщение при еде)
	 * и забота: ранена рядом — лечит.
	 */
	private static void checkWife(ServerPlayer player, HeartData data, boolean periodic) {
		int married = data.marriedIndex();
		if (married < 0) {
			return;
		}
		int day = data.getAge() / 24000;

		// Супружеский день.
		if (data.getWifeDay() != day) {
			data.setWifeDay(day);
			int mood = data.updateMood(married, day);
			if (mood == 3) {
				// Обиженной не до знаков внимания.
			} else if (RandomSource.create().nextInt(100) < 8) {
				data.setMood(married, 2);
				player.displayClientMessage(
					Component.translatable("heartstrings.squabble", Girls.name(married)), true);
			} else {
				data.addAffinity(married, 1);
			}
		}

		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		int mood = data.updateMood(married, day);
		GirlEntity girl = findGirlNearby(player, level, married, 16.0);
		boolean wifeNear = girl != null && mood != 3;

		// Перк Ники: сытость выросла рядом с ней → насыщение.
		int food = player.getFoodData().getFoodLevel();
		if (married == 3 && wifeNear && data.getPrevFood() >= 0 && food > data.getPrevFood()) {
			player.addEffect(new MobEffectInstance(MobEffects.SATURATION, 100, 0));
		}
		data.setPrevFood(food);

		if (!periodic || !wifeNear) {
			return;
		}

		// Забота жены: ранена рядом — сразу подлечить.
		if (girl.distanceToSqr(player) <= 4.0 * 4.0 && player.getHealth() < player.getMaxHealth()) {
			player.addEffect(new MobEffectInstance(MobEffects.INSTANT_HEALTH, 1, 0));
		}

		// Перк по девушке: каждые 100 тиков, пока рядом и не обижена.
		MobEffectInstance perk = switch (married) {
			case 0 -> new MobEffectInstance(MobEffects.LUCK, 240, 0);         // Алиса
			case 1 -> new MobEffectInstance(MobEffects.SPEED, 240, 0);        // Мия
			case 2 -> new MobEffectInstance(MobEffects.REGENERATION, 240, 0); // Кира
			case 4 -> new MobEffectInstance(MobEffects.NIGHT_VISION, 240, 0); // Луна
			default -> null;                                                   // Ника — на еду
		};
		if (perk != null) {
			player.addEffect(perk);
		}
	}

	private static GirlEntity findGirlNearby(ServerPlayer player, ServerLevel level, int index, double radius) {
		for (GirlEntity girl : level.getEntitiesOfClass(GirlEntity.class,
				player.getBoundingBox().inflate(radius), g -> g.getGirlIndex() == index)) {
			return girl;
		}
		return null;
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
