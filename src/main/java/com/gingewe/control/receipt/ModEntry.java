package com.gingewe.control.receipt;

/** Sanitized mod identity stored in a local baseline. */
public record ModEntry(String id, String name, String version) {
	public ModEntry {
		id = clean(id, 96);
		name = clean(name, 96);
		version = clean(version, 64);
	}

	private static String clean(String value, int max) {
		if (value == null) {
			return "";
		}
		String cleaned = value.replaceAll("[\\p{Cntrl}]", " ").trim();
		return cleaned.length() > max ? cleaned.substring(0, max) : cleaned;
	}
}
