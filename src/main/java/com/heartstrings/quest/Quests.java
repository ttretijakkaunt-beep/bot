package com.heartstrings.quest;

import com.heartstrings.Girls;
import java.util.List;

/**
 * Определения личных квестов: у каждой девушки три романтические главы.
 *
 * <p>Типы шагов:
 * <ul>
 *   <li>{@code collect} — принести и сдать предметы (списываются при сдаче);</li>
 *   <li>{@code kill} — победить N мобов указанного типа;</li>
 *   <li>{@code reach} — дойти до случайной точки, названной девушкой;</li>
 *   <li>{@code talk} — поговорить с девушкой;</li>
 *   <li>{@code wait} — подождать указанное число тиков (обычно один игровой день).</li>
 * </ul>
 */
public final class Quests {
	public record Step(String type, String target, int count, String descKey, String argKey) {
	}

	public record Quest(String titleKey, String introKey, String readyKey, String doneKey,
						int threshold, int reward, List<Step> steps) {
	}

	/** Пороги близости для глав: 0, 1, 2. */
	public static final int[] THRESHOLDS = {5, 30, 55};
	/** Награда близости за главы. */
	public static final int[] REWARDS = {15, 20, 25};
	public static final int CHAPTERS = 3;

	private static final Quest[][] QUESTS = build();

	private Quests() {
	}

	private static Quest[][] build() {
		Quest[][] result = new Quest[Girls.COUNT][CHAPTERS];

		// ===== Алиса — мечтательная художница =====
		result[0][0] = quest("alisa", 0, List.of(
			step("collect", "minecraft:poppy", 3, 0),
			step("collect", "minecraft:dandelion", 2, 1)
		));
		result[0][1] = quest("alisa", 1, List.of(
			step("collect", "minecraft:candle", 2, 0),
			step("collect", "minecraft:glow_berries", 4, 1)
		));
		result[0][2] = quest("alisa", 2, List.of(
			step("reach", "", 1, 0),
			step("talk", "", 1, 1)
		));

		// ===== Мия — дерзкая разведчица =====
		result[1][0] = quest("miya", 0, List.of(
			step("kill", "minecraft:zombie", 5, 0)
		));
		result[1][1] = quest("miya", 1, List.of(
			step("kill", "minecraft:skeleton", 4, 0),
			step("collect", "minecraft:arrow", 8, 1)
		));
		result[1][2] = quest("miya", 2, List.of(
			step("reach", "", 1, 0),
			step("kill", "minecraft:zombie", 3, 1),
			step("talk", "", 1, 2)
		));

		// ===== Кира — тихая книжная маг =====
		result[2][0] = quest("kira", 0, List.of(
			step("collect", "minecraft:book", 1, 0),
			step("collect", "minecraft:paper", 3, 1)
		));
		result[2][1] = quest("kira", 1, List.of(
			step("collect", "minecraft:amethyst_shard", 4, 0)
		));
		result[2][2] = quest("kira", 2, List.of(
			step("wait", "", 24000, 0),
			step("talk", "", 1, 1)
		));

		// ===== Ника — домашняя повариха =====
		result[3][0] = quest("nika", 0, List.of(
			step("collect", "minecraft:cocoa_beans", 6, 0),
			step("collect", "minecraft:sugar", 4, 1)
		));
		result[3][1] = quest("nika", 1, List.of(
			step("collect", "minecraft:apple", 5, 0),
			step("collect", "minecraft:egg", 2, 1)
		));
		result[3][2] = quest("nika", 2, List.of(
			step("wait", "", 24000, 0),
			step("talk", "", 1, 1)
		));

		// ===== Луна — ночная и загадочная =====
		result[4][0] = quest("luna", 0, List.of(
			step("collect", "minecraft:torch", 8, 0)
		));
		result[4][1] = quest("luna", 1, List.of(
			step("kill", "minecraft:phantom", 1, 0)
		));
		result[4][2] = quest("luna", 2, List.of(
			step("reach", "", 1, 0),
			step("talk", "", 1, 1)
		));

		return result;
	}

	private static Step step(String type, String target, int count, int n) {
		return new Step(type, target, count, "step" + n, "");
	}

	private static Quest quest(String girlKey, int chapter, List<Step> steps) {
		String base = "quest.heartstrings." + girlKey + "." + chapter + ".";
		// descKey шагов раскрывается в полный ключ перевода.
		List<Step> fullSteps = steps.stream()
			.map(s -> new Step(s.type(), s.target(), s.count(), base + s.descKey(), s.argKey()))
			.toList();
		return new Quest(
			base + "title",
			base + "intro",
			base + "ready",
			base + "done",
			THRESHOLDS[chapter],
			REWARDS[chapter],
			fullSteps
		);
	}

	public static Quest get(int girlIndex, int chapter) {
		return QUESTS[girlIndex][chapter];
	}

	/** Есть ли доступная (не начатая) глава для девушки при текущем уровне близости. */
	public static boolean isAvailable(int girlIndex, int chapter, int affinity, int completedChapters) {
		return chapter < CHAPTERS && chapter == completedChapters && affinity >= THRESHOLDS[chapter];
	}
}
