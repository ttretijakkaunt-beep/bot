package com.heartstrings.net;

import com.heartstrings.Girls;
import com.heartstrings.ModItems;
import com.heartstrings.data.HeartAttachments;
import com.heartstrings.data.HeartData;
import com.heartstrings.entity.GirlEntity;
import com.heartstrings.quest.QuestManager;
import com.heartstrings.quest.Quests;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/**
 * Серверная логика диалогов: приветствия, разговоры, подарки-реакции,
 * принятие и сдача квестов, включение следования и предложения руки.
 */
public final class Dialogues {
	private Dialogues() {
	}

	/** Открыть диалог (ПКМ по девушке с пустой рукой). */
	public static void open(GirlEntity girl, ServerPlayer player) {
		send(player, compose(girl, player, null));
	}

	/** Обработка нажатия кнопки на клиенте. */
	public static void onChoice(ServerPlayer player, int girlId, String choice) {
		Entity entity = player.level().getEntity(girlId);
		if (!(entity instanceof GirlEntity girl)) {
			return;
		}

		switch (choice) {
			case "talk" -> talk(girl, player);
			case "quest" -> quest(girl, player);
			case "follow" -> follow(girl, player);
			case "propose" -> propose(girl, player);
			default -> {
				// "bye" и неизвестные — просто закрываем
				return;
			}
		}
	}

	// ============================ разговор ============================

	private static void talk(GirlEntity girl, ServerPlayer player) {
		int index = girl.getGirlIndex();
		HeartData data = HeartAttachments.get(player);

		// Шаг квеста «поговорить с ней».
		QuestManager.tryTalkStep(player);

		// Бонус за первый разговор в игровой сутки.
		int day = data.getAge() / 24000;
		if (data.getTalkDay(index) != day) {
			data.setTalkDay(index, day);
			data.addAffinity(index, 1);
		}

		int textTier = textTier(data.getAffinity(index));
		String lineKey = "heartstrings.dialogue.talk." + Girls.key(index) + "." + textTier;
		send(player, compose(girl, player, lineKey));
	}

	// ============================ квесты ============================

	private static void quest(GirlEntity girl, ServerPlayer player) {
		int index = girl.getGirlIndex();
		HeartData data = HeartAttachments.get(player);
		String messageKey;

		if (data.getQuestGirl() == index && data.isQuestReady()) {
			// Сдача главы.
			int chapter = data.getQuestChapter();
			String doneKey = Quests.get(index, chapter).doneKey();
			QuestManager.completeQuest(player, girl);
			messageKey = doneKey;
		} else if (data.getQuestGirl() == index) {
			// Попытка сдать предметы текущего шага.
			if (QuestManager.tryCollectStep(player)) {
				messageKey = null; // в свежем экране увидит прогресс/готовность
			} else {
				messageKey = "heartstrings.dialogue.quest_need_items";
			}
		} else if (data.getQuestGirl() == -1
			&& Quests.isAvailable(index, data.getStage(index), data.getAffinity(index), data.getStage(index))) {
			// Приём новой главы.
			QuestManager.startQuest(player, girl);
			messageKey = Quests.get(index, data.getStage(index)).introKey();
		} else if (data.getQuestGirl() >= 0) {
			messageKey = "heartstrings.dialogue.quest_busy";
		} else {
			messageKey = "heartstrings.dialogue.quest_nothing";
		}

		send(player, compose(girl, player, messageKey));
	}

	// ============================ следование ============================

	private static void follow(GirlEntity girl, ServerPlayer player) {
		girl.setFollowing(!girl.isFollowing());
		String key = girl.isFollowing() ? "heartstrings.dialogue.follow_on" : "heartstrings.dialogue.follow_off";
		send(player, compose(girl, player, key));
	}

	// ============================ предложение ============================

