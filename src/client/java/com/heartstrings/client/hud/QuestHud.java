package com.heartstrings.client.hud;

import com.heartstrings.net.ModPayloads;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** HUD-трекер активного квеста (левый верхний угол). */
public final class QuestHud {
	private static volatile ModPayloads.SyncQuest current = ModPayloads.SyncQuest.empty();

	private QuestHud() {
	}

	/** Вызывается клиентом при получении пакета синхронизации. */
	public static void update(ModPayloads.SyncQuest payload) {
		current = payload;
	}

	public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
		ModPayloads.SyncQuest quest = current;
		if (quest == null || quest.titleKey().isEmpty()) {
			return;
		}

		Minecraft minecraft = Minecraft.getInstance();
		Font font = minecraft.font;

		Component title = Component.translatable(quest.titleKey());
		Component step = quest.stepKey().isEmpty()
			? Component.empty()
			: Component.translatable(quest.stepKey(), quest.progress() + "/" + quest.target());

		int x = 8;
		int y = 8;
		int width = Math.max(font.width(title), font.width(step)) + 10;

		graphics.fill(x - 4, y - 4, x - 4 + width, y + 24, 0x66000000);
		// Цвета с нулевой альфой drawString в 1.21.11 не рисует — только 0xFFRRGGBB.
		graphics.drawString(font, title, x, y, 0xFFFFD700);
		graphics.drawString(font, step, x, y + 11, 0xFFE0E0E0);
	}
}
