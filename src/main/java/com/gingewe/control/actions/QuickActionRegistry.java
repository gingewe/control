package com.gingewe.control.actions;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Registry for explicitly registered local actions shown in the Quick Actions palette.
 * No shell commands or server commands can be registered here.
 */
public final class QuickActionRegistry {
	public record Entry(ActionSpec spec, Runnable handler) {
	}

	private final Map<String, Entry> entries = new LinkedHashMap<>();

	public void register(ActionSpec spec, Runnable handler) {
		if (spec == null || handler == null) {
			throw new IllegalArgumentException("Action spec and handler are required");
		}
		if (entries.putIfAbsent(spec.id(), new Entry(spec, handler)) != null) {
			throw new IllegalArgumentException("Duplicate action id: " + spec.id());
		}
	}

	public List<Entry> entries() {
		return List.copyOf(entries.values());
	}

	public List<Entry> filter(String query) {
		return filter(entries.values(), query);
	}

	public static List<Entry> filter(Collection<Entry> entries, String query) {
		if (query == null || query.isBlank()) {
			return List.copyOf(entries);
		}
		String needle = query.trim().toLowerCase(Locale.ROOT);
		List<Entry> result = new ArrayList<>();
		for (Entry entry : entries) {
			ActionSpec spec = entry.spec();
			if (contains(spec.title(), needle)
					|| contains(spec.category(), needle)
					|| contains(spec.description(), needle)) {
				result.add(entry);
			}
		}
		return result;
	}

	/** Runs a registered action by id. Returns false if no such action exists. */
	public boolean run(String id) {
		Entry entry = entries.get(id);
		if (entry == null) {
			return false;
		}
		entry.handler().run();
		return true;
	}

	private static boolean contains(String value, String needle) {
		return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
	}
}
