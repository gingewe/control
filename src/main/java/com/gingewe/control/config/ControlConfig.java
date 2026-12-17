package com.gingewe.control.config;

import com.gingewe.control.theme.AccentPalette;

/**
 * Plain data model for the local Control configuration file (control.json).
 * Pure Java so it can be tested without Minecraft.
 */
public final class ControlConfig {
	public static final int CURRENT_VERSION = 2;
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
		} else if (configVersion < 2) {
			// Version 2 adds Sound Inspector enabled by default for existing configs.
			soundInspectorEnabled = true;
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
		return changed;
	}
}
