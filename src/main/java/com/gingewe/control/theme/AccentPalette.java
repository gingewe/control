package com.gingewe.control.theme;

import java.util.Locale;

/**
 * Selectable accent colors for Control's own interface. Pure Java so it is testable.
 * Accent dim colors are graphite-tinted so selected rows stay calm on the dark theme.
 */
public enum AccentPalette {
	BLUE("blue", "Blue", 0xFF6C8CFF, 0xFF252B3B, 0xFFB5C5FF),
	VIOLET("violet", "Violet", 0xFFA48CFF, 0xFF2C283D, 0xFFD5CAFF),
	TEAL("teal", "Teal", 0xFF45CBB8, 0xFF1E3130, 0xFFA9EFE6),
	AMBER("amber", "Amber", 0xFFE8B45A, 0xFF362F21, 0xFFF4D9A4),
	ROSE("rose", "Rose", 0xFFEA86AB, 0xFF382731, 0xFFF5BFD3);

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
