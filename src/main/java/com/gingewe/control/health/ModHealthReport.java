package com.gingewe.control.health;

import java.util.List;

/**
 * Result of a local, read-only mod folder metadata scan. The report contains
 * only folder-relative file names, mod ids/names/versions and structural
 * findings. It never contains absolute paths, player data or world data.
 */
public record ModHealthReport(String folderLabel, int jarsScanned, int modsFound, int errors, int warnings, int infos,
		List<ModHealthIssue> issues, List<String> notes, boolean truncated) {
	public ModHealthReport {
		folderLabel = folderLabel == null || folderLabel.isBlank() ? "mods" : folderLabel;
		issues = issues == null ? List.of() : List.copyOf(issues);
		notes = notes == null ? List.of() : List.copyOf(notes);
	}

	public boolean clean() {
		return errors == 0 && warnings == 0;
	}

	public String summary() {
		return jarsScanned + (jarsScanned == 1 ? " JAR" : " JARs") + ", "
				+ modsFound + (modsFound == 1 ? " mod" : " mods") + ", "
				+ errors + (errors == 1 ? " error" : " errors") + ", "
				+ warnings + (warnings == 1 ? " warning" : " warnings");
	}

	/** Sanitized plain-text report for the clipboard. No local paths or private data. */
	public String toText() {
		StringBuilder out = new StringBuilder();
		out.append("Control mod folder health report\n");
		out.append("Read-only metadata scan of the local mods folder. No mods were loaded, changed or downloaded.\n");
		out.append("Folder: ").append(folderLabel).append('\n');
		out.append("JARs scanned: ").append(jarsScanned).append('\n');
		out.append("Mods found: ").append(modsFound).append('\n');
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
		out.append("Checks: duplicate mod ids, missing required dependencies, declared breaks/conflicts, malformed metadata, ")
				.append("missing mixin or access-widener files, server-only mods and duplicate resource paths between mods. ")
				.append("Version ranges are not evaluated. This is a structural hint, not a crash diagnosis.\n");
		return out.toString();
	}
}
