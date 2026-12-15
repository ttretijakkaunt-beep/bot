package com.heartstrings.data;

import com.heartstrings.Girls;
import com.heartstrings.quest.Quests;
import net.minecraft.nbt.CompoundTag;
import com.mojang.serialization.Codec;

/**
 * Все данные отношений одного игрока. Оборачивает CompoundTag и хранится
 * во Fabric-вложении, благодаря чему автоматически сохраняется в мир
 * и переживает смерть игрока.
 */
public class HeartData {
	public final CompoundTag tag;

	public HeartData(CompoundTag tag) {
		this.tag = tag;
	}

	public static HeartData create() {
		return new HeartData(new CompoundTag());
	}

	public static final Codec<HeartData> CODEC = CompoundTag.CODEC.xmap(HeartData::new, data -> data.tag);

	// --- возраст (для появления девушек) ---

	public int getAge() {
		return this.tag.getIntOr("age", 0);
	}

	public void bumpAge() {
		this.tag.putInt("age", getAge() + 1);
	}

	// --- битовая маска появившихся девушек ---

	public boolean getSpawned(int index) {
		return (getSpawnedMask() & (1 << index)) != 0;
	}

	public void setSpawned(int index) {
		this.tag.putInt("spawned", getSpawnedMask() | (1 << index));
	}

	private int getSpawnedMask() {
		return this.tag.getIntOr("spawned", 0);
	}

	// --- близость (0..100) ---

	public int getAffinity(int index) {
		return this.tag.getIntOr("aff_" + index, 0);
	}

	public void setAffinity(int index, int value) {
		this.tag.putInt("aff_" + index, Math.max(0, Math.min(100, value)));
	}

	public void addAffinity(int index, int delta) {
		setAffinity(index, getAffinity(index) + delta);
	}

	// --- брак ---

	public boolean isMarried(int index) {
		return (getMarriedMask() & (1 << index)) != 0;
	}

	public void setMarried(int index) {
		this.tag.putInt("married", getMarriedMask() | (1 << index));
	}

	public int marriedIndex() {
		int mask = getMarriedMask();
		for (int i = 0; i < Girls.COUNT; i++) {
			if ((mask & (1 << i)) != 0) {
				return i;
			}
		}
		return -1;
	}

	private int getMarriedMask() {
		return this.tag.getIntOr("married", 0);
	}

	// --- завершённые главы квестов (0 = ни одной) ---

	public int getStage(int index) {
		return this.tag.getIntOr("stage_" + index, 0);
	}

	public void setStage(int index, int value) {
		this.tag.putInt("stage_" + index, value);
	}

	// --- таймер и выбор случайных реплик в чате ---

	/** Тик (по возрасту), когда должна прозвучать следующая репля; -1 — ещё не настроен. */
	public int getQuipAt() {
		return this.tag.getIntOr("quip_at", -1);
	}

	public void setQuipAt(int tick) {
		this.tag.putInt("quip_at", tick);
	}

	/** Последняя репля девушки (номер), чтобы не повторяться. */
	public int getLastQuip(int index) {
		return this.tag.getIntOr("last_quip_" + index, -1);
	}

	public void setLastQuip(int index, int line) {
		this.tag.putInt("last_quip_" + index, line);
	}

	// --- день последнего разговора (для бонуса за диалог) ---

	public int getTalkDay(int index) {
		return this.tag.getIntOr("talk_" + index, -1);
	}

	public void setTalkDay(int index, int day) {
		this.tag.putInt("talk_" + index, day);
	}

	// --- активный квест (у игрока одновременно только один) ---

	/** -1 — активного квеста нет. */
	public int getQuestGirl() {
		return this.tag.getIntOr("q_girl", -1);
	}

	public void setQuestGirl(int girl) {
		this.tag.putInt("q_girl", girl);
	}

	public int getQuestChapter() {
		return this.tag.getIntOr("q_ch", 0);
	}

	public void setQuestChapter(int chapter) {
		this.tag.putInt("q_ch", chapter);
	}

	public int getQuestStep() {
		return this.tag.getIntOr("q_step", 0);
	}

	public void setQuestStep(int step) {
		this.tag.putInt("q_step", step);
	}

	/** Прогресс в текущем шаге (убито мобов, собрано предметов и т.п.). */
	public int getQuestCount() {
		return this.tag.getIntOr("q_count", 0);
	}

	public void setQuestCount(int count) {
		this.tag.putInt("q_count", count);
	}

	public boolean isQuestReady() {
		return this.tag.getBooleanOr("q_ready", false);
	}

	public void setQuestReady(boolean ready) {
		this.tag.putBoolean("q_ready", ready);
	}

	/** Начало текущего шага (для шагов "подожди"). */
	public int getQuestStart() {
		return this.tag.getIntOr("q_start", 0);
	}

	public void setQuestStart(int start) {
		this.tag.putInt("q_start", start);
	}

	/** Целевая точка для шага "дойди до места". */
	public int getQuestX() {
		return this.tag.getIntOr("q_x", 0);
	}

	public int getQuestZ() {
		return this.tag.getIntOr("q_z", 0);
	}

	public void setQuestTarget(int x, int z) {
		this.tag.putInt("q_x", x);
		this.tag.putInt("q_z", z);
	}

	public void clearQuest() {
		this.tag.putInt("q_girl", -1);
		this.tag.putBoolean("q_ready", false);
		this.tag.putInt("q_step", 0);
		this.tag.putInt("q_count", 0);
	}

	// ==================== Эмоции и память ====================

	/** Хранённое настроение: 0 спокойно, 1 рада, 2 грустит, 3 обижена. */
	public int getMood(int index) {
		return this.tag.getIntOr("mood_" + index, 0);
	}

