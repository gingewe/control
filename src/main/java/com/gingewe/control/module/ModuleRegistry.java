package com.gingewe.control.module;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ModuleRegistry {
	private final Map<String, ControlModule> modules = new LinkedHashMap<>();

	public void register(ControlModule module) {
		if (modules.putIfAbsent(module.id(), module) != null) {
			throw new IllegalArgumentException("Duplicate module id: " + module.id());
		}
	}

	public List<ControlModule> modules() {
		return List.copyOf(modules.values());
	}

	public int size() {
		return modules.size();
	}

	public ControlModule find(String id) {
		return modules.get(id);
	}

	public List<ControlModule> filter(String query) {
		if (query == null || query.isBlank()) {
			return modules();
		}
		String needle = query.trim().toLowerCase(Locale.ROOT);
		List<ControlModule> result = new ArrayList<>();
		for (ControlModule module : modules.values()) {
			if (module.name().toLowerCase(Locale.ROOT).contains(needle)
					|| module.description().toLowerCase(Locale.ROOT).contains(needle)
					|| module.id().toLowerCase(Locale.ROOT).contains(needle)) {
				result.add(module);
			}
		}
		return result;
	}
}
