package com.gingewe.control.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/**
 * Small shared drawing and text helpers for Control's native UI.
 * Draws only simple fills and text so shader packs and render mods stay compatible.
 */
public final class UiDraw {
	public static final int BG_TOP = 0xFF090D14;
	public static final int BG_BOTTOM = 0xFF101826;
	public static final int SIDEBAR = 0xFF0C121C;
	public static final int PANEL = 0xFF121B29;
	public static final int PANEL_ALT = 0xFF1A2638;
	public static final int BORDER = 0xFF223149;
	public static final int ACCENT = 0xFF5B8CFF;
	public static final int ACCENT_DIM = 0xFF243A63;
	public static final int ACCENT_TEXT = 0xFFA9C4FF;
	public static final int TEXT = 0xFFE8EEF8;
	public static final int MUTED = 0xFF8E9BB1;
	public static final int FAINT = 0xFF5E6B80;
	public static final int SUCCESS = 0xFF4CC38A;
	public static final int WARN = 0xFFE6B450;
	public static final int DANGER = 0xFFE06C75;
	public static final int BUTTON = 0xFF223149;
	public static final int BUTTON_HOVER = 0xFF2D3F5C;

	public enum Icon {
		OVERVIEW, MODULES, INSPECTOR, COMMAND, CUBE, PULSE, RECEIPT, GEAR, INFO
	}

	private UiDraw() {
	}

	/** Rect with a subtle 3-step rounded corner. */
	public static void rounded(GuiGraphics g, int x, int y, int w, int h, int color) {
		if (w <= 0 || h <= 0) {
			return;
		}
		if (w < 6 || h < 6) {
			g.fill(x, y, x + w, y + h, color);
			return;
		}
		g.fill(x + 2, y, x + w - 2, y + 1, color);
		g.fill(x + 1, y + 1, x + w - 1, y + 2, color);
		g.fill(x, y + 2, x + w, y + h - 2, color);
		g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
		g.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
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
		int dots = font.width("...");
		if (maxWidth <= dots) {
			return "...";
		}
		return font.plainSubstrByWidth(text, maxWidth - dots) + "...";
	}

	public static List<String> wrap(Font font, String text, int maxWidth) {
		List<String> lines = new ArrayList<>();
		if (text == null || text.isEmpty() || maxWidth <= 0) {
			return lines;
		}
		String[] paragraphs = text.split("\n", -1);
		for (String paragraph : paragraphs) {
			wrapParagraph(font, paragraph, maxWidth, lines);
		}
		return lines;
	}

