package com.gingewe.control.client;

import java.util.Locale;

public enum ControlPage {
	OVERVIEW("Overview", "Modules, keybinds and status"),
	TOOLS("Tools", "Utilities and shortcuts"),
	MODULES("Modules", "Enable and configure modules"),
	INSPECTOR("Inspector", "Keybinds, conflicts and routes"),
	QUICK_ACTIONS("Quick Actions", "Search actions and settings"),
	PACK_XRAY("Pack X-Ray", "Targeted block resources"),
	SOUND("Sound", "Events, packs and mixer"),
	PERFORMANCE("Performance Lab", "Frame, tick and memory stats"),
	RECEIPT("Diagnostics", "Change Receipt and Mod Health"),
	SETTINGS("Settings", "Hotkeys, accent and config"),
	ABOUT("About", "Version, renderer and components");

	private static final ControlPage[] PRIMARY_PAGES = {OVERVIEW, TOOLS, RECEIPT, PERFORMANCE, SETTINGS, ABOUT};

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

	/** Minimal primary sidebar order. Tool pages stay reachable from Tools and deep links. */
	public static ControlPage[] primaryPages() {
		return PRIMARY_PAGES.clone();
	}

	public boolean isToolPage() {
		return this == MODULES || this == INSPECTOR || this == QUICK_ACTIONS || this == PACK_XRAY || this == SOUND;
	}

	public static ControlPage fromKey(String key) {
		if (key == null) {
			return OVERVIEW;
		}
		String normalized = key.trim().toLowerCase(Locale.ROOT).replace('-', '_');
		if (normalized.equals("home")) {
			return OVERVIEW;
		}
		if (normalized.equals("actions")) {
			return QUICK_ACTIONS;
		}
		if (normalized.equals("xray") || normalized.equals("packxray")) {
			return PACK_XRAY;
		}
		if (normalized.equals("perf") || normalized.equals("performance_lab")) {
			return PERFORMANCE;
		}
		if (normalized.equals("sounds") || normalized.equals("mixer") || normalized.equals("sound_inspector")) {
			return SOUND;
		}
		if (normalized.equals("diagnostics") || normalized.equals("health") || normalized.equals("mod_health")
				|| normalized.equals("modhealth") || normalized.equals("change_receipt")) {
			return RECEIPT;
		}
		for (ControlPage page : values()) {
			if (page.name().toLowerCase(Locale.ROOT).equals(normalized)) {
				return page;
			}
		}
		return OVERVIEW;
	}
}
