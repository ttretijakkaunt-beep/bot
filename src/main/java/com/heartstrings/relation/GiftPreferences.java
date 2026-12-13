package com.heartstrings.relation;

import com.heartstrings.Girls;
import com.heartstrings.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Личные предпочтения девушек в подарках. */
public final class GiftPreferences {
	/** Универсально нелюбимые подарки. */
	private static final Item[] UNIVERSAL_HATED = {
		Items.ROTTEN_FLESH, Items.BONE, Items.STRING, Items.SPIDER_EYE
	};

	/** Индекс любимого подарка для каждой девушки (см. массив ниже). */
	private static final Item[][] PERSONAL_LOVED = {
		{Items.POPPY},          // Алиса — мечтательная художница любит маки
		{Items.COOKIE},         // Мия — дерзкая, но сладкоежка
		{Items.BOOK},           // Кира — книжная маг
		{ModItems.CHOCOLATE},   // Ника — повариха
		{Items.AMETHYST_SHARD}  // Луна — ночная и загадочная
	};

	private GiftPreferences() {
	}

	public static boolean isLoved(int girlIndex, Item item) {
		for (Item loved : PERSONAL_LOVED[girlIndex]) {
			if (loved == item) {
				return true;
			}
		}
		return false;
	}

	public static boolean isHated(Item item) {
		for (Item hated : UNIVERSAL_HATED) {
			if (hated == item) {
				return true;
			}
		}
		return false;
	}

	/** Бонус близости за подарок. Отрицательное значение — нелюбимый подарок. */
	public static int affinityDelta(int girlIndex, Item item) {
		if (isLoved(girlIndex, item)) {
			return 14;
		}
		if (isHated(item)) {
			return -5;
		}
		// Базовые подарки
		if (item == ModItems.MEDALLION) {
			return 20;
		}
		if (item == ModItems.BOUQUET || item == ModItems.CHOCOLATE) {
			return 8;
		}
		return 5;
	}
}
