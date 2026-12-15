package com.gingewe.control.config;

import java.util.regex.Pattern;

/**
 * Validates key names stored in the Control config.
 * Names follow Minecraft's InputConstants format, e.g. "key.keyboard.o" or "key.mouse.left".
 */
public final class KeyNames {
	private static final Pattern VALID = Pattern.compile("^key\\.(keyboard\\.[a-z0-9._]+|mouse\\.[a-z0-9._]+|scancode\\.[0-9]+)$");

	private KeyNames() {
	}

	public static boolean isValid(String name) {
		return name != null && VALID.matcher(name).matches() && !"key.keyboard.unknown".equals(name);
	}

	public static String sanitize(String name, String fallback) {
		return isValid(name) ? name : fallback;
	}
}
