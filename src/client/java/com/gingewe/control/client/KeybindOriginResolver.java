package com.gingewe.control.client;

import com.gingewe.control.inspector.KeybindOriginRules;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.KeyMapping;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Resolves a keybind's originating mod from reliable metadata only.
 * Metadata, labels and the sorted mod-id list are cached until resource reload.
 */
public final class KeybindOriginResolver {
	private record Cache(Map<String, String> labels, List<String> sortedIds) {
	}

	private static Cache cache;

	private KeybindOriginResolver() {
	}

	public static String resolve(KeyMapping mapping) {
		if (mapping == null) {
			return "Unknown";
		}
		return resolve(mapping.getName(), mapping.getCategory().id().getNamespace());
	}

	public static String resolve(String translationKey, String categoryNamespace) {
		Cache current = cache();
		return KeybindOriginRules.resolve(current.labels(), current.sortedIds(), translationKey, categoryNamespace);
	}

	private static Cache cache() {
		if (cache != null) {
			return cache;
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
		Map<String, String> labels = Map.copyOf(built);
		cache = new Cache(labels, KeybindOriginRules.sortedIds(labels));
		return cache;
	}

	public static void clearCache() {
		cache = null;
	}
}
