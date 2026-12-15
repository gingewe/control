package com.gingewe.control.theme;

import java.util.Locale;

/**
 * Selectable accent colors for Control's own interface. Pure Java so it is testable.
 */
public enum AccentPalette {
	BLUE("blue", "Blue", 0xFF5B8CFF, 0xFF243A63, 0xFFA9C4FF),
	VIOLET("violet", "Violet", 0xFF9A7BFF, 0xFF352A63, 0xFFD0C2FF),
	TEAL("teal", "Teal", 0xFF3EC7B4, 0xFF1E4A46, 0xFFA8EFE6),
	AMBER("amber", "Amber", 0xFFE5AE4B, 0xFF4D3B1C, 0xFFF4D9A4),
	ROSE("rose", "Rose", 0xFFE67AA2, 0xFF4F2939, 0xFFF5BFD3);

	public static final String DEFAULT_KEY = "blue";

	private final String key;
	private final String label;
	private final int accent;
	private final int accentDim;
	private final int accentText;

	AccentPalette(String key, String label, int accent, int accentDim, int accentText) {
		this.key = key;
		this.label = label;
		this.accent = accent;
		this.accentDim = accentDim;
		this.accentText = accentText;
	}

	public String key() {
		return key;
	}

	public String label() {
		return label;
	}

	public int accent() {
		return accent;
	}

	public int accentDim() {
		return accentDim;
	}

	public int accentText() {
		return accentText;
	}

	public AccentPalette next() {
		AccentPalette[] values = values();
		return values[(ordinal() + 1) % values.length];
	}

	public static AccentPalette fromKey(String key) {
		if (key != null) {
			String normalized = key.trim().toLowerCase(Locale.ROOT);
			for (AccentPalette palette : values()) {
				if (palette.key.equals(normalized)) {
					return palette;
				}
			}
		}
		return BLUE;
	}

	public static String sanitize(String key) {
		return fromKey(key).key;
	}
}
