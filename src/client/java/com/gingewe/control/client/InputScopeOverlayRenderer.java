package com.gingewe.control.client;

import com.gingewe.control.input.InputScopeService;
import com.gingewe.control.input.InputStage;
import com.gingewe.control.input.InputTrace;
import com.gingewe.control.input.RouteStep;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/**
 * Minimal overlay that shows the observed Input Scope route. Bounded and allocation-light:
 * it only renders while Input Scope is active and armed or holding a last trace.
 */
public final class InputScopeOverlayRenderer {
	private static final int PANEL_BG = 0xE6121B29;
	private static final int BORDER = 0xFF2A3F66;
	private static final int ACCENT = 0xFFA9C4FF;
	private static final int TEXT = 0xFFE8EEF8;
	private static final int MUTED = 0xFF8E9BB1;
	private static final int WARN = 0xFFE6B450;
	private static final int SUCCESS = 0xFF4CC38A;

	private record Line(String text, int color) {
	}

	private InputScopeOverlayRenderer() {
	}

	public static void render(GuiGraphics g, InputScopeService service, long now) {
		boolean armed = service.isArmed();
		InputTrace trace = service.lastTrace();
		if (!armed && trace == null) {
			return;
		}
		Font font = Minecraft.getInstance().font;
		List<Line> lines = new ArrayList<>();
		lines.add(new Line("Input Scope (Experimental)", ACCENT));
		if (armed) {
			long remaining = service.remainingMillis(now);
			long tenths = remaining / 100L;
			lines.add(new Line("ARMED - " + (tenths / 10L) + "." + (tenths % 10L) + "s left - press Space, E, F or Q", WARN));
		} else {
			lines.add(new Line("Disarmed - press the Input Scope hotkey to arm again", MUTED));
		}
		if (trace != null) {
			String context = trace.gameplayContext() ? "Gameplay" : "Screen: " + trace.screenContext();
			lines.add(new Line("Key: " + trace.key().label() + " (" + trace.key().actionLabel() + ") - " + context, TEXT));
			for (RouteStep step : trace.route()) {
				if (step.observed()) {
					lines.add(new Line("+ " + step.label() + " - " + step.detail(), SUCCESS));
				} else {
					lines.add(new Line("- " + step.label() + " - " + step.detail(), MUTED));
				}
			}
			if (!trace.gameplayContext() && trace.hasStage(InputStage.SCREEN_INPUT)) {
				lines.add(new Line("Different path: the open screen received input before gameplay keybinds.", WARN));
			}
		}

		int maxWidth = 140;
		for (Line line : lines) {
			maxWidth = Math.max(maxWidth, font.width(line.text()));
		}
		int windowWidth = Minecraft.getInstance().getWindow().getGuiScaledWidth();
		int windowHeight = Minecraft.getInstance().getWindow().getGuiScaledHeight();
		int available = Math.max(60, windowWidth - 20);
		int panelWidth = Math.min(available, maxWidth + 16);
		int panelHeight = lines.size() * 10 + 12;
		int x = 10;
		int y = 10;
		if (y + panelHeight > windowHeight - 4) {
			y = Math.max(4, windowHeight - panelHeight - 4);
		}
		UiDraw.card(g, x, y, panelWidth, panelHeight, PANEL_BG, BORDER);
		int lineY = y + 7;
		for (Line line : lines) {
			g.drawString(font, UiDraw.ellipsize(font, line.text(), panelWidth - 14), x + 8, lineY, line.color(), false);
			lineY += 10;
		}
	}
}
