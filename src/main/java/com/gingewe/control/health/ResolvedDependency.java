package com.gingewe.control.health;

/**
 * One dependency declaration from Fabric Loader's resolved mod metadata.
 * {@code kind} preserves the difference between hard breaks and soft conflicts.
 * {@code matches} is the result of Fabric Loader's version predicate against
 * the installed target version; it is only meaningful when {@code targetPresent}
 * is true.
 */
public record ResolvedDependency(Kind kind, String modId, boolean targetPresent, String targetVersion, boolean matches) {
	public enum Kind {
		DEPENDS, BREAKS, CONFLICTS
	}

	public ResolvedDependency {
		kind = kind == null ? Kind.DEPENDS : kind;
		modId = clean(modId, 96);
		targetVersion = clean(targetVersion, 48);
		matches = targetPresent && matches;
	}

	private static String clean(String value, int max) {
		if (value == null) {
			return "";
		}
		String cleaned = value.replaceAll("[\\p{Cntrl}]", " ").trim();
		return cleaned.length() > max ? cleaned.substring(0, max) : cleaned;
	}
}
