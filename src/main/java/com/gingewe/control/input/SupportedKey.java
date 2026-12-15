package com.gingewe.control.input;

/**
 * The two vanilla actions traced by the Input Scope prototype.
 * Key codes are standard GLFW key codes (same values Minecraft 1.21.11 uses for key.jump and key.inventory defaults).
 */
public enum SupportedKey {
	SPACE("Space", 32, "Jump"),
	E("E", 69, "Inventory");

	private final String label;
	private final int keyCode;
	private final String actionLabel;

	SupportedKey(String label, int keyCode, String actionLabel) {
		this.label = label;
		this.keyCode = keyCode;
		this.actionLabel = actionLabel;
	}

	public String label() {
		return label;
	}

	public int keyCode() {
		return keyCode;
	}

	public String actionLabel() {
		return actionLabel;
	}

	public static SupportedKey fromKeyCode(int keyCode) {
		for (SupportedKey key : values()) {
			if (key.keyCode == keyCode) {
				return key;
			}
		}
		return null;
	}
}
