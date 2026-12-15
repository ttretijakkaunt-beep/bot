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
		// Обиженная девушка встречает с дымом — видно сразу.
		HeartData data = HeartAttachments.get(player);
		if (data.updateMood(girl.getGirlIndex(), data.getAge() / 24000) == 3
				&& girl.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.SMOKE,
				girl.getX(), girl.getY() + 1.6, girl.getZ(), 6, 0.25, 0.25, 0.25, 0.01);
		}
		send(player, compose(girl, player, null));
	}

	/** Обработка нажатия кнопки на клиенте. */
	public static void onChoice(ServerPlayer player, int girlId, String choice) {
		Entity entity = player.level().getEntity(girlId);
		if (!(entity instanceof GirlEntity girl)) {
			return;
		}
		int index = girl.getGirlIndex();

		// Любой не-ответ прерывает идущую викторину.
		HeartData data = HeartAttachments.get(player);
		if (data.getQuizGirl() == index && data.getQuizRound() < 3 && !choice.startsWith("ans.")) {
			data.setQuizGirl(-1);
		}

		switch (choice) {
			case "talk" -> talk(girl, player);
			case "quest" -> quest(girl, player);
			case "follow" -> follow(girl, player);
			case "propose" -> propose(girl, player);
			case "walk" -> walk(girl, player);
			case "quiz" -> quiz(girl, player);
			case "hide" -> hide(girl, player);
			case "sethome" -> setHome(girl, player);
			case "gohome" -> goHome(girl, player);
			default -> {
				if (choice.startsWith("ans.")) {
					quizAnswer(girl, player, choice);
				}
				// "bye" и неизвестные — просто закрываем
				return;
			}
		}
	}

	// ============================ разговор ============================

	private static void talk(GirlEntity girl, ServerPlayer player) {
		int index = girl.getGirlIndex();
		HeartData data = HeartAttachments.get(player);
		int day = data.getAge() / 24000;
		int mood = data.updateMood(index, day);
		data.setActDay(index, day);

		if (mood == 3) {
			// Обиделась: не общается, пока не примирят подарком/временем.
			send(player, compose(girl, player, "heartstrings.dialogue.cold"));
			return;
		}

		// Шаг квеста «поговорить с ней».
		QuestManager.tryTalkStep(player);
		// Дневное задание «поговорить с девушкой».
		QuestManager.dailyTalk(player, index);

		if (mood == 2) {
			// Поговорил — грусть прошла.
			data.setMood(index, 0);
		}

		// Бонус за первый разговор в игровой сутки.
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

		if (data.updateMood(index, data.getAge() / 24000) == 3) {
			send(player, compose(girl, player, "heartstrings.dialogue.cold"));
			return;
		}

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
		HeartData data = HeartAttachments.get(player);
		if (data.updateMood(girl.getGirlIndex(), data.getAge() / 24000) == 3) {
			send(player, compose(girl, player, "heartstrings.dialogue.cold"));
			return;
		}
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
		if (data.updateMood(index, data.getAge() / 24000) == 3) {
			// Обиженную не предлагают.
			send(player, compose(girl, player, "heartstrings.dialogue.cold"));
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

	// ============================ свидания и прятки ============================

	/** Флирт-викторина: три вопроса в день, за каждый верный ответ +2 близости. */
	private static final int[] QUIZ_CORRECT = {0, 1, 0, 1, 1, 2, 1, 0, 1};
	private static final int QUIZ_QUESTIONS = 9;

	/** Прогулка: следовать 5 минут и набрать вместе 100 блоков → +5 близости. */
	private static void walk(GirlEntity girl, ServerPlayer player) {
		int index = girl.getGirlIndex();
		HeartData data = HeartAttachments.get(player);
		if (data.updateMood(index, data.getAge() / 24000) == 3) {
			send(player, compose(girl, player, "heartstrings.dialogue.cold"));
			return;
		}
		data.setWalkGirl(index);
		data.setWalkUntil(data.getAge() + 6000);
		data.setWalkDist(0);
		data.setWalkPos(girl.getX(), girl.getY(), girl.getZ());
		girl.setFollowing(true);
		send(player, compose(girl, player, "heartstrings.walk.start"));
	}

	private static void quiz(GirlEntity girl, ServerPlayer player) {
		int index = girl.getGirlIndex();
		HeartData data = HeartAttachments.get(player);
		int day = data.getAge() / 24000;
		if (data.updateMood(index, day) == 3) {
			send(player, compose(girl, player, "heartstrings.dialogue.cold"));
			return;
		}
		if (data.getQuizGirl() == index && data.getQuizRound() < 3) {
			// Продолжение начатой викторины.
			send(player, compose(girl, player, null));
			return;
		}
		if (data.getQuizGirl() >= 0) {
			send(player, compose(girl, player, "heartstrings.quiz.busy"));
			return;
		}
		if (data.getQuizDay() == day) {
			send(player, compose(girl, player, "heartstrings.quiz.cooldown"));
			return;
		}
		data.setQuizGirl(index);
		data.setQuizRound(0);
		data.setQuizScore(0);
		data.setQuizDay(day);
		data.setQuizQ(pickQuizQuestion(data, -1));
		send(player, compose(girl, player, null));
	}

	private static int pickQuizQuestion(HeartData data, int previous) {
		int q = RandomSource.create().nextInt(QUIZ_QUESTIONS);
		return q == previous ? (q + 1) % QUIZ_QUESTIONS : q;
	}

	private static void quizAnswer(GirlEntity girl, ServerPlayer player, String choice) {
		int index = girl.getGirlIndex();
		HeartData data = HeartAttachments.get(player);
		String[] parts = choice.split("\\.");
		if (parts.length != 3 || data.getQuizGirl() != index || data.getQuizRound() >= 3) {
			return;
		}
		int q;
		int answer;
		try {
			q = Integer.parseInt(parts[1]);
			answer = Integer.parseInt(parts[2]);
		} catch (NumberFormatException e) {
			return;
		}
		if (q != data.getQuizQ() || q < 0 || q >= QUIZ_QUESTIONS || answer < 0 || answer > 2) {
			return;
		}

		int score = data.getQuizScore();
		if (answer == QUIZ_CORRECT[q]) {
			score++;
		}
		data.setQuizScore(score);
		int round = data.getQuizRound() + 1;
		data.setQuizRound(round);

		if (round < 3) {
			data.setQuizQ(pickQuizQuestion(data, q));
			send(player, compose(girl, player, null));
			return;
		}

		// Итог викторины: очки ×2 близости.
		int reward = score * 2;
		int day = data.getAge() / 24000;
		data.addAffinity(index, reward);
		if (score >= 2) {
			data.setMood(index, 1);
		}
		data.setActDay(index, day);
		data.setQuizGirl(-1);
		data.setQuizRound(0);
		player.displayClientMessage(
			Component.translatable("heartstrings.quiz.done_chat", Girls.name(index), String.valueOf(reward)), true);
		send(player, compose(girl, player, "heartstrings.quiz.done"));
	}

	/** Прятки: имя прячется, девушка убегает на 20-40 блоков, искать 2 минуты. */
	private static void hide(GirlEntity girl, ServerPlayer player) {
		int index = girl.getGirlIndex();
		HeartData data = HeartAttachments.get(player);
		if (data.updateMood(index, data.getAge() / 24000) == 3) {
			send(player, compose(girl, player, "heartstrings.dialogue.cold"));
			return;
		}
		girl.setFollowing(false);
		girl.startHide();
		send(player, compose(girl, player, "heartstrings.hide.start"));
	}

	// ============================ дом ============================

	private static void setHome(GirlEntity girl, ServerPlayer player) {
		int index = girl.getGirlIndex();
		HeartData data = HeartAttachments.get(player);
		if (!data.isMarried(index)) {
			return;
		}
		if (data.updateMood(index, data.getAge() / 24000) == 3) {
			send(player, compose(girl, player, "heartstrings.dialogue.cold"));
			return;
		}
		girl.setHome(girl.getX(), girl.getY(), girl.getZ());
		girl.setFollowing(false);
		send(player, compose(girl, player, "heartstrings.home.set"));
	}

	private static void goHome(GirlEntity girl, ServerPlayer player) {
		int index = girl.getGirlIndex();
		HeartData data = HeartAttachments.get(player);
		if (!data.isMarried(index)) {
			return;
		}
		if (!girl.hasHome()) {
			send(player, compose(girl, player, "heartstrings.home.set"));
			return;
		}
		girl.setFollowing(false);
		double[] home = girl.getHome();
		girl.snapTo(home[0], home[1], home[2], girl.getYRot(), 0.0F);
		send(player, compose(girl, player, "heartstrings.home.sent"));
	}

	// ============================ сборка экрана ============================

	private static ModPayloads.OpenDialogue compose(GirlEntity girl, ServerPlayer player, String forcedMessageKey) {
		int index = girl.getGirlIndex();
		HeartData data = HeartAttachments.get(player);

		int affinity = data.getAffinity(index);
		int tier = tierOf(affinity);
		boolean married = data.isMarried(index);
		int day = data.getAge() / 24000;
		int mood = data.updateMood(index, day);
		boolean canPropose = !married && affinity >= 80 && mood != 3;
		boolean following = girl.isFollowing();
		boolean quizActive = data.getQuizGirl() == index && data.getQuizRound() < 3;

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
			if (quizActive && data.getQuizQ() >= 0) {
				messageKey = "heartstrings.quiz.q" + data.getQuizQ();
			} else if (mood == 3) {
				messageKey = "heartstrings.dialogue.cold_greet";
			} else if (ready) {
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
		if (quizActive) {
			// Во время викторины — только варианты ответа.
			int q = data.getQuizQ();
			if (q >= 0) {
				options.add("ans." + q + ".0");
				options.add("ans." + q + ".1");
				options.add("ans." + q + ".2");
			}
			options.add("bye");
			return new ModPayloads.OpenDialogue(
				girl.getId(), index, affinity, tier, flags,
				messageKey, new String[0], options.toArray(new String[0]), mood
			);
		}
		if (mood != 3) {
			if (ready || activeHere || available) {
				options.add("quest");
			}
			options.add("follow");
			if (!girl.isHiding()) {
				options.add("walk");
				options.add("quiz");
				options.add("hide");
			}
			if (married) {
				options.add(girl.hasHome() ? "gohome" : "sethome");
			}
			if (canPropose) {
				options.add("propose");
			}
		}
		options.add("bye");

		return new ModPayloads.OpenDialogue(
			girl.getId(), index, affinity, tier, flags,
			messageKey, new String[0], options.toArray(new String[0]), mood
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
