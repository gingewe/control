package com.gingewe.control.inspector;

public record KeybindEntry(String name, String category, String boundKeyName, String boundKeyDisplay) {
	public boolean unbound() {
		return boundKeyName == null || boundKeyName.isEmpty() || "key.keyboard.unknown".equals(boundKeyName);
	}
}
