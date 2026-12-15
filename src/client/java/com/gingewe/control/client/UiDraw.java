package com.gingewe.control.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/**
 * Small shared drawing and text helpers for Control's native UI.
 */
public final class UiDraw {
	public static final int BG_TOP = 0xFF0B0F16;
	public static final int BG_BOTTOM = 0xFF111824;
	public static final int SIDEBAR = 0xFF10161F;
	public static final int PANEL = 0xFF151D29;
	public static final int PANEL_ALT = 0xFF1D2736;
	public static final int BORDER = 0xFF243044;
	public static final int ACCENT = 0xFF5B8CFF;
	public static final int ACCENT_DIM = 0xFF253A5E;
	public static final int ACCENT_TEXT = 0xFFA9C4FF;
	public static final int TEXT = 0xFFE6ECF5;
	public static final int MUTED = 0xFF8B98AD;
	public static final int FAINT = 0xFF5B677A;
	public static final int SUCCESS = 0xFF4CC38A;
	public static final int WARN = 0xFFE6B450;
	public static final int DANGER = 0xFFE06C75;
	public static final int BUTTON = 0xFF243044;
	public static final int BUTTON_HOVER = 0xFF2E3D55;

	private UiDraw() {
	}

	/** Rect with a subtle 2-step rounded corner. */
	public static void rounded(GuiGraphics g, int x, int y, int w, int h, int color) {
		if (w <= 0 || h <= 0) {
			return;
		}
		if (w < 4 || h < 4) {
			g.fill(x, y, x + w, y + h, color);
			return;
		}
		g.fill(x + 2, y, x + w - 2, y + h, color);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
		g.fill(x, y + 2, x + w, y + h - 2, color);
	}

	public static void card(GuiGraphics g, int x, int y, int w, int h, int fill, int border) {
		if (w <= 1 || h <= 1) {
			return;
		}
		rounded(g, x, y, w, h, border);
		rounded(g, x + 1, y + 1, w - 2, h - 2, fill);
	}

	public static String ellipsize(Font font, String text, int maxWidth) {
		if (text == null) {
			return "";
		}
		if (maxWidth <= 0) {
			return "";
		}
		if (font.width(text) <= maxWidth) {
			return text;
		}
		if (maxWidth <= font.width("...")) {
			return "...";
		}
		StringBuilder builder = new StringBuilder();
		int limit = maxWidth - font.width("...");
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (font.width(builder.toString() + c) > limit) {
				break;
			}
			builder.append(c);
		}
		return builder + "...";
	}

	public static List<String> wrap(Font font, String text, int maxWidth) {
		List<String> lines = new ArrayList<>();
		if (text == null || text.isEmpty() || maxWidth <= 0) {
			return lines;
		}
		String[] words = text.split(" ");
		StringBuilder current = new StringBuilder();
		for (String word : words) {
			String candidate = current.length() == 0 ? word : current + " " + word;
			if (font.width(candidate) <= maxWidth) {
				current.setLength(0);
				current.append(candidate);
			} else {
				if (current.length() > 0) {
					lines.add(current.toString());
					current.setLength(0);
				}
				if (font.width(word) > maxWidth) {
					lines.add(ellipsize(font, word, maxWidth));
				} else {
					current.append(word);
				}
			}
		}
		if (current.length() > 0) {
			lines.add(current.toString());
		}
		return lines;
	}

	public static int badgeWidth(Font font, String text) {
		return font.width(text) + 7;
	}

	public static void badge(GuiGraphics g, Font font, String text, int x, int y, int textColor, int background) {
		int w = badgeWidth(font, text);
		rounded(g, x, y, w, 10, background);
		g.drawString(font, text, x + 3, y + 1, textColor, false);
	}
}
