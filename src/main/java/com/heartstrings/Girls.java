package com.heartstrings;

import net.minecraft.network.chat.Component;

/** Список девушек и их имён. */
public final class Girls {
	public static final String[] KEYS = {"alisa", "miya", "kira", "nika", "luna"};
	public static final int COUNT = KEYS.length;

	private Girls() {
	}

	public static String key(int index) {
		return KEYS[index];
	}

	/** Локализованное имя девушки (ключ перевода). */
	public static Component name(int index) {
		return Component.translatable("girl.heartstrings." + KEYS[index]);
	}

	public static String nameKey(int index) {
		return "girl.heartstrings." + KEYS[index];
	}
}
