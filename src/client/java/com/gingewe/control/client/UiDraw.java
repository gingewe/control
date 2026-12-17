package com.gingewe.control.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Small shared drawing and text helpers for Control's native UI.
 * Draws only simple fills and text so shader packs and render mods stay compatible.
 */
public final class UiDraw {
	public static final int BG_TOP = 0xFF0D0E10;
	public static final int BG_BOTTOM = 0xFF15171A;
	public static final int SIDEBAR = 0xFF121316;
	public static final int PANEL = 0xFF181A1D;
	public static final int PANEL_ALT = 0xFF202226;
	public static final int INPUT = 0xFF121316;
	public static final int BORDER = 0xFF292C31;
	public static final int ACCENT = 0xFF6C8CFF;
	public static final int ACCENT_DIM = 0xFF252B3B;
	public static final int ACCENT_TEXT = 0xFFB5C5FF;
	public static final int TEXT = 0xFFF2F3F5;
	public static final int MUTED = 0xFFA5A9B3;
	public static final int FAINT = 0xFF70747E;
	public static final int SUCCESS = 0xFF56C596;
	public static final int WARN = 0xFFE7B45C;
	public static final int DANGER = 0xFFE07078;
	public static final int BUTTON = 0xFF23262B;
	public static final int BUTTON_HOVER = 0xFF2F333A;

	public enum Icon {
		OVERVIEW, TOOLS, DIAGNOSTICS, MODULES, INSPECTOR, COMMAND, CUBE, PULSE, RECEIPT, GEAR, INFO, SEARCH, POWER,
		PLAY, STOP, SOUND, STAR, PIN
	}

	/**
	 * Control's original isometric power-block mark on a 16x16 grid
	 * (t = top face, l = left face, r = right face, c = core, g = power glyph).
	 */
	private static final String[] BRAND_MASK = {
			"................",
			".......tt.......",
			".....tttttt.....",
			"...tttcggcttt...",
			".ltttccggcctttr.",
			".lllcccggcccrrr.",
			".llccggggggccrr.",
			".llcggcggcggcrr.",
			".llcggccccggcrr.",
			".llcggccccggcrr.",
			".lllggccccggrrr.",
			".llllgccccgrrrr.",
			"...lllccccrrr...",
			".....lllrrr.....",
			".......lr.......",
			"................"
	};

	/** Draws the original isometric power-block logo in the given accent colors. */
	public static void brand(GuiGraphics g, int x, int y, int size, int topColor, int leftColor, int rightColor,
			int coreColor, int glyphColor) {
		if (size <= 0) {
			return;
		}
		for (int row = 0; row < BRAND_MASK.length; row++) {
			String line = BRAND_MASK[row];
			int y0 = y + row * size / BRAND_MASK.length;
			int y1 = y + (row + 1) * size / BRAND_MASK.length;
			if (y1 <= y0) {
				continue;
			}
			for (int col = 0; col < line.length(); col++) {
				char cell = line.charAt(col);
				if (cell == '.') {
					continue;
				}
				int color = switch (cell) {
					case 't' -> topColor;
					case 'l' -> leftColor;
					case 'r' -> rightColor;
					case 'c' -> coreColor;
					case 'g' -> glyphColor;
					default -> 0;
				};
				if (color == 0) {
					continue;
				}
				int x0 = x + col * size / line.length();
				int x1 = x + (col + 1) * size / line.length();
				if (x1 > x0) {
					g.fill(x0, y0, x1, y1, color);
				}
			}
		}
	}

