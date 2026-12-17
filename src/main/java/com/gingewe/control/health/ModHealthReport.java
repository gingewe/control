package com.gingewe.control.health;

import java.util.List;

/**
 * Result of a local, read-only mod folder metadata scan. The report contains
 * only folder-relative file names, mod ids/names/versions and structural
 * findings. It never contains absolute paths, player data or world data.
 *
 * Installed files ({@code jarsScanned}) and actively loaded Fabric mods
 * ({@code activeMods}, excluding built-in modules) are reported separately.
 */
public record ModHealthReport(String folderLabel, int jarsScanned, int activeMods, int nestedMods, int builtinMods,
		int errors, int warnings, int infos, List<ModHealthIssue> issues, List<String> notes, boolean truncated) {
	public ModHealthReport {
		folderLabel = folderLabel == null || folderLabel.isBlank() ? "mods" : folderLabel;
		issues = issues == null ? List.of() : List.copyOf(issues);
		notes = notes == null ? List.of() : List.copyOf(notes);
	}

	public boolean clean() {
		return errors == 0 && warnings == 0;
	}

	public String summary() {
		return jarsScanned + (jarsScanned == 1 ? " JAR installed" : " JARs installed") + ", "
				+ activeMods + (activeMods == 1 ? " mod loaded" : " mods loaded") + ", "
				+ errors + (errors == 1 ? " error" : " errors") + ", "
				+ warnings + (warnings == 1 ? " warning" : " warnings");
	}

	/** Sanitized plain-text report for the clipboard. No local paths or private data. */
	public String toText() {
		StringBuilder out = new StringBuilder();
		out.append("Control mod folder health report\n");
		out.append("Read-only metadata scan of the local mods folder using Fabric Loader's resolved mod list. ")
				.append("The scan does not load, change or download mods.\n");
		out.append("Folder: ").append(folderLabel).append('\n');
		out.append("Installed JARs scanned: ").append(jarsScanned).append('\n');
		out.append("Active loaded mods: ").append(activeMods).append(" (+ ").append(builtinMods)
				.append(" built-in)\n");
		out.append("Nested active mods: ").append(nestedMods).append('\n');
		out.append("Errors: ").append(errors).append(", warnings: ").append(warnings)
				.append(", info: ").append(infos).append('\n');
		if (truncated) {
			out.append("Note: results were truncated by the scan limits.\n");
		}
		for (String note : notes) {
			out.append("Note: ").append(note).append('\n');
		}
		out.append('\n');
		if (issues.isEmpty()) {
			out.append("No structural issues found.\n");
		} else {
			for (ModHealthIssue issue : issues) {
				out.append(issue.line()).append('\n');
			}
		}
		out.append('\n');
		out.append("Checks: Fabric Loader resolved dependencies and version ranges (built-in modules, provided aliases ")
				.append("and nested mods included); hard breaks versus soft conflicts; duplicate mod ids; malformed ")
				.append("metadata; missing mixin or access-widener files; server-only mods in the client folder; ")
				.append("resource-file overlaps (informational). Installed JARs that are not loaded in this session ")
				.append("are not dependency-verified. Findings are structural hints, not a crash diagnosis.\n");
		return out.toString();
	}
}
