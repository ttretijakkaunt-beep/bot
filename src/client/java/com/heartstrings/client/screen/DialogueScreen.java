package com.heartstrings.client.screen;

import com.heartstrings.net.ModPayloads;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Экран диалога с девушкой.
 *
 * <p>Компактная панель с акцентной рамкой (цвет зависит от настроения/брака),
 * строкой имени и чипом настроения, сердечками близости, сообщением
 * и плоскими кнопками-вариантами с цветными маркерами действий.
 */
public class DialogueScreen extends Screen {
	private static final int PANEL_WIDTH = 280;
	private static final int PAD = 10;
	private static final int BTN_H = 16;
	private static final int BTN_GAP = 2;
	/** Высота шапки: имя + настроение + сердечки + разделитель. */
	private static final int HEADER_H = 31;

	private final ModPayloads.OpenDialogue data;
	private final List<FormattedCharSequence> messageLines = new ArrayList<>();

	private int panelX;
	private int panelTop;
	private int panelBottom;

	public DialogueScreen(ModPayloads.OpenDialogue data) {
		super(Component.translatable("girl.heartstrings." + com.heartstrings.Girls.key(data.girlIndex())));
		this.data = data;
	}

	@Override
	protected void init() {
		this.messageLines.clear();
		this.messageLines.addAll(this.font.split(this.messageComponent(), PANEL_WIDTH - PAD * 2));

		int messageHeight = this.messageLines.size() * 10 + 4;
		int buttonCount = this.data.options().length;
		int buttonBlock = buttonCount == 0 ? 0 : buttonCount * BTN_H + (buttonCount - 1) * BTN_GAP;
		int contentHeight = HEADER_H + messageHeight + buttonBlock + PAD;

		this.panelX = (this.width - PANEL_WIDTH) / 2;
		this.panelTop = Math.max(12, (this.height - contentHeight) / 2 - 8);
		this.panelBottom = this.panelTop + contentHeight;

		int buttonY = this.panelTop + HEADER_H + messageHeight + 4;
		for (String option : this.data.options()) {
			this.addRenderableWidget(new FlatOptionButton(
				this.panelX + PAD, buttonY, PANEL_WIDTH - PAD * 2, BTN_H,
				optionLabel(option), button -> this.choose(option), accentFor(option)));
			buttonY += BTN_H + BTN_GAP;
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

	/** Цвет маркера действия: каждый тип кнопки — свой цвет. */
	private static int accentFor(String option) {
		if (option.startsWith("ans.")) {
			return 0xFF7FB3FF;
		}
		return switch (option) {
			case "talk" -> 0xFFFF6B9D;
			case "quest" -> 0xFFFFD700;
			case "follow" -> 0xFF55FF55;
			case "walk" -> 0xFF55D7FF;
			case "quiz" -> 0xFFB266FF;
			case "hide" -> 0xFFFF8C42;
			case "sethome", "gohome" -> 0xFFFFCC66;
			case "propose" -> 0xFFFF4D88;
			default -> 0xFF888888;
		};
	}

	/** Рамка панели: красная — обижена, золотая — замужем, синяя — обычное. */
	private int accentColor() {
		if (this.data.mood() == 3) {
			return 0xFFFF5555;
		}
		if ((this.data.flags() & ModPayloads.FLAG_MARRIED) != 0) {
			return 0xFFFFD700;
		}
		return 0xFF5555FF;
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
		// Ровное затемнение мира — панель читается поверх любого пейзажа.
		graphics.fill(0, 0, this.width, this.height, 0x99000000);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int accent = this.accentColor();
		int right = this.panelX + PANEL_WIDTH;
		int mood = this.data.mood();

		// Рамка и фон с градиентом (у обиженной — с красным оттенком).
		graphics.fill(this.panelX - 2, this.panelTop - 2, right + 2, this.panelBottom + 2, accent);
		int bgTop = mood == 3 ? 0xF026141A : 0xF0161626;
		graphics.fillGradient(this.panelX - 1, this.panelTop - 1, right + 1, this.panelBottom + 1,
			bgTop, 0xE80A0A14);
		// Акцентная полоса сверху.
		graphics.fill(this.panelX - 2, this.panelTop - 2, right + 2, this.panelTop, accent);

		// Имя: серо-голубое, у обиженной красное, у жены золотое.
		int nameColor = mood == 3 ? 0xFFFF5555
			: ((this.data.flags() & ModPayloads.FLAG_MARRIED) != 0 ? 0xFFFFD700 : 0xFF55FFFF);
		graphics.drawString(this.font, this.title, this.panelX + PAD, this.panelTop + 4, nameColor, true);

		// Чип настроения справа. Важно: drawString в 1.21.11 не рисует текст
		// с нулевой альфой — цвета всегда 0xFFRRGGBB.
		Component moodText = Component.translatable("heartstrings.mood." + mood);
		int moodColor = switch (mood) {
			case 3 -> 0xFFFF5555;
			case 2 -> 0xFFFFAA00;
			case 1 -> 0xFF55FF55;
			default -> 0xFF999999;
		};
		int moodWidth = this.font.width(moodText.getString());
		int chipX = right - PAD - moodWidth - 8;
		graphics.fill(chipX, this.panelTop + 3, chipX + moodWidth + 8, this.panelTop + 14, 0x90000000);
		graphics.drawString(this.font, moodText, chipX + 4, this.panelTop + 5, moodColor, true);

		// Сердечки близости и уровень отношений.
		graphics.drawString(this.font, this.heartsLine(), this.panelX + PAD, this.panelTop + 16, 0xFFFF5577, true);
		String tier = Component.translatable("heartstrings.level." + this.data.tier()).getString();
		graphics.drawString(this.font, tier, right - PAD - this.font.width(tier), this.panelTop + 16, 0xFF999999, true);

		// Разделитель.
		graphics.fill(this.panelX + PAD, this.panelTop + 27, right - PAD, this.panelTop + 28, 0x33FFFFFF);

		// Сообщение.
		int y = this.panelTop + HEADER_H;
		for (FormattedCharSequence line : this.messageLines) {
			graphics.drawString(this.font, line, this.panelX + PAD, y, 0xFFF2F2F2, true);
			y += 10;
		}

		// Подсказка закрытия.
		graphics.drawString(this.font, "ESC", right - PAD - this.font.width("ESC"),
			this.panelBottom - 9, 0xFF666666, false);

		// Кнопки (виджеты) — поверх панели.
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

	/** Плоская кнопка варианта: свой фон, цветной маркер действия, подсветка при наведении. */
	private static final class FlatOptionButton extends Button {
		private final int accent;

		FlatOptionButton(int x, int y, int width, int height, Component message, Button.OnPress onPress, int accent) {
			super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
			this.accent = accent;
		}

		@Override
		protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
			int x = this.getX();
			int y = this.getY();
			int w = this.getWidth();
			int h = this.getHeight();
			boolean hover = this.isHovered() || this.isFocused();

			// Фон кнопки.
			graphics.fill(x, y, x + w, y + h, hover ? 0xE82C2C48 : 0xC01A1A32);
			// Цветной маркер действия слева.
			graphics.fill(x + 4, y + 3, x + 7, y + h - 3, this.accent);
			// Рамка при наведении/фокусе.
			if (hover) {
				graphics.fill(x, y, x + w, y + 1, 0x80FFFFFF);
				graphics.fill(x, y + h - 1, x + w, y + h, 0x80FFFFFF);
				graphics.fill(x, y, x + 1, y + h, 0x80FFFFFF);
				graphics.fill(x + w - 1, y, x + w, y + h, 0x80FFFFFF);
			}

			Font font = Minecraft.getInstance().font;
			int textY = y + (h - 8) / 2;
			graphics.drawString(font, this.getMessage(), x + 12, textY, hover ? 0xFFFFFFFF : 0xFFE0E0E0, true);
		}
	}
}
