package com.gingewe.control.inspector;

public record KeybindEntry(String name, String category, String categoryId, String boundKeyName,
		String boundKeyDisplay, String translationKey, String origin) {
	/** Vanilla debug keybinds need the F3 modifier; spectator keybinds only apply in spectator mode. */
	public static final java.util.Set<String> CONTEXT_ONLY_CATEGORY_IDS = java.util.Set.of("minecraft:debug", "minecraft:spectator");

	public KeybindEntry(String name, String category, String categoryId, String boundKeyName, String boundKeyDisplay) {
		this(name, category, categoryId, boundKeyName, boundKeyDisplay, "", "Unknown");
	}

	public KeybindEntry(String name, String category, String boundKeyName, String boundKeyDisplay) {
		this(name, category, "", boundKeyName, boundKeyDisplay, "", "Unknown");
	}

	public boolean unbound() {
		return boundKeyName == null || boundKeyName.isEmpty() || "key.keyboard.unknown".equals(boundKeyName);
	}

	public boolean contextOnly() {
		return CONTEXT_ONLY_CATEGORY_IDS.contains(categoryId);
	}

	public String originOrUnknown() {
		return origin == null || origin.isBlank() ? "Unknown" : origin;
	}
}
