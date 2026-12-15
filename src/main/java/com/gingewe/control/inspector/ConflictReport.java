package com.gingewe.control.inspector;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * All key groups that share a key, split by confidence. Groups without an overlap are omitted.
 */
public record ConflictReport(List<KeybindConflict> confirmed, List<KeybindConflict> potential,
		List<KeybindConflict> contextSeparated) {
	public ConflictReport {
		confirmed = List.copyOf(confirmed);
		potential = List.copyOf(potential);
		contextSeparated = List.copyOf(contextSeparated);
	}

	public static ConflictReport empty() {
		return new ConflictReport(List.of(), List.of(), List.of());
	}

	public boolean isEmpty() {
		return confirmed.isEmpty() && potential.isEmpty() && contextSeparated.isEmpty();
	}

	public int activeCount() {
		return confirmed.size() + potential.size();
	}

	public Map<String, ConflictKind> kindByKey() {
		java.util.LinkedHashMap<String, ConflictKind> map = new java.util.LinkedHashMap<>();
		for (KeybindConflict conflict : contextSeparated) {
			map.put(conflict.boundKeyName(), ConflictKind.CONTEXT_SEPARATED);
		}
		for (KeybindConflict conflict : potential) {
			map.put(conflict.boundKeyName(), ConflictKind.POTENTIAL);
		}
		for (KeybindConflict conflict : confirmed) {
			map.put(conflict.boundKeyName(), ConflictKind.CONFIRMED);
		}
		return map;
	}

	public Set<String> activeKeyNames() {
		java.util.LinkedHashSet<String> names = new java.util.LinkedHashSet<>();
		for (KeybindConflict conflict : confirmed) {
			names.add(conflict.boundKeyName());
		}
		for (KeybindConflict conflict : potential) {
			names.add(conflict.boundKeyName());
		}
		return names;
	}
}
