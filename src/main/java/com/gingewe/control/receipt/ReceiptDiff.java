package com.gingewe.control.receipt;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

/** Compares two local snapshots and builds a sanitized support report. No causal claims are made. */
public final class ReceiptDiff {
	public record ModChange(String id, String name, String beforeVersion, String afterVersion) {
	}

	public record SettingChange(String key, String beforeValue, String afterValue) {
	}

	public record Diff(List<ModChange> added, List<ModChange> removed, List<ModChange> updated,
			List<SettingChange> settingChanges) {
		public Diff {
			added = List.copyOf(added);
			removed = List.copyOf(removed);
			updated = List.copyOf(updated);
			settingChanges = List.copyOf(settingChanges);
		}

		public boolean isEmpty() {
			return added.isEmpty() && removed.isEmpty() && updated.isEmpty() && settingChanges.isEmpty();
		}
	}

	private static final String NOT_RECORDED = "(not recorded)";

	private ReceiptDiff() {
	}

	public static Diff empty() {
		return new Diff(List.of(), List.of(), List.of(), List.of());
	}

	public static Diff compare(ClientBaseline before, ClientBaseline after) {
		if (before == null || after == null) {
			return empty();
		}
		ClientBaseline left = before;
		ClientBaseline right = after;
		Map<String, ModEntry> beforeMods = new LinkedHashMap<>();
		for (ModEntry mod : left.mods) {
			if (mod != null && !mod.id().isBlank()) {
				beforeMods.put(mod.id(), mod);
			}
		}
		Map<String, ModEntry> afterMods = new LinkedHashMap<>();
		for (ModEntry mod : right.mods) {
			if (mod != null && !mod.id().isBlank()) {
				afterMods.put(mod.id(), mod);
			}
		}
		List<ModChange> added = new ArrayList<>();
		for (ModEntry mod : afterMods.values()) {
			if (!beforeMods.containsKey(mod.id())) {
				added.add(new ModChange(mod.id(), mod.name(), "", mod.version()));
			}
		}
		List<ModChange> removed = new ArrayList<>();
		for (ModEntry mod : beforeMods.values()) {
			if (!afterMods.containsKey(mod.id())) {
				removed.add(new ModChange(mod.id(), mod.name(), mod.version(), ""));
			}
		}
		List<ModChange> updated = new ArrayList<>();
		for (ModEntry afterMod : afterMods.values()) {
			ModEntry beforeMod = beforeMods.get(afterMod.id());
			if (beforeMod != null && !beforeMod.version().equals(afterMod.version())) {
				String name = afterMod.name().isBlank() ? beforeMod.name() : afterMod.name();
				updated.add(new ModChange(afterMod.id(), name, beforeMod.version(), afterMod.version()));
			}
		}
		TreeSet<String> settingKeys = new TreeSet<>();
		settingKeys.addAll(left.settings.keySet());
		settingKeys.addAll(right.settings.keySet());
		List<SettingChange> changedSettings = new ArrayList<>();
		for (String key : settingKeys) {
			String beforeValue = left.settings.getOrDefault(key, NOT_RECORDED);
			String afterValue = right.settings.getOrDefault(key, NOT_RECORDED);
			if (!Objects.equals(beforeValue, afterValue)) {
				changedSettings.add(new SettingChange(key, beforeValue, afterValue));
			}
		}
		return new Diff(added, removed, updated, changedSettings);
	}

	/**
	 * Builds a plain-text report with stable identifiers, supported settings and a
	 * non-causal explanation. It contains no paths, player names or world data.
	 */
	public static String supportReport(ClientBaseline baseline, ClientBaseline current, Diff diff, String controlVersion) {
		ClientBaseline base = baseline == null ? null : baseline;
		ClientBaseline now = current == null ? new ClientBaseline() : current;
		Diff changes = base == null ? empty() : (diff == null ? compare(base, now) : diff);
		StringBuilder out = new StringBuilder();
		out.append("Control support report\n");
		out.append("Generated locally. All timestamps are UTC.\n");
		out.append("Control: ").append(cleanLine(controlVersion == null ? now.controlVersion : controlVersion)).append('\n');
		if (base != null) {
			out.append("Baseline saved: ").append(Instant.ofEpochMilli(Math.max(0L, base.createdAtMillis))).append('\n');
			out.append("Baseline versions: Control ").append(cleanLine(base.controlVersion))
					.append(", Minecraft ").append(cleanLine(base.minecraftVersion))
					.append(", Fabric Loader ").append(cleanLine(base.loaderVersion)).append('\n');
		} else {
			out.append("Baseline saved: none\n");
		}
		out.append("Current versions: Control ").append(cleanLine(now.controlVersion))
				.append(", Minecraft ").append(cleanLine(now.minecraftVersion))
				.append(", Fabric Loader ").append(cleanLine(now.loaderVersion)).append('\n');
		if (base == null) {
			out.append('\n');
			out.append("No baseline is saved yet. Save a baseline in Change Receipt before comparing mods and settings. ")
					.append("Current mods and settings are not listed as changes without a baseline.\n");
			out.append('\n');
			out.append("Note: This report lists observed differences only. It does not prove that any mod or setting caused a crash.\n");
			return out.toString();
		}
		out.append('\n');
		out.append("Mods added (").append(changes.added().size()).append("):\n");
		if (changes.added().isEmpty()) {
			out.append("  none\n");
		}
		for (ModChange change : changes.added()) {
			out.append("  + ").append(cleanLine(change.name())).append(" [").append(cleanLine(change.id()))
					.append("] ").append(cleanLine(change.afterVersion())).append('\n');
		}
		out.append("Mods removed (").append(changes.removed().size()).append("):\n");
		if (changes.removed().isEmpty()) {
			out.append("  none\n");
		}
		for (ModChange change : changes.removed()) {
			out.append("  - ").append(cleanLine(change.name())).append(" [").append(cleanLine(change.id()))
					.append("] ").append(cleanLine(change.beforeVersion())).append('\n');
		}
		out.append("Mods updated (").append(changes.updated().size()).append("):\n");
		if (changes.updated().isEmpty()) {
			out.append("  none\n");
		}
		for (ModChange change : changes.updated()) {
			out.append("  ~ ").append(cleanLine(change.name())).append(" [").append(cleanLine(change.id()))
					.append("] ").append(cleanLine(change.beforeVersion())).append(" -> ")
					.append(cleanLine(change.afterVersion())).append('\n');
		}
		out.append("Settings changed (").append(changes.settingChanges().size()).append("):\n");
		if (changes.settingChanges().isEmpty()) {
			out.append("  none\n");
		}
		for (SettingChange change : changes.settingChanges()) {
			out.append("  ~ ").append(cleanLine(change.key())).append(": ")
					.append(cleanLine(change.beforeValue())).append(" -> ")
					.append(cleanLine(change.afterValue())).append('\n');
		}
		out.append('\n');
		out.append("Note: This report lists observed differences only. It does not prove that any mod or setting caused a crash.\n");
		return out.toString();
	}

	private static String cleanLine(String value) {
		if (value == null) {
			return "";
		}
		return value.replaceAll("[\\p{Cntrl}]", " ").trim();
	}
}
