package com.gingewe.control.navigation;

import java.util.List;
import java.util.Locale;

/**
 * Shared metadata for tools shown on the Tools page and stored in control.json.
 * Pure Java so config sanitization, UI and tests use one source of truth.
 */
public final class ToolCatalog {
	public record Tool(String id, String name, String shortName, String category, String description,
			String moduleId, boolean experimental) {
	}

	public static final List<Tool> TOOLS = List.of(
			new Tool("inspector", "Inspector", "Inspector", "Keybinds",
					"Inspect screens, keybind origins and conflicts, and rebind one key at a time.",
					"inspector", false),
			new Tool("quick_actions", "Quick Actions", "Actions", "Palette",
					"Search Control pages, vanilla settings, keybinds, installed mods and local actions.",
					"quick_actions", false),
			new Tool("pack_xray", "Pack X-Ray", "Pack X-Ray", "Resources",
					"Inspect winning resource-pack models and textures for the targeted block.",
					"pack_xray", false),
			new Tool("sound_inspector", "Sound Inspector", "Sound", "Audio",
					"Inspect sound events, files and pack layers, preview sounds and mix vanilla channels.",
					"sound_inspector", false),
			new Tool("input_scope", "Input Scope", "Input Scope", "Experimental",
					"Arm and trace Space, E, F or Q input routes for 5 seconds. Off by default.",
					"input_scope", true),
			new Tool("modules", "Modules", "Modules", "Manage",
					"Enable, disable and configure Control modules, including Input Scope and Performance Lab.",
					null, false));

	private static final List<String> IDS = TOOLS.stream().map(Tool::id).toList();

	private ToolCatalog() {
	}

	public static List<String> ids() {
		return IDS;
	}

	public static Tool byId(String id) {
		if (id == null) {
			return null;
		}
		String normalized = id.trim().toLowerCase(Locale.ROOT);
		for (Tool tool : TOOLS) {
			if (tool.id().equals(normalized)) {
				return tool;
			}
		}
		return null;
	}

	public static boolean isKnown(String id) {
		return byId(id) != null;
	}
}
