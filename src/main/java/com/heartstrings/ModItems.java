package com.heartstrings;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;

/** Реестр предметов мода: подарки, кольцо и яйцо призыва. */
public final class ModItems {
	public static final Item BOUQUET = register("bouquet");
	public static final Item CHOCOLATE = register("chocolate");
	public static final Item RING = register("ring");
	public static final Item MEDALLION = register("medallion");
	public static final Item GIRL_SPAWN_EGG = registerSpawnEgg();

	private ModItems() {
	}

	private static Item register(String path) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Heartstrings.id(path));
		// В 1.21.11 Item требует id в Properties (иначе NPE "Item id not set").
		return Registry.register(
			BuiltInRegistries.ITEM,
			key,
			new Item(new Item.Properties().setId(key))
		);
	}

	private static Item registerSpawnEgg() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Heartstrings.id("girl_spawn_egg"));
		return Registry.register(
			BuiltInRegistries.ITEM,
			key,
			new SpawnEggItem(new Item.Properties().setId(key).spawnEgg(ModEntities.GIRL))
		);
	}

	/** Используется как обязательный вызов для загрузки класса (регистрация в статическом блоке). */
	public static void init() {
	}

	/** Предметы, которые можно дарить девушкам. */
	public static boolean isGift(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		return stack.is(BOUQUET)
			|| stack.is(CHOCOLATE)
			|| stack.is(MEDALLION)
			|| stack.is(net.minecraft.world.item.Items.POPPY)
			|| stack.is(net.minecraft.world.item.Items.DANDELION)
			|| stack.is(net.minecraft.world.item.Items.OXEYE_DAISY)
			|| stack.is(net.minecraft.world.item.Items.CORNFLOWER)
			|| stack.is(net.minecraft.world.item.Items.LILY_OF_THE_VALLEY)
			|| stack.is(net.minecraft.world.item.Items.AZURE_BLUET)
			|| stack.is(net.minecraft.world.item.Items.RED_TULIP)
			|| stack.is(net.minecraft.world.item.Items.ORANGE_TULIP)
			|| stack.is(net.minecraft.world.item.Items.WHITE_TULIP)
			|| stack.is(net.minecraft.world.item.Items.PINK_TULIP)
			|| stack.is(net.minecraft.world.item.Items.COOKIE)
			|| stack.is(net.minecraft.world.item.Items.BOOK)
			|| stack.is(net.minecraft.world.item.Items.AMETHYST_SHARD)
			|| stack.is(net.minecraft.world.item.Items.APPLE);
	}
}