	public void setMood(int index, int mood) {
		this.tag.putInt("mood_" + index, mood);
	}

	/** День последнего взаимодействия (для распада от «игнора»). */
	public int getActDay(int index) {
		return this.tag.getIntOr("act_" + index, -1);
	}

	public void setActDay(int index, int day) {
		this.tag.putInt("act_" + index, day);
	}

	/**
	 * Эффективное настроение с учётом забывчивости: без общения 3 дня — грустит,
	 * 7 дней — обижена. Тяжесть записывается обратно, пока не примирят.
	 */
	public int updateMood(int index, int day) {
		int stored = this.getMood(index);
		int act = this.getActDay(index);
		if (act < 0) {
			return stored;
		}
		int since = day - act;
		int computed = since >= 7 ? 3 : since >= 3 ? 2 : 0;
		int mood = Math.max(stored, computed);
		if (mood != stored) {
			this.setMood(index, mood);
		}
		return mood;
	}

	/** Время кулдауна контекстной реплики для девушки. */
	public int getCtxAt(int index) {
		return this.tag.getIntOr("ctx_" + index, 0);
	}

	public void setCtxAt(int index, int value) {
		this.tag.putInt("ctx_" + index, value);
	}

	// ==================== Свидания ====================

	public int getWalkGirl() {
		return this.tag.getIntOr("w_girl", -1);
	}

	public void setWalkGirl(int index) {
		this.tag.putInt("w_girl", index);
	}

	public int getWalkUntil() {
		return this.tag.getIntOr("w_until", 0);
	}

	public void setWalkUntil(int value) {
		this.tag.putInt("w_until", value);
	}

	public double getWalkDist() {
		return this.tag.getDoubleOr("w_dist", 0.0);
	}

	public void setWalkDist(double value) {
		this.tag.putDouble("w_dist", value);
	}

	public void addWalkDist(double blocks) {
		this.tag.putDouble("w_dist", this.getWalkDist() + blocks);
	}

	public double getWalkX() {
		return this.tag.getDoubleOr("w_x", 0.0);
	}

	public double getWalkY() {
		return this.tag.getDoubleOr("w_y", 0.0);
	}

	public double getWalkZ() {
		return this.tag.getDoubleOr("w_z", 0.0);
	}

	public void setWalkPos(double x, double y, double z) {
		this.tag.putDouble("w_x", x);
		this.tag.putDouble("w_y", y);
		this.tag.putDouble("w_z", z);
	}

	public int getQuizGirl() {
		return this.tag.getIntOr("qz_girl", -1);
	}

	public void setQuizGirl(int index) {
		this.tag.putInt("qz_girl", index);
	}

	public int getQuizRound() {
		return this.tag.getIntOr("qz_round", 0);
	}

	public void setQuizRound(int value) {
		this.tag.putInt("qz_round", value);
	}

	public int getQuizQ() {
		return this.tag.getIntOr("qz_q", -1);
	}

	public void setQuizQ(int value) {
		this.tag.putInt("qz_q", value);
	}

	public int getQuizScore() {
		return this.tag.getIntOr("qz_score", 0);
	}

	public void setQuizScore(int value) {
		this.tag.putInt("qz_score", value);
	}

	public int getQuizDay() {
		return this.tag.getIntOr("qz_day", -1);
	}

	public void setQuizDay(int value) {
		this.tag.putInt("qz_day", value);
	}

	// ==================== Дневные задания ====================

	public int getDailyDay() {
		return this.tag.getIntOr("d_day", -1);
	}

	public void setDailyDay(int value) {
		this.tag.putInt("d_day", value);
	}

	public int getDailyGirl() {
		return this.tag.getIntOr("d_girl", -1);
	}

	public void setDailyGirl(int value) {
		this.tag.putInt("d_girl", value);
	}

	public int getDailyType() {
		return this.tag.getIntOr("d_type", -1);
	}

	public void setDailyType(int value) {
		this.tag.putInt("d_type", value);
	}

	public String getDailyTarget() {
		return this.tag.getStringOr("d_target", "");
	}

	public void setDailyTarget(String value) {
		this.tag.putString("d_target", value);
	}

	public int getDailyCount() {
		return this.tag.getIntOr("d_count", 0);
	}

	public void setDailyCount(int value) {
		this.tag.putInt("d_count", value);
	}

	public int getDailyProgress() {
		return this.tag.getIntOr("d_prog", 0);
	}

	public void setDailyProgress(int value) {
		this.tag.putInt("d_prog", value);
	}

	public int getDailyX() {
		return this.tag.getIntOr("d_x", 0);
	}

	public int getDailyZ() {
		return this.tag.getIntOr("d_z", 0);
	}

	public void setDailyPos(int x, int z) {
		this.tag.putInt("d_x", x);
		this.tag.putInt("d_z", z);
	}

	public boolean isDailyDone() {
		return this.tag.getIntOr("d_done", 0) != 0;
	}

	public void setDailyDone(boolean value) {
		this.tag.putInt("d_done", value ? 1 : 0);
	}

	// ==================== Дом и семья ====================

	public int getWifeDay() {
		return this.tag.getIntOr("wf_day", -1);
	}

	public void setWifeDay(int value) {
		this.tag.putInt("wf_day", value);
	}

	/** Прошлый уровень здоровья (контекст: «ранен»). */
	public float getPrevHealth() {
		return this.tag.getFloatOr("prevhp", -1.0F);
	}

	public void setPrevHealth(float value) {
		this.tag.putFloat("prevhp", value);
	}

	/** Прошлый уровень сытости (перк жены-поварихи). */
	public int getPrevFood() {
		return this.tag.getIntOr("prevfood", -1);
	}

	public void setPrevFood(int value) {
		this.tag.putInt("prevfood", value);
	}
}
