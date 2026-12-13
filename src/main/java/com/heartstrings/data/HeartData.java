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
}
