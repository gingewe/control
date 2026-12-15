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
import java.util.Locale;

/**
 * Minimal overlay that shows the observed Input Scope route. Bounded and allocation-light:
 * it only renders while Input Scope is active and armed or holding a last trace.
 */
public final class InputScopeOverlayRenderer {
	private static final int PANEL_BG = 0xE6141B26;
	private static final int BORDER = 0xFF2A3F66;
	private static final int ACCENT = 0xFFA9C4FF;
	private static final int TEXT = 0xFFE6ECF5;
	private static final int MUTED = 0xFF8B98AD;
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
			lines.add(new Line("ARMED - " + String.format(Locale.ROOT, "%.1f", remaining / 1000.0) + "s left - press Space or E", WARN));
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

		int maxWidth = 120;
		for (Line line : lines) {
			maxWidth = Math.max(maxWidth, font.width(line.text()));
		}
		int windowWidth = Minecraft.getInstance().getWindow().getGuiScaledWidth();
		int windowHeight = Minecraft.getInstance().getWindow().getGuiScaledHeight();
		int available = Math.max(60, windowWidth - 20);
		int panelWidth = Math.min(available, maxWidth + 14);
		int panelHeight = lines.size() * 10 + 10;
		int x = 8;
		int y = 8;
		if (y + panelHeight > windowHeight - 4) {
			y = Math.max(4, windowHeight - panelHeight - 4);
		}
		UiDraw.card(g, x, y, panelWidth, panelHeight, PANEL_BG, BORDER);
		int lineY = y + 6;
		for (Line line : lines) {
			g.drawString(font, UiDraw.ellipsize(font, line.text(), panelWidth - 12), x + 7, lineY, line.color(), false);
			lineY += 10;
		}
	}
}
