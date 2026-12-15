package com.gingewe.control.client;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.KeyMapping;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Resolves a keybind's originating mod from reliable metadata only:
 * a "key.&lt;modid&gt;." translation-key prefix for a loaded mod, or a loaded
 * mod's category namespace. Unmatched custom categories are labeled Unknown.
 */
public final class KeybindOriginResolver {
	private static Map<String, String> labels;

	private KeybindOriginResolver() {
	}

	public static String resolve(KeyMapping mapping) {
		if (mapping == null) {
			return "Unknown";
		}
		String translationKey = mapping.getName();
		String categoryNamespace = mapping.getCategory().id().getNamespace();
		return resolve(translationKey, categoryNamespace);
	}

	public static String resolve(String translationKey, String categoryNamespace) {
		Map<String, String> modLabels = labels();
		if (translationKey != null && !translationKey.isEmpty()) {
			List<String> ids = new ArrayList<>(modLabels.keySet());
			ids.sort(Comparator.comparingInt(String::length).reversed());
			for (String id : ids) {
				if (translationKey.equals("key." + id) || translationKey.startsWith("key." + id + ".")) {
					return modLabels.get(id);
				}
			}
		}
		if (categoryNamespace != null && !categoryNamespace.isEmpty()) {
			if (!"minecraft".equals(categoryNamespace)) {
				String categoryLabel = modLabels.get(categoryNamespace);
				if (categoryLabel != null) {
					return categoryLabel;
				}
			} else {
				// Vanilla categories with a vanilla-style key name. Mod keys in vanilla
				// categories still match their own "key.<modid>." prefix above.
				return "Minecraft";
			}
		}
		return "Unknown";
	}

	private static Map<String, String> labels() {
		if (labels != null) {
			return labels;
		}
		Map<String, String> built = new HashMap<>();
		try {
			for (ModContainer container : FabricLoader.getInstance().getAllMods()) {
				String id = container.getMetadata().getId();
				if ("minecraft".equals(id) || "java".equals(id) || "fabricloader".equals(id)) {
					continue;
				}
				String name = container.getMetadata().getName();
				String version = container.getMetadata().getVersion().getFriendlyString();
				built.put(id, name + " (" + id + " " + version + ")");
			}
		} catch (RuntimeException ignored) {
			// Leave partial metadata; unresolved entries show Unknown.
		}
		labels = built;
		return labels;
	}

	public static void clearCache() {
		labels = null;
	}
}
