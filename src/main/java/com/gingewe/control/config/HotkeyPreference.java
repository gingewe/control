package com.gingewe.control.config;

/**
 * Chooses the startup Control hotkey between the key mapping loaded from
 * options.txt and the key saved in control.json.
 *
 * A non-default valid mapping from options.txt wins, so a binding changed in
 * vanilla Key Binds is not overwritten by a stale Control config. Otherwise the
 * saved Control binding is preserved, which keeps legacy saved bindings and
 * bindings set through Control Settings.
 */
public final class HotkeyPreference {
	private HotkeyPreference() {
	}

	public static String choose(String optionsKey, String configKey, String fallbackKey) {
		String fallback = KeyNames.isValid(fallbackKey) ? fallbackKey : ControlConfig.DEFAULT_CONTROL_HOTKEY;
		String saved = KeyNames.sanitize(configKey, fallback);
		if (KeyNames.isValid(optionsKey) && !optionsKey.equals(fallback)) {
			return optionsKey;
		}
		return saved;
	}
}
