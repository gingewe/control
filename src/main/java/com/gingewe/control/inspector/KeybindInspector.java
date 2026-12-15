package com.gingewe.control.inspector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class KeybindInspector {
	public record KeySuggestion(String keyName, String display) {
	}

	private record Candidate(String keyName, String display) {
	}

	private static final List<Candidate> SUGGESTION_POOL = List.of(
			new Candidate("key.keyboard.f10", "F10"),
			new Candidate("key.keyboard.f9", "F9"),
			new Candidate("key.keyboard.f8", "F8"),
			new Candidate("key.keyboard.f7", "F7"),
			new Candidate("key.keyboard.f6", "F6"),
			new Candidate("key.keyboard.f5", "F5"),
			new Candidate("key.keyboard.f4", "F4"),
			new Candidate("key.keyboard.f12", "F12"),
			new Candidate("key.keyboard.f11", "F11"),
			new Candidate("key.keyboard.p", "P"),
			new Candidate("key.keyboard.j", "J"),
			new Candidate("key.keyboard.u", "U"),
			new Candidate("key.keyboard.v", "V"),
			new Candidate("key.keyboard.b", "B"),
			new Candidate("key.keyboard.n", "N"),
			new Candidate("key.keyboard.m", "M"));

	private KeybindInspector() {
	}

	/**
	 * Classifies every shared key:
	 * - context-separated when all entries are vanilla debug/spectator bindings,
	 * - potential when a shared group mixes a context-only binding with other bindings,
	 * - confirmed for all other active overlaps.
	 */
	public static ConflictReport analyze(List<KeybindEntry> entries) {
		if (entries == null || entries.isEmpty()) {
			return ConflictReport.empty();
		}
		Map<String, List<KeybindEntry>> groups = new LinkedHashMap<>();
		for (KeybindEntry entry : entries) {
			if (entry == null || entry.unbound()) {
				continue;
			}
			groups.computeIfAbsent(entry.boundKeyName(), key -> new ArrayList<>()).add(entry);
		}
		List<KeybindConflict> confirmed = new ArrayList<>();
		List<KeybindConflict> potential = new ArrayList<>();
		List<KeybindConflict> contextSeparated = new ArrayList<>();
		for (Map.Entry<String, List<KeybindEntry>> group : groups.entrySet()) {
			if (group.getValue().size() <= 1) {
				continue;
			}
			List<KeybindEntry> grouped = group.getValue();
			String display = grouped.get(0).boundKeyDisplay();
			boolean allContext = true;
			boolean anyContext = false;
			for (KeybindEntry entry : grouped) {
				if (entry.contextOnly()) {
					anyContext = true;
				} else {
					allContext = false;
				}
			}
			if (allContext) {
				contextSeparated.add(new KeybindConflict(group.getKey(), display, List.copyOf(grouped), ConflictKind.CONTEXT_SEPARATED));
			} else if (anyContext) {
				potential.add(new KeybindConflict(group.getKey(), display, List.copyOf(grouped), ConflictKind.POTENTIAL));
			} else {
				confirmed.add(new KeybindConflict(group.getKey(), display, List.copyOf(grouped), ConflictKind.CONFIRMED));
			}
		}
		return new ConflictReport(confirmed, potential, contextSeparated);
	}

	/** Keeps the original contract: only confirmed gameplay overlaps, never context-only bindings. */
	public static List<KeybindConflict> findOverlaps(List<KeybindEntry> entries) {
		return analyze(entries).confirmed();
	}

	public static Set<String> conflictingKeyNames(List<KeybindConflict> conflicts) {
		Set<String> names = new HashSet<>();
		if (conflicts == null) {
			return names;
		}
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
					|| contains(entry.boundKeyName(), needle)
					|| contains(entry.originOrUnknown(), needle)) {
				result.add(entry);
			}
		}
		return result;
	}

	/**
	 * Suggests candidate keys that are not used by any other binding. It never changes bindings.
	 * If target is null, any bound key in the list is excluded.
	 */
	public static List<KeySuggestion> suggestKeys(List<KeybindEntry> entries, KeybindEntry target, int limit) {
		if (limit <= 0) {
			return List.of();
		}
		Set<String> used = new HashSet<>();
		if (entries != null) {
			for (KeybindEntry entry : entries) {
				if (entry == null || entry.unbound()) {
					continue;
				}
				if (target != null && sameBinding(entry, target)) {
					continue;
				}
				used.add(entry.boundKeyName());
			}
		}
		if (target != null && !target.unbound()) {
			used.add(target.boundKeyName());
		}
		List<KeySuggestion> result = new ArrayList<>();
		for (Candidate candidate : SUGGESTION_POOL) {
			if (result.size() >= limit) {
				break;
			}
			if (!used.contains(candidate.keyName())) {
				result.add(new KeySuggestion(candidate.keyName(), candidate.display()));
			}
		}
		return List.copyOf(result);
	}

	private static boolean sameBinding(KeybindEntry left, KeybindEntry right) {
		if (left == right) {
			return true;
		}
		if (!left.translationKey().isEmpty() && !right.translationKey().isEmpty()) {
			return left.translationKey().equals(right.translationKey());
		}
		return left.categoryId().equals(right.categoryId()) && left.name().equals(right.name());
	}

	private static boolean contains(String value, String needle) {
		return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
	}
}
