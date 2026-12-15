package com.gingewe.control.client;

import com.gingewe.control.input.InputScopeService;
import com.gingewe.control.input.InputStage;
import com.gingewe.control.input.InputTrace;
import com.gingewe.control.input.RouteStep;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Minimal overlay that shows the observed Input Scope route. Bounded and allocation-light:
 * it uses reusable line buffers, only renders while Input Scope is active and armed or
 * holding a last trace, and only builds short text lines for that state.
 */
public final class InputScopeOverlayRenderer {
	private static final int PANEL_BG = 0xE6121B29;
	private static final int BORDER = 0xFF2A3F66;
	private static final int ACCENT = 0xFFA9C4FF;
	private static final int TEXT = 0xFFE8EEF8;
	private static final int MUTED = 0xFF8E9BB1;
	private static final int WARN = 0xFFE6B450;
	private static final int SUCCESS = 0xFF4CC38A;
	private static final int MAX_LINES = 24;
	private static final String[] LINE_TEXT = new String[MAX_LINES];
	private static final int[] LINE_COLOR = new int[MAX_LINES];

	private InputScopeOverlayRenderer() {
	}

	public static void render(GuiGraphics g, InputScopeService service, long now) {
		boolean armed = service.isArmed();
		InputTrace trace = service.lastTrace();
		if (!armed && trace == null) {
			return;
		}
		Font font = Minecraft.getInstance().font;
		int lineCount = 0;
		LINE_TEXT[lineCount] = "Input Scope (Experimental)";
		LINE_COLOR[lineCount++] = ACCENT;
		if (armed) {
			long remaining = service.remainingMillis(now);
			long tenths = remaining / 100L;
			LINE_TEXT[lineCount] = "ARMED " + (tenths / 10L) + "." + (tenths % 10L) + "s - Space/E/F or letter Q";
			LINE_COLOR[lineCount++] = WARN;
		} else {
			LINE_TEXT[lineCount] = "Disarmed - press the Input Scope hotkey to arm";
			LINE_COLOR[lineCount++] = MUTED;
		}
		if (trace != null) {
			String context = trace.gameplayContext() ? "Gameplay" : "Screen: " + trace.screenContext();
			LINE_TEXT[lineCount] = "Key: " + trace.key().label() + " (" + trace.key().actionLabel() + ") - " + context;
			LINE_COLOR[lineCount++] = TEXT;
			for (RouteStep step : trace.route()) {
				if (lineCount >= MAX_LINES) {
					break;
				}
				LINE_TEXT[lineCount] = (step.observed() ? "+ " : "- ") + step.label() + " - " + step.detail();
				LINE_COLOR[lineCount++] = step.observed() ? SUCCESS : MUTED;
			}
			if (!trace.gameplayContext() && trace.hasStage(InputStage.SCREEN_INPUT) && lineCount < MAX_LINES) {
				LINE_TEXT[lineCount] = "Different path: the open screen got input first.";
				LINE_COLOR[lineCount++] = WARN;
			}
		}

		int maxWidth = 140;
		for (int i = 0; i < lineCount; i++) {
			maxWidth = Math.max(maxWidth, font.width(LINE_TEXT[i]));
		}
		int windowWidth = Minecraft.getInstance().getWindow().getGuiScaledWidth();
		int windowHeight = Minecraft.getInstance().getWindow().getGuiScaledHeight();
		int available = Math.max(60, windowWidth - 20);
		int panelWidth = Math.min(available, maxWidth + 16);
		int panelHeight = lineCount * 10 + 12;
		int x = 10;
		int y = 10;
		if (y + panelHeight > windowHeight - 4) {
			y = Math.max(4, windowHeight - panelHeight - 4);
		}
		UiDraw.card(g, x, y, panelWidth, panelHeight, PANEL_BG, BORDER);
		int lineY = y + 7;
		for (int i = 0; i < lineCount; i++) {
			g.drawString(font, UiDraw.ellipsize(font, LINE_TEXT[i], panelWidth - 14), x + 8, lineY, LINE_COLOR[i], false);
			LINE_TEXT[i] = null;
			lineY += 10;
		}
	}
}
