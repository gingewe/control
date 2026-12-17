package com.gingewe.control.health;

import java.util.List;

/**
 * One mod from Fabric Loader's resolved mod list. This is a sanitized, plain
 * data snapshot: it contains no filesystem paths and does not load or execute
 * mod code.
 */
public record ResolvedMod(String id, String name, String version, String installedFile, List<String> provides,
		boolean builtin, boolean nested, boolean serverOnly, List<ResolvedDependency> dependencies) {
	public ResolvedMod {
		id = clean(id, 96);
		name = clean(name, 96);
		version = clean(version, 48);
		installedFile = cleanFileName(installedFile);
		provides = provides == null ? List.of() : List.copyOf(provides);
		dependencies = dependencies == null ? List.of() : List.copyOf(dependencies);
	}

	private static String clean(String value, int max) {
		if (value == null) {
			return "";
		}
		String cleaned = value.replaceAll("[\\p{Cntrl}]", " ").trim();
		return cleaned.length() > max ? cleaned.substring(0, max) : cleaned;
	}

	private static String cleanFileName(String value) {
		String cleaned = clean(value, 160);
		int slash = Math.max(cleaned.lastIndexOf('/'), cleaned.lastIndexOf('\\'));
		return slash >= 0 ? cleaned.substring(slash + 1) : cleaned;
	}
}
