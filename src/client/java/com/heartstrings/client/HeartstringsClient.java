package com.heartstrings.client;

import com.heartstrings.Heartstrings;
import com.heartstrings.ModEntities;
import com.heartstrings.client.hud.QuestHud;
import com.heartstrings.client.render.GirlRenderer;
import com.heartstrings.client.screen.DialogueScreen;
import com.heartstrings.net.ModPayloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

/** Клиентская инициализация: рендереры, HUD и приём пакетов. */
public class HeartstringsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		// Рендерер девушки (скин по её индексу).
		EntityRendererRegistry.register(ModEntities.GIRL, GirlRenderer::new);

		// Экран диалога.
		ClientPlayNetworking.registerGlobalReceiver(ModPayloads.OPEN_DIALOGUE, (payload, context) ->
			context.client().execute(() -> context.client().setScreen(new DialogueScreen(payload))));

		// Трекер квеста на HUD.
		ClientPlayNetworking.registerGlobalReceiver(ModPayloads.SYNC_QUEST, (payload, context) ->
			context.client().execute(() -> QuestHud.update(payload)));

		// Отслеживание квеста в левом верхнем углу.
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS,
			Heartstrings.id("quest_hud"), QuestHud::render);

		Heartstrings.LOGGER.info("Heartstrings (клиент) загружен");
	}
}
