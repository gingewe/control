package com.gingewe.control.config;

/**
 * Plain data model for the local Control configuration file (control.json).
 * Pure Java so it can be tested without Minecraft.
 */
public final class ControlConfig {
	public static final int CURRENT_VERSION = 1;
	public static final String DEFAULT_CONTROL_HOTKEY = "key.keyboard.o";
	public static final String DEFAULT_INPUT_SCOPE_HOTKEY = "key.keyboard.i";

	public int configVersion = CURRENT_VERSION;
	public String controlHotkey = DEFAULT_CONTROL_HOTKEY;
	public String inputScopeHotkey = DEFAULT_INPUT_SCOPE_HOTKEY;
	/** Input Scope is experimental: tracing is off by default. */
	public boolean inputScopeEnabled = false;
	public boolean inspectorEnabled = true;
	public boolean quickActionsEnabled = true;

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
		return changed;
	}
}
