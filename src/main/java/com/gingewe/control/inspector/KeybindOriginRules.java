package com.gingewe.control.inspector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Pure origin-matching rules. Only reliable metadata is used: a "key.&lt;modid&gt;."
 * prefix for a loaded mod, a loaded mod's category namespace, or a genuine
 * vanilla key name in a Minecraft category. Everything else stays Unknown.
 */
public final class KeybindOriginRules {
	private KeybindOriginRules() {
	}

	public static List<String> sortedIds(Map<String, String> modLabels) {
		if (modLabels == null || modLabels.isEmpty()) {
			return List.of();
		}
		List<String> ids = new ArrayList<>(modLabels.keySet());
		ids.sort(Comparator.comparingInt(String::length).reversed().thenComparing(Comparator.naturalOrder()));
		return List.copyOf(ids);
	}

	public static String resolve(Map<String, String> modLabels, List<String> sortedIds,
			String translationKey, String categoryNamespace) {
		if (modLabels != null && translationKey != null && !translationKey.isEmpty() && sortedIds != null) {
			for (String id : sortedIds) {
				if (id == null || id.isEmpty()) {
					continue;
				}
				if (translationKey.equals("key." + id) || translationKey.startsWith("key." + id + ".")) {
					String label = modLabels.get(id);
					if (label != null && !label.isBlank()) {
						return label;
					}
				}
			}
		}
		if (categoryNamespace != null && !categoryNamespace.isEmpty()) {
			if (!"minecraft".equals(categoryNamespace)) {
				String label = modLabels == null ? null : modLabels.get(categoryNamespace);
				if (label != null && !label.isBlank()) {
					return label;
				}
			} else if (isVanillaKeyName(translationKey)) {
				return "Minecraft";
			}
		}
		return "Unknown";
	}

	/**
	 * Vanilla mapping names are "key.&lt;name&gt;" (no second dot) plus key.debug.* and
	 * key.spectator.*. Mod keys that happen to use the vanilla misc category stay Unknown
	 * unless their own mod id prefix or category namespace resolves them.
	 */
	static boolean isVanillaKeyName(String translationKey) {
		if (translationKey == null || !translationKey.startsWith("key.")) {
			return false;
		}
		if (translationKey.startsWith("key.debug.") || translationKey.startsWith("key.spectator.")) {
			return true;
		}
		return translationKey.indexOf('.', 4) < 0;
	}
}
