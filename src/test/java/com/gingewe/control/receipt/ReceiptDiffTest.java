package com.gingewe.control.receipt;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ReceiptDiffTest {
	@TempDir
	Path tempDir;

	private static ClientBaseline baseline(String controlVersion) {
		ClientBaseline baseline = new ClientBaseline();
		baseline.createdAtMillis = 1_700_000_000_000L;
		baseline.controlVersion = controlVersion;
		baseline.minecraftVersion = "1.21.11";
		baseline.loaderVersion = "0.20.1";
		baseline.mods = new ArrayList<>(List.of(
				new ModEntry("sodium", "Sodium", "0.8.15"),
				new ModEntry("oldmod", "Old Mod", "1.0"),
				new ModEntry("same", "Same", "1.0")));
		Map<String, String> settings = new LinkedHashMap<>();
		settings.put("renderDistance", "12");
		settings.put("enableVsync", "true");
		baseline.settings = settings;
		return baseline;
	}

	@Test
	void comparesAddedRemovedUpdatedAndSupportedSettings() {
		ClientBaseline before = baseline("0.2.0-alpha");
		ClientBaseline after = baseline("0.2.0-alpha");
		after.mods = new ArrayList<>(List.of(
				new ModEntry("sodium", "Sodium", "0.8.16"),
				new ModEntry("newmod", "New Mod", "2.0"),
				new ModEntry("same", "Same", "1.0")));
		after.settings.put("renderDistance", "16");
		after.settings.put("newSetting", "value");
		ReceiptDiff.Diff diff = ReceiptDiff.compare(before, after);
		assertEquals(1, diff.added().size());
		assertEquals("newmod", diff.added().get(0).id());
		assertEquals(1, diff.removed().size());
		assertEquals("oldmod", diff.removed().get(0).id());
		assertEquals(1, diff.updated().size());
		assertEquals("0.8.15", diff.updated().get(0).beforeVersion());
		assertEquals("0.8.16", diff.updated().get(0).afterVersion());
		assertEquals(2, diff.settingChanges().size());
		assertFalse(diff.isEmpty());
	}

	@Test
	void identicalSnapshotsProduceEmptyDiff() {
		ClientBaseline before = baseline("0.2.0-alpha");
		ReceiptDiff.Diff diff = ReceiptDiff.compare(before, baseline("0.2.0-alpha"));
		assertTrue(diff.isEmpty());
	}

	@Test
	void reportIsSanitizedAndMakesNoCausalClaim() {
		ClientBaseline before = baseline("0.2.0-alpha");
		ClientBaseline after = baseline("0.2.0-alpha");
		after.mods = new ArrayList<>(List.of(new ModEntry("newmod", "New Mod\nInjected", "2.0")));
		ReceiptDiff.Diff diff = ReceiptDiff.compare(before, after);
		String report = ReceiptDiff.supportReport(before, after, diff, "0.2.0-alpha");
		assertTrue(report.contains("Control support report"));
		assertTrue(report.contains("newmod"));
		assertTrue(report.contains("does not prove that any mod or setting caused a crash"));
		assertTrue(report.contains("Baseline saved: 2023-11-14"));
		assertFalse(report.contains("\nInjected\n"));
		assertFalse(report.toLowerCase().contains("username"));
		assertFalse(report.toLowerCase().contains("c:\\\\"));
	}

	@Test
	void reportWithoutBaselineIsExplicitAndHasNoDiffSections() {
		ClientBaseline current = baseline("0.3.4-alpha");
		current.controlVersion = "0.3.4-alpha\nInjected";
		String report = ReceiptDiff.supportReport(null, current, null, "0.3.4-alpha");
		assertTrue(report.contains("Control support report"));
		assertTrue(report.contains("Baseline saved: none"));
		assertTrue(report.contains("No baseline is saved yet"));
		assertTrue(report.contains("does not prove"));
		assertFalse(report.contains("Mods added"));
		assertFalse(report.contains("Mods removed"));
		assertFalse(report.contains("Mods updated"));
		assertFalse(report.contains("Settings changed"));
		assertFalse(report.contains("sodium"));
		assertFalse(report.contains("\nInjected"));
		assertFalse(report.toLowerCase().contains("username"));
		assertFalse(report.toLowerCase().contains("c:\\\\"));
		assertTrue(ReceiptDiff.compare(null, current).isEmpty());
		assertTrue(ReceiptDiff.empty().isEmpty());
	}

	@Test
	void reportShowsExactSettingTransitionWithoutPrivateFields() {
		ClientBaseline before = baseline("0.2.1-alpha");
		ClientBaseline after = baseline("0.2.1-alpha");
		after.settings.put("bobView", "false");
		String report = ReceiptDiff.supportReport(before, after, null, "0.2.1-alpha");
		assertFalse(report.contains("~ enableVsync: true -> true"));
		assertFalse(report.contains("renderDistance: 12 -> 12"));
		assertTrue(report.contains("~ bobView: (not recorded) -> false"));

		after.settings.put("renderDistance", "16\nServer: secret.example\nToken: abc");
		String injected = ReceiptDiff.supportReport(before, after, null, "0.2.1-alpha");
		assertFalse(injected.contains("\nServer:"));
		assertFalse(injected.contains("\nToken:"));
		assertFalse(injected.contains("accessToken"));
		assertFalse(injected.contains("playerName"));
	}

	@Test
	void baselineStoreRoundTripsSanitizesAndIgnoresMalformedFiles() throws Exception {
		Path file = tempDir.resolve("baseline.json");
		ClientBaseline snapshot = baseline("0.2.0-alpha");
		snapshot.mods.add(new ModEntry("bad\nid", "Bad\u0001Name", "1.0"));
		assertTrue(BaselineStore.save(file, snapshot));
		ClientBaseline loaded = BaselineStore.load(file).orElseThrow();
		assertEquals(1_700_000_000_000L, loaded.createdAtMillis);
		assertTrue(loaded.mods.stream().anyMatch(mod -> mod.id().equals("bad id")));
		assertFalse(Files.exists(tempDir.resolve("baseline.json.tmp")));

		Files.writeString(file, "{broken");
		BaselineStore.LoadResult broken = BaselineStore.loadResult(file);
		assertTrue(broken.baseline().isEmpty());
		assertNotNull(broken.notice());
		assertTrue(Files.exists(tempDir.resolve("baseline.json.corrupt")));
		assertTrue(BaselineStore.load(tempDir.resolve("missing.json")).isEmpty());
	}

	@Test
	void futureSchemaIsRejectedAndBackedUpInsteadOfDowngraded() throws Exception {
		Path file = tempDir.resolve("baseline.json");
		String future = "{\"schemaVersion\": " + (ClientBaseline.CURRENT_SCHEMA + 1) + ", \"futureField\": \"keep\"}";
		Files.writeString(file, future);
		BaselineStore.LoadResult result = BaselineStore.loadResult(file);
		assertTrue(result.baseline().isEmpty());
		assertNotNull(result.notice());
		assertTrue(result.notice().contains("newer than supported"));
		assertEquals(future, Files.readString(file), "future file must not be rewritten");
		assertEquals(future, Files.readString(tempDir.resolve("baseline.json.corrupt")));
	}

	@Test
	void veryLargeBaselineSkipsUnboundedBackupCopy() throws Exception {
		Path file = tempDir.resolve("baseline.json");
		Files.writeString(file, "x".repeat(1024 * 1024 + 16));
		BaselineStore.LoadResult result = BaselineStore.loadResult(file);
		assertTrue(result.baseline().isEmpty());
		assertNotNull(result.notice());
		assertTrue(result.notice().contains("Backup skipped"));
		assertFalse(Files.exists(tempDir.resolve("baseline.json.corrupt")));
		assertEquals(1024 * 1024 + 16, Files.size(file), "oversized file must not be modified");
	}

	@Test
	void fullListsAreNotReportedAsChangedWithoutDroppingEntries() {
		ClientBaseline baseline = new ClientBaseline();
		for (int i = 0; i < 2048; i++) {
			baseline.mods.add(new ModEntry("mod" + i, "Mod " + i, "1.0"));
		}
		for (int i = 0; i < 128; i++) {
			baseline.settings.put("setting" + i, "value");
		}
		assertFalse(baseline.sanitize(), "a list exactly at its cap did not drop anything");
		baseline.mods.add(new ModEntry("extra", "Extra", "1.0"));
		assertTrue(baseline.sanitize());
		assertEquals(2048, baseline.mods.size());
	}
}
