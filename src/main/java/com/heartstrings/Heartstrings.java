package com.heartstrings;

import com.heartstrings.command.ModCommands;
import com.heartstrings.data.HeartAttachments;
import com.heartstrings.net.Dialogues;
import com.heartstrings.net.ModPayloads;
import com.heartstrings.quest.QuestManager;
import com.heartstrings.quest.Quests;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Heartstrings — мод о отношениях с девушками-компаньонами.
 *
 * <p>Основные системы:
 * <ul>
 *   <li>{@link com.heartstrings.entity.GirlEntity} — NPC-девушки, появляющиеся у игрока через несколько дней;</li>
 *   <li>отношения: диалоги, подарки, уровни близости, предложения руки и сердца;</li>
 *   <li>личные романтические квесты ({@link Quests}) с отслеживанием на HUD;</li>
 *   <li>все данные игрока хранятся во вложении {@link HeartAttachments#HEART}.</li>
 * </ul>
 */
public class Heartstrings implements ModInitializer {
	public static final String MOD_ID = "heartstrings";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/** Через сколько тиков выживания появляется каждая из девушек (3 дня = 3 * 24000). */
	public static final long[] SPAWN_DAYS = {3, 5, 7, 9, 11};

	@Override
	public void onInitialize() {
		ModEntities.init();
		ModItems.init();
		ModPayloads.register();
		HeartAttachments.register();

		registerCreativeTabs();
		registerEvents();
		ModCommands.register();

		LOGGER.info("Heartstrings загружен. Девушки появятся через {} дней выживания!", SPAWN_DAYS[0]);
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	private static void registerCreativeTabs() {
		ItemGroupEvents.modifyEntriesEvent(tabKey("spawn_eggs")).register(entries -> entries.accept(ModItems.GIRL_SPAWN_EGG));
		ItemGroupEvents.modifyEntriesEvent(tabKey("ingredients")).register(entries -> {
			entries.accept(ModItems.BOUQUET);
			entries.accept(ModItems.RING);
			entries.accept(ModItems.MEDALLION);
		});
		ItemGroupEvents.modifyEntriesEvent(tabKey("food_and_drinks")).register(entries -> entries.accept(ModItems.CHOCOLATE));
	}

	private static ResourceKey<CreativeModeTab> tabKey(String id) {
		return ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace(id));
	}

	private static void registerEvents() {
		// Тик сервера: старение игроков, появление девушек, проверка шагов квестов, бонусы за брак.
		ServerTickEvents.END_SERVER_TICK.register(QuestManager::tick);

		// Убийства для боевых шагов квестов.
		ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((world, entity, killedEntity, damageSource) -> {
			if (entity instanceof ServerPlayer player) {
				QuestManager.onKill(player, killedEntity);
			}
		});

		// Регистрация приёмника выбора в диалоге для каждого подключения.
		ServerPlayConnectionEvents.INIT.register((handler, server) ->
			ServerPlayNetworking.registerReceiver(handler, ModPayloads.DIALOGUE_CHOICE, (payload, context) ->
				Dialogues.onChoice(context.player(), payload.girlId(), payload.choice())));

		// Первичная синхронизация состояния квестов при входе в мир.
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
			QuestManager.sync(handler.player));
	}
}