	private static void wrapParagraph(Font font, String text, int maxWidth, List<String> lines) {
		if (text == null || text.isEmpty()) {
			lines.add("");
			return;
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
	}

	public static int badgeWidth(Font font, String text) {
		return font.width(text) + 7;
	}

	public static void badge(GuiGraphics g, Font font, String text, int x, int y, int textColor, int background) {
		if (text == null || text.isEmpty()) {
			return;
		}
		int w = badgeWidth(font, text);
		rounded(g, x, y, w, 11, background);
		g.drawString(font, text, x + 3, y + 2, textColor, false);
	}

	public static void bar(GuiGraphics g, int x, int y, int w, int h, double fraction, int track, int fill) {
		if (w <= 0 || h <= 0) {
			return;
		}
		rounded(g, x, y, w, h, track);
		int filled = (int) Math.round(Math.max(0.0, Math.min(1.0, fraction)) * w);
		if (filled > 0) {
			rounded(g, x, y, Math.max(Math.min(filled, w), Math.min(w, 3)), h, fill);
		}
	}

	/** Original code-drawn 9x9 icon masks. */
	public static void icon(GuiGraphics g, Icon icon, int x, int y, int size, int color) {
		if (icon == null) {
			return;
		}
		int u = Math.max(1, size / 9);
		switch (icon) {
			case OVERVIEW -> {
				px(g, x, y, u, 0, 0, 4, 4, color);
				px(g, x, y, u, 5, 0, 4, 4, color);
				px(g, x, y, u, 0, 5, 4, 4, color);
				px(g, x, y, u, 5, 5, 4, 4, color);
			}
			case MODULES -> {
				px(g, x, y, u, 0, 1, 9, 2, color);
				px(g, x, y, u, 0, 4, 6, 2, color);
				px(g, x, y, u, 0, 7, 9, 2, color);
				px(g, x, y, u, 7, 4, 2, 2, color);
			}
			case INSPECTOR -> {
				px(g, x, y, u, 1, 0, 5, 1, color);
				px(g, x, y, u, 0, 1, 1, 3, color);
				px(g, x, y, u, 6, 1, 1, 3, color);
				px(g, x, y, u, 1, 4, 3, 1, color);
				px(g, x, y, u, 5, 4, 2, 2, color);
				px(g, x, y, u, 7, 6, 2, 2, color);
				px(g, x, y, u, 2, 2, 3, 2, color);
			}
			case COMMAND -> {
				px(g, x, y, u, 4, 0, 2, 3, color);
				px(g, x, y, u, 2, 3, 5, 2, color);
				px(g, x, y, u, 1, 5, 2, 3, color);
				px(g, x, y, u, 3, 7, 2, 2, color);
			}
			case CUBE -> {
				px(g, x, y, u, 3, 0, 3, 1, color);
				px(g, x, y, u, 1, 1, 2, 1, color);
				px(g, x, y, u, 6, 1, 2, 1, color);
				px(g, x, y, u, 0, 2, 1, 5, color);
				px(g, x, y, u, 8, 2, 1, 5, color);
				px(g, x, y, u, 1, 7, 2, 1, color);
				px(g, x, y, u, 6, 7, 2, 1, color);
				px(g, x, y, u, 3, 8, 3, 1, color);
				px(g, x, y, u, 4, 3, 1, 5, color);
				px(g, x, y, u, 2, 2, 2, 1, color);
				px(g, x, y, u, 5, 2, 2, 1, color);
			}
			case PULSE -> {
				px(g, x, y, u, 0, 4, 2, 5, color);
				px(g, x, y, u, 3, 2, 2, 5, color);
				px(g, x, y, u, 6, 0, 2, 5, color);
			}
			case RECEIPT -> {
				px(g, x, y, u, 1, 0, 7, 1, color);
				px(g, x, y, u, 1, 1, 1, 7, color);
				px(g, x, y, u, 7, 1, 1, 7, color);
				px(g, x, y, u, 1, 8, 7, 1, color);
				px(g, x, y, u, 3, 2, 4, 1, color);
				px(g, x, y, u, 3, 4, 4, 1, color);
				px(g, x, y, u, 3, 6, 3, 1, color);
			}
			case GEAR -> {
				px(g, x, y, u, 3, 0, 3, 1, color);
				px(g, x, y, u, 3, 8, 3, 1, color);
				px(g, x, y, u, 0, 3, 1, 3, color);
				px(g, x, y, u, 8, 3, 1, 3, color);
				px(g, x, y, u, 2, 2, 5, 5, color);
				px(g, x, y, u, 3, 3, 3, 3, 0x00000000);
				px(g, x, y, u, 4, 4, 1, 1, color);
			}
			case INFO -> {
				px(g, x, y, u, 3, 0, 3, 1, color);
				px(g, x, y, u, 1, 1, 2, 1, color);
				px(g, x, y, u, 6, 1, 2, 1, color);
				px(g, x, y, u, 0, 2, 1, 5, color);
				px(g, x, y, u, 8, 2, 1, 5, color);
				px(g, x, y, u, 1, 7, 2, 1, color);
				px(g, x, y, u, 6, 7, 2, 1, color);
				px(g, x, y, u, 3, 8, 3, 1, color);
				px(g, x, y, u, 4, 2, 1, 1, color);
				px(g, x, y, u, 4, 4, 1, 4, color);
			}
		}
	}

	private static void px(GuiGraphics g, int x, int y, int u, int gx, int gy, int gw, int gh, int color) {
		if ((color >>> 24) == 0) {
			return;
		}
		g.fill(x + gx * u, y + gy * u, x + (gx + gw) * u, y + (gy + gh) * u, color);
	}
}
