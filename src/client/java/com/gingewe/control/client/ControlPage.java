package com.gingewe.control.client;

public enum ControlPage {
	MODULES("Modules", "Toggle modules and view details"),
	INSPECTOR("Inspector", "Inspect screens and keybinds"),
	QUICK_ACTIONS("Quick Actions", "Search actions, settings, mods"),
	SETTINGS("Settings", "Hotkeys and local configuration"),
	ABOUT("About", "Version and compatibility information");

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
}
