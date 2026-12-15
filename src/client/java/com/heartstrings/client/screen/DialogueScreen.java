package com.heartstrings.client.screen;

import com.heartstrings.net.ModPayloads;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Экран диалога с девушкой: сообщение, сердечки близости и кнопки-варианты.
 * Любой выбор отправляется на сервер, который присылает обновлённый экран.
 */
public class DialogueScreen extends Screen {
	private static final int PANEL_WIDTH = 320;
	private static final int BUTTON_WIDTH = 200;
	private static final int BUTTON_HEIGHT = 20;

	private final ModPayloads.OpenDialogue data;
	private final List<FormattedCharSequence> messageLines = new ArrayList<>();

	public DialogueScreen(ModPayloads.OpenDialogue data) {
		super(Component.translatable("girl.heartstrings." + com.heartstrings.Girls.key(data.girlIndex())));
		this.data = data;
	}

	@Override
	protected void init() {
		this.messageLines.clear();
		Font font = this.font;
		int panelX = (this.width - PANEL_WIDTH) / 2;
		int textWidth = PANEL_WIDTH - 24;

		Component message = this.messageComponent();
		this.messageLines.addAll(font.split(message, textWidth));

		// Кнопки вариантов
		int buttonY = this.height / 2 + 40;
		for (String option : this.data.options()) {
			Component label = optionLabel(option);
			this.addRenderableWidget(Button.builder(label, button -> this.choose(option))
				.bounds((this.width - BUTTON_WIDTH) / 2, buttonY, BUTTON_WIDTH, BUTTON_HEIGHT)
				.build());
			buttonY += BUTTON_HEIGHT + 4;
		}
	}

	/** Подпись кнопки: ответы викторины — текст вопроса-ответа, остальные — option.*. */
	private static Component optionLabel(String option) {
		if (option.startsWith("ans.")) {
			String[] parts = option.split("\\.");
			if (parts.length == 3) {
				return Component.translatable("heartstrings.quiz.q" + parts[1] + ".a" + parts[2]);
			}
		}
		return Component.translatable("heartstrings.option." + option);
	}

	private void choose(String option) {
		if ("bye".equals(option)) {
			this.onClose();
			return;
		}
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
			new ModPayloads.DialogueChoice(this.data.girlId(), option));
		// Сервер пришлёт обновлённый экран (setScreen заменит этот).
	}

	private Component messageComponent() {
		Component[] args = new Component[this.data.messageArgs().length];
		for (int i = 0; i < args.length; i++) {
			String arg = this.data.messageArgs()[i];
			args[i] = arg.startsWith("lang:") ? Component.translatable(arg.substring(5)) : Component.literal(arg);
		}
		return Component.translatable(this.data.messageKey(), (Object[]) args);
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		// Полупрозрачная подложка вместо стандартного фона.
		graphics.fill(0, 0, this.width, this.height, 0x88000000);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int panelX = (this.width - PANEL_WIDTH) / 2;
		int panelTop = this.height / 2 - 70;
		int panelBottom = this.height / 2 + 34;

		// Панель
		graphics.fill(panelX - 6, panelTop - 6, panelX + PANEL_WIDTH + 6, panelBottom, 0xCC101018);
		graphics.fill(panelX - 6, panelTop - 6, panelX + PANEL_WIDTH + 6, panelTop - 4, 0xFF5555FF);

		// Имя и уровень отношений
		String name = this.title.getString();
		graphics.drawCenteredString(this.font, name, this.width / 2, panelTop, 0xFFFFFF);
		graphics.drawCenteredString(this.font, this.heartsLine(), this.width / 2, panelTop + 12, 0xFF5555);

		// Настроение девушки — справа от сердечек, цветом по состоянию.
		int mood = this.data.mood();
		Component moodText = Component.translatable("heartstrings.mood." + mood);
		int moodColor = switch (mood) {
			case 3 -> 0xFF5555;
			case 2 -> 0xFFAA00;
			case 1 -> 0x55FF55;
			default -> 0x888888;
		};
		graphics.drawString(this.font, moodText.getString(),
			panelX + PANEL_WIDTH - 6 - this.font.width(moodText.getString()),
			panelTop + 12, moodColor);

		// Сообщение
		int y = panelTop + 26;
		for (FormattedCharSequence line : this.messageLines) {
			graphics.drawString(this.font, line, panelX + 6, y, 0xE0E0E0);
			y += 10;
		}

		// Статус отношений снизу панели
		graphics.drawCenteredString(this.font,
			Component.translatable("heartstrings.level." + this.data.tier()),
			this.width / 2, panelBottom - 12, 0xAAAAAA);

		super.render(graphics, mouseX, mouseY, delta);
	}

	/** Строка сердечек: заполненные по близости (1 сердце = 10 близости). */
	private String heartsLine() {
		int filled = Math.min(10, this.data.affinity() / 10);
		StringBuilder hearts = new StringBuilder();
		for (int i = 0; i < 10; i++) {
			hearts.append(i < filled ? "\u2764" : "\u2661");
		}
		return hearts.toString();
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return true;
	}
}
