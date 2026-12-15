package com.gingewe.control.client;

import java.util.Locale;

public enum ControlPage {
	OVERVIEW("Overview", "Modules, keybinds and status"),
	MODULES("Modules", "Enable and configure modules"),
	INSPECTOR("Inspector", "Keybinds, conflicts and routes"),
	QUICK_ACTIONS("Quick Actions", "Search actions and settings"),
	PACK_XRAY("Pack X-Ray", "Targeted block resources"),
	PERFORMANCE("Performance Lab", "Frame, tick and memory stats"),
	RECEIPT("Change Receipt", "Mods and settings vs baseline"),
	SETTINGS("Settings", "Hotkeys, accent and config"),
	ABOUT("About", "Version, renderer and components");

	private final String title;
	private final String subtitle;

	ControlPage(String title, String subtitle) {
		this.title = title;
		this.subtitle = subtitle;
	}

	public String title() {
		return title;
	}

	public String subtitle() {
		return subtitle;
	}

	public static ControlPage fromKey(String key) {
		if (key == null) {
			return OVERVIEW;
		}
		String normalized = key.trim().toLowerCase(Locale.ROOT).replace('-', '_');
		for (ControlPage page : values()) {
			if (page.name().toLowerCase(Locale.ROOT).equals(normalized)) {
				return page;
			}
			 if (normalized.equals("actions")) {
				return QUICK_ACTIONS;
			}
			if (normalized.equals("xray")) {
				return PACK_XRAY;
			}
			if (normalized.equals("packxray")) {
				return PACK_XRAY;
			}
			if (normalized.equals("perf")) {
				return PERFORMANCE;
			}
		}
		return OVERVIEW;
	}
}
