package com.gingewe.control.navigation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
	private static final Map<String, ControlPage> KEYS;

	static {
		Map<String, ControlPage> keys = new LinkedHashMap<>();
		for (ControlPage page : values()) {
			keys.put(page.name().toLowerCase(Locale.ROOT), page);
		}
		keys.put("home", OVERVIEW);
		keys.put("actions", QUICK_ACTIONS);
		keys.put("xray", PACK_XRAY);
		keys.put("packxray", PACK_XRAY);
		keys.put("perf", PERFORMANCE);
		keys.put("performance_lab", PERFORMANCE);
		keys.put("sounds", SOUND);
		keys.put("mixer", SOUND);
		keys.put("sound_inspector", SOUND);
		keys.put("diagnostics", RECEIPT);
		keys.put("health", RECEIPT);
		keys.put("mod_health", RECEIPT);
		keys.put("modhealth", RECEIPT);
		keys.put("change_receipt", RECEIPT);
		KEYS = Collections.unmodifiableMap(keys);
	}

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

	/** All keys accepted by {@link #fromKey(String)}, in stable command-registration order. */
	public static List<String> commandKeys() {
		return List.copyOf(KEYS.keySet());
	}

	public static ControlPage fromKey(String key) {
		if (key == null) {
			return OVERVIEW;
		}
		String normalized = key.trim().toLowerCase(Locale.ROOT).replace('-', '_');
		return KEYS.getOrDefault(normalized, OVERVIEW);
	}
}
