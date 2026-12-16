package com.gingewe.control.health;

/** One structural finding from the local read-only mod folder scan. */
public record ModHealthIssue(Severity severity, String modId, String modName, String message) {
	public enum Severity {
		ERROR, WARNING, INFO
	}

	public ModHealthIssue {
		severity = severity == null ? Severity.INFO : severity;
		modId = clean(modId, 96);
		modName = clean(modName, 96);
		message = clean(message, 240);
	}

	/** Single sanitized line for reports and the UI. Contains no filesystem paths. */
	public String line() {
		String label;
		if (!modName.isEmpty() && !modName.equals(modId)) {
			label = modId.isEmpty() ? modName : modName + " [" + modId + "]";
		} else {
			label = modId.isEmpty() ? modName : modId;
		}
		return "[" + severity.name() + "] " + (label.isEmpty() ? "" : label + ": ") + message;
	}

	private static String clean(String value, int max) {
		if (value == null) {
			return "";
		}
		String cleaned = value.replaceAll("[\\p{Cntrl}]", " ").trim();
		return cleaned.length() > max ? cleaned.substring(0, max) : cleaned;
	}
}
