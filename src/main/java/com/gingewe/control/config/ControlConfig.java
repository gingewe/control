package com.gingewe.control.config;

import com.gingewe.control.theme.AccentPalette;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Plain data model for the local Control configuration file (control.json).
 * Pure Java so it can be tested without Minecraft.
 */
public final class ControlConfig {
	public static final int CURRENT_VERSION = 3;
	/** Tool ids that can be favorited or pinned as optional sidebar shortcuts. */
	public static final List<String> KNOWN_TOOLS = List.of("inspector", "quick_actions", "pack_xray", "sound_inspector",
			"input_scope", "modules");
	public static final int MAX_FAVORITE_TOOLS = 8;
	public static final int MAX_SIDEBAR_SHORTCUTS = 4;
	/** F10 is the candidate default; existing configs keep their saved binding. */
	public static final String DEFAULT_CONTROL_HOTKEY = "key.keyboard.f10";
	public static final String DEFAULT_INPUT_SCOPE_HOTKEY = "key.keyboard.i";

	public int configVersion = CURRENT_VERSION;
	public String controlHotkey = DEFAULT_CONTROL_HOTKEY;
	public String inputScopeHotkey = DEFAULT_INPUT_SCOPE_HOTKEY;
	/** Input Scope is experimental: tracing is off by default. */
	public boolean inputScopeEnabled = false;
	public boolean inspectorEnabled = true;
	public boolean quickActionsEnabled = true;
	public boolean packXrayEnabled = true;
	/** Performance Lab is opt-in: sampling stays off until enabled. */
	public boolean performanceLabEnabled = false;
	public boolean changeReceiptEnabled = true;
	public boolean soundInspectorEnabled = true;
	public String accentColor = AccentPalette.DEFAULT_KEY;
	public boolean reducedMotion = false;
	/** Tool ids marked with a star on the Tools page. */
	public List<String> favoriteTools = new ArrayList<>();
	/** Tool ids pinned as optional sidebar shortcuts. */
	public List<String> sidebarShortcuts = new ArrayList<>();

	/**
	 * Replaces missing or invalid values with safe defaults.
	 *
	 * @return true if any value had to be repaired
	 */
	public boolean sanitize() {
		boolean changed = false;
		if (configVersion <= 0) {
			configVersion = CURRENT_VERSION;
			changed = true;
		} else if (configVersion < CURRENT_VERSION) {
			if (configVersion < 2) {
				// Version 2 adds Sound Inspector enabled by default for existing configs.
				soundInspectorEnabled = true;
			}
			// Version 3 adds favorite tools and optional sidebar shortcuts (empty by default).
			configVersion = CURRENT_VERSION;
		}
		String control = KeyNames.sanitize(controlHotkey, DEFAULT_CONTROL_HOTKEY);
		if (!control.equals(controlHotkey)) {
			controlHotkey = control;
			changed = true;
		}
		String scope = KeyNames.sanitize(inputScopeHotkey, DEFAULT_INPUT_SCOPE_HOTKEY);
		if (!scope.equals(inputScopeHotkey)) {
			inputScopeHotkey = scope;
			changed = true;
		}
		String accent = AccentPalette.sanitize(accentColor);
		if (!accent.equals(accentColor)) {
			accentColor = accent;
			changed = true;
		}
		List<String> favorites = sanitizeTools(favoriteTools, MAX_FAVORITE_TOOLS);
		if (!favorites.equals(favoriteTools)) {
			favoriteTools = favorites;
			changed = true;
		}
		List<String> shortcuts = sanitizeTools(sidebarShortcuts, MAX_SIDEBAR_SHORTCUTS);
		if (!shortcuts.equals(sidebarShortcuts)) {
			sidebarShortcuts = shortcuts;
			changed = true;
		}
		return changed;
	}

	private static List<String> sanitizeTools(List<String> input, int max) {
		List<String> result = new ArrayList<>();
		if (input == null) {
			return result;
		}
		for (String raw : input) {
			if (raw == null) {
				continue;
			}
			String id = raw.trim().toLowerCase(Locale.ROOT);
			if (KNOWN_TOOLS.contains(id) && !result.contains(id)) {
				result.add(id);
				if (result.size() >= max) {
					break;
				}
			}
		}
		return result;
	}
}