	/** Предложение руки и сердца: по ПКМ с кольцом или через диалог. */
	public static void propose(GirlEntity girl, ServerPlayer player) {
		int index = girl.getGirlIndex();
		HeartData data = HeartAttachments.get(player);

		if (data.isMarried(index)) {
			send(player, compose(girl, player, "heartstrings.propose.already"));
			return;
		}
		if (data.getAffinity(index) < 80) {
			send(player, compose(girl, player, "heartstrings.propose.too_early"));
			return;
		}
		if (!consumeRing(player)) {
			send(player, compose(girl, player, "heartstrings.propose.need_ring"));
			return;
		}

		data.setMarried(index);
		girl.setFollowing(true);

		ServerLevel level = (ServerLevel) girl.level();
		level.sendParticles(ParticleTypes.HEART,
			girl.getX(), girl.getY() + 2.0, girl.getZ(), 30, 0.6, 0.6, 0.6, 0.08);
		level.playSound(null, girl.getX(), girl.getY(), girl.getZ(),
			SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);

		player.displayClientMessage(Component.translatable("heartstrings.propose.yes_chat", Girls.name(index)), false);
		send(player, compose(girl, player, "heartstrings.propose.yes"));
	}

	private static boolean consumeRing(ServerPlayer player) {
		for (ItemStack stack : player.getInventory()) {
			if (!stack.isEmpty() && stack.is(ModItems.RING)) {
				stack.shrink(1);
				return true;
			}
		}
		return false;
	}

	// ============================ сборка экрана ============================

	private static ModPayloads.OpenDialogue compose(GirlEntity girl, ServerPlayer player, String forcedMessageKey) {
		int index = girl.getGirlIndex();
		HeartData data = HeartAttachments.get(player);

		int affinity = data.getAffinity(index);
		int tier = tierOf(affinity);
		boolean married = data.isMarried(index);
		boolean canPropose = !married && affinity >= 80;
		boolean following = girl.isFollowing();

		boolean activeHere = data.getQuestGirl() == index;
		boolean ready = activeHere && data.isQuestReady();
		boolean available = data.getQuestGirl() == -1
			&& data.getStage(index) < Quests.CHAPTERS
			&& Quests.isAvailable(index, data.getStage(index), affinity, data.getStage(index));

		int flags = 0;
		if (following) flags |= ModPayloads.FLAG_FOLLOWING;
		if (married) flags |= ModPayloads.FLAG_MARRIED;
		if (canPropose) flags |= ModPayloads.FLAG_CAN_PROPOSE;
		if (activeHere) flags |= ModPayloads.FLAG_QUEST_ACTIVE;
		if (ready) flags |= ModPayloads.FLAG_QUEST_READY;
		if (available) flags |= ModPayloads.FLAG_QUEST_AVAILABLE;

		String messageKey = forcedMessageKey;
		if (messageKey == null) {
			if (ready) {
				messageKey = Quests.get(index, data.getQuestChapter()).readyKey();
			} else if (activeHere) {
				messageKey = "heartstrings.dialogue.quest_progress";
			} else if (available) {
				messageKey = Quests.get(index, data.getStage(index)).introKey();
			} else if (data.getQuestGirl() >= 0) {
				messageKey = "heartstrings.dialogue.quest_busy";
			} else {
				messageKey = greetKey(index, affinity);
			}
		}

		List<String> options = new ArrayList<>();
		options.add("talk");
		if (ready || activeHere || available) {
			options.add("quest");
		}
		options.add("follow");
		if (canPropose) {
			options.add("propose");
		}
		options.add("bye");

		return new ModPayloads.OpenDialogue(
			girl.getId(), index, affinity, tier, flags,
			messageKey, new String[0], options.toArray(new String[0])
		);
	}

	private static String greetKey(int index, int affinity) {
		int textTier = textTier(affinity);
		int variant = RandomSource.create().nextInt(2);
		return "heartstrings.dialogue.greet." + Girls.key(index) + "." + textTier + "." + variant;
	}

	/** Уровень отношений 0..4 по близости. */
	public static int tierOf(int affinity) {
		if (affinity < 20) return 0;
		if (affinity < 40) return 1;
		if (affinity < 60) return 2;
		if (affinity < 80) return 3;
		return 4;
	}

	/** Текстовый tier для реплик: 0 — рано знакомы, 1 — близки, 2 — влюблённость. */
	private static int textTier(int affinity) {
		if (affinity < 40) return 0;
		if (affinity < 80) return 1;
		return 2;
	}

	private static void send(ServerPlayer player, ModPayloads.OpenDialogue payload) {
		ServerPlayNetworking.send(player, payload);
	}
}