	/** Darkens an ARGB fill while keeping its alpha. */
	public static int shade(int color, float factor) {
		int a = color >>> 24;
		int r = Math.max(0, Math.min(255, (int) (((color >> 16) & 0xFF) * factor)));
		int gr = Math.max(0, Math.min(255, (int) (((color >> 8) & 0xFF) * factor)));
		int b = Math.max(0, Math.min(255, (int) ((color & 0xFF) * factor)));
		return (a << 24) | (r << 16) | (gr << 8) | b;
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

	/** Card header with a small accent marker for hierarchy without extra text. */
	public static void cardTitle(GuiGraphics g, Font font, String text, int x, int y, int accent) {
		g.fill(x, y + 1, x + 2, y + 8, accent);
		g.drawString(font, text, x + 6, y, accent, false);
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
		int currentWidth = 0;
		int spaceWidth = font.width(" ");
		for (String word : words) {
			int wordWidth = font.width(word);
			if (current.length() == 0) {
				if (wordWidth <= maxWidth) {
					current.append(word);
					currentWidth = wordWidth;
				} else {
					lines.add(ellipsize(font, word, maxWidth));
				}
			} else if (currentWidth + spaceWidth + wordWidth <= maxWidth) {
				current.append(' ').append(word);
				currentWidth += spaceWidth + wordWidth;
			} else {
				lines.add(current.toString());
				current.setLength(0);
				currentWidth = 0;
				if (wordWidth > maxWidth) {
					lines.add(ellipsize(font, word, maxWidth));
				} else {
					current.append(word);
					currentWidth = wordWidth;
				}
			}
		}
		if (current.length() > 0) {
			lines.add(current.toString());
		}
	}

	public static int badgeWidth(Font font, String text) {
		return font.width(text) + 8;
	}

	public static void badge(GuiGraphics g, Font font, String text, int x, int y, int textColor, int background) {
		if (text == null || text.isEmpty()) {
			return;
		}
		int w = badgeWidth(font, text);
		rounded(g, x, y, w, 11, background);
		g.drawString(font, text, x + 4, y + 2, textColor, false);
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

	/**
	 * Draws a full texture preview into the given rectangle.
	 *
	 * GuiGraphics.blit(Identifier, int, int, int, int, float, float, float, float)
	 * takes (u0, u1, v0, v1) on 1.21.11, not (u0, v0, u1, v1). Passing
	 * 0, 0, 1, 1 sampled a zero-width UV column and showed a solid color.
	 */
	public static void preview(GuiGraphics g, Identifier textureId, int x, int y, int w, int h) {
		if (textureId == null || w <= 0 || h <= 0) {
			return;
		}
		g.blit(textureId, x, y, x + w, y + h, 0.0F, 1.0F, 0.0F, 1.0F);
	}

	/** Original code-drawn 9x9 icon masks. */
	public static void icon(GuiGraphics g, Icon icon, int x, int y, int size, int color) {
		if (icon == null) {
			return;
		}
		int u = Math.max(1, size / 9);
		switch (icon) {
			case OVERVIEW -> {
				// Three-panel dashboard layout, not four equal squares.
				px(g, x, y, u, 0, 0, 5, 9, color);
				px(g, x, y, u, 6, 0, 3, 4, color);
				px(g, x, y, u, 6, 5, 3, 4, color);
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
				px(g, x, y, u, 2, 2, 5, 1, color);
				px(g, x, y, u, 2, 6, 5, 1, color);
				px(g, x, y, u, 2, 2, 1, 5, color);
				px(g, x, y, u, 6, 2, 1, 5, color);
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
			case SEARCH -> {
				px(g, x, y, u, 2, 0, 4, 1, color);
				px(g, x, y, u, 1, 1, 1, 1, color);
				px(g, x, y, u, 6, 1, 1, 1, color);
				px(g, x, y, u, 0, 2, 1, 3, color);
				px(g, x, y, u, 7, 2, 1, 3, color);
				px(g, x, y, u, 1, 5, 1, 1, color);
				px(g, x, y, u, 6, 5, 1, 1, color);
				px(g, x, y, u, 2, 6, 3, 1, color);
				px(g, x, y, u, 6, 6, 2, 1, color);
				px(g, x, y, u, 7, 7, 2, 2, color);
			}
			case POWER -> {
				px(g, x, y, u, 4, 0, 1, 4, color);
				px(g, x, y, u, 1, 2, 1, 2, color);
				px(g, x, y, u, 7, 2, 1, 2, color);
				px(g, x, y, u, 1, 4, 2, 3, color);
				px(g, x, y, u, 6, 4, 2, 3, color);
				px(g, x, y, u, 2, 7, 5, 1, color);
				px(g, x, y, u, 3, 2, 1, 1, color);
				px(g, x, y, u, 5, 2, 1, 1, color);
			}
			case PLAY -> {
				px(g, x, y, u, 2, 1, 1, 7, color);
				px(g, x, y, u, 3, 2, 1, 5, color);
				px(g, x, y, u, 4, 3, 1, 3, color);
				px(g, x, y, u, 5, 4, 1, 1, color);
			}
			case STOP -> {
				px(g, x, y, u, 2, 2, 5, 5, color);
			}
			case SOUND -> {
				// Small speaker body and cone with a single sound wave.
				px(g, x, y, u, 1, 3, 2, 3, color);
				px(g, x, y, u, 3, 2, 1, 5, color);
				px(g, x, y, u, 4, 1, 1, 7, color);
				px(g, x, y, u, 6, 2, 1, 1, color);
				px(g, x, y, u, 7, 3, 1, 3, color);
				px(g, x, y, u, 6, 6, 1, 1, color);
			}
			case TOOLS -> {
				// Toolbox with handle and latch.
				px(g, x, y, u, 3, 0, 3, 1, color);
				px(g, x, y, u, 2, 1, 1, 1, color);
				px(g, x, y, u, 6, 1, 1, 1, color);
				px(g, x, y, u, 1, 2, 7, 1, color);
				px(g, x, y, u, 0, 3, 1, 5, color);
				px(g, x, y, u, 8, 3, 1, 5, color);
				px(g, x, y, u, 1, 8, 7, 1, color);
				px(g, x, y, u, 4, 4, 1, 3, color);
			}
			case DIAGNOSTICS -> {
				// Rounded monitor with a pulse trace.
				px(g, x, y, u, 1, 0, 7, 1, color);
				px(g, x, y, u, 0, 1, 1, 7, color);
				px(g, x, y, u, 8, 1, 1, 7, color);
				px(g, x, y, u, 1, 8, 7, 1, color);
				px(g, x, y, u, 2, 4, 1, 1, color);
				px(g, x, y, u, 3, 3, 1, 2, color);
				px(g, x, y, u, 4, 2, 1, 4, color);
				px(g, x, y, u, 5, 3, 1, 2, color);
				px(g, x, y, u, 6, 4, 1, 1, color);
			}
			case STAR -> {
				px(g, x, y, u, 4, 0, 1, 2, color);
				px(g, x, y, u, 3, 2, 3, 1, color);
				px(g, x, y, u, 0, 3, 9, 1, color);
				px(g, x, y, u, 1, 4, 7, 1, color);
				px(g, x, y, u, 2, 5, 5, 1, color);
				px(g, x, y, u, 2, 6, 2, 1, color);
				px(g, x, y, u, 5, 6, 2, 1, color);
				px(g, x, y, u, 1, 7, 2, 1, color);
				px(g, x, y, u, 6, 7, 2, 1, color);
				px(g, x, y, u, 0, 8, 1, 1, color);
				px(g, x, y, u, 8, 8, 1, 1, color);
			}
			case PIN -> {
				// Pushpin with a narrow point.
				px(g, x, y, u, 3, 0, 3, 1, color);
				px(g, x, y, u, 2, 1, 5, 2, color);
				px(g, x, y, u, 3, 3, 3, 1, color);
				px(g, x, y, u, 4, 4, 1, 2, color);
				px(g, x, y, u, 3, 6, 3, 1, color);
				px(g, x, y, u, 4, 7, 1, 2, color);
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
