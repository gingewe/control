package com.gingewe.control.inspector;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

public final class KeybindInspector {
	private KeybindInspector() {
	}

	public static List<KeybindConflict> findOverlaps(List<KeybindEntry> entries) {
		Map<String, List<KeybindEntry>> groups = new LinkedHashMap<>();
		for (KeybindEntry entry : entries) {
			if (entry.unbound() || entry.contextOnly()) {
				continue;
			}
			groups.computeIfAbsent(entry.boundKeyName(), key -> new ArrayList<>()).add(entry);
		}
		List<KeybindConflict> conflicts = new ArrayList<>();
		for (Map.Entry<String, List<KeybindEntry>> group : groups.entrySet()) {
			if (group.getValue().size() > 1) {
				String display = group.getValue().get(0).boundKeyDisplay();
				conflicts.add(new KeybindConflict(group.getKey(), display, List.copyOf(group.getValue())));
			}
		}
		return conflicts;
	}

	public static Set<String> conflictingKeyNames(List<KeybindConflict> conflicts) {
		Set<String> names = new HashSet<>();
		for (KeybindConflict conflict : conflicts) {
			names.add(conflict.boundKeyName());
		}
		return names;
	}

	public static List<KeybindEntry> filter(List<KeybindEntry> entries, String query) {
		if (query == null || query.isBlank()) {
			return List.copyOf(entries);
		}
		String needle = query.trim().toLowerCase(Locale.ROOT);
		List<KeybindEntry> result = new ArrayList<>();
		for (KeybindEntry entry : entries) {
			if (contains(entry.name(), needle)
					|| contains(entry.category(), needle)
					|| contains(entry.boundKeyDisplay(), needle)
					|| contains(entry.boundKeyName(), needle)) {
				result.add(entry);
			}
		}
		return result;
	}

	private static boolean contains(String value, String needle) {
		return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
	}
}
