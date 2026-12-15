package com.gingewe.control.input;

/**
 * Stages that are directly observed from Minecraft code or Fabric events.
 * No stage is ever added without a matching observation.
 */
public enum InputStage {
	KEYBOARD_HANDLER("Minecraft keyboard handler"),
	GAMEPLAY_KEYMAP("Gameplay key mapping"),
	SCREEN_INPUT("Screen input handler"),
	JUMP_INPUT("Jump binding input observed"),
	INVENTORY_OPENED("Inventory screen opened"),
	GAMEPLAY_ACTION("Action result (not instrumented)");

	private final String title;

	InputStage(String title) {
		this.title = title;
	}

	public String title() {
		return title;
	}
}
