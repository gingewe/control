package com.gingewe.control.health;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class ModHealthScannerTest {
	@TempDir
	Path tempDir;

	private Path jar(String name, String fabricJson, Map<String, byte[]> extra) throws IOException {
		Path path = tempDir.resolve(name);
		try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(path))) {
			if (fabricJson != null) {
				out.putNextEntry(new ZipEntry("fabric.mod.json"));
				out.write(fabricJson.getBytes(StandardCharsets.UTF_8));
				out.closeEntry();
			}
			for (Map.Entry<String, byte[]> entry : extra.entrySet()) {
				out.putNextEntry(new ZipEntry(entry.getKey()));
				out.write(entry.getValue());
				out.closeEntry();
			}
		}
		return path;
	}

	private Path jar(String name, String fabricJson) throws IOException {
		return jar(name, fabricJson, Map.of());
	}

	private static Map<String, byte[]> resources(String... paths) {
		Map<String, byte[]> map = new LinkedHashMap<>();
		for (String path : paths) {
			map.put(path, new byte[] {1, 2, 3});
		}
		return map;
	}

	private static ResolvedDependency dep(ResolvedDependency.Kind kind, String id, String version, boolean present,
			boolean matches) {
		return new ResolvedDependency(kind, id, present, version, matches);
	}

	private static ResolvedDependency depends(String id, String version, boolean present, boolean matches) {
		return dep(ResolvedDependency.Kind.DEPENDS, id, version, present, matches);
	}

	private static ResolvedDependency breaks(String id, String version, boolean present, boolean matches) {
		return dep(ResolvedDependency.Kind.BREAKS, id, version, present, matches);
	}

	private static ResolvedDependency conflicts(String id, String version, boolean present, boolean matches) {
		return dep(ResolvedDependency.Kind.CONFLICTS, id, version, present, matches);
	}

	private static ResolvedMod resolved(String id, String version, String file, boolean builtin, boolean nested,
			List<String> provides, ResolvedDependency... dependencies) {
		return new ResolvedMod(id, id, version, file, provides, builtin, nested, false, List.of(dependencies));
	}

	private static ModHealthSnapshot builtins() {
		return new ModHealthSnapshot(List.of(
				resolved("minecraft", "1.21.11", "", true, false, List.of()),
				resolved("java", "21", "", true, false, List.of()),
				resolved("fabricloader", "0.20.1", "", true, false, List.of())));
	}

	private static ModHealthSnapshot snapshot(ResolvedMod... mods) {
		List<ResolvedMod> all = new ArrayList<>(builtins().mods());
		all.addAll(List.of(mods));
		return new ModHealthSnapshot(all);
	}

	private static boolean hasIssue(ModHealthReport report, ModHealthIssue.Severity severity, String text) {
		return report.issues().stream()
				.anyMatch(issue -> issue.severity() == severity && issue.line().contains(text));
	}

	private static long countIssues(ModHealthReport report, ModHealthIssue.Severity severity) {
		return report.issues().stream().filter(issue -> issue.severity() == severity).count();
	}

	@Test
	void cleanFolderWithResolvedDependenciesAndBuiltinsIsClean() throws Exception {
		jar("a.jar", "{\"id\":\"alpha\",\"name\":\"Alpha\",\"version\":\"1.0.0\",\"provides\":[\"virtual-api\"],"
				+ "\"mixins\":[\"alpha.mixins.json\"],\"accessWidener\":\"alpha.accesswidener\"}",
				resources("alpha.mixins.json", "alpha.accesswidener", "assets/alpha/texture.png"));
		jar("b.jar", "{\"id\":\"beta\",\"name\":\"Beta\",\"version\":\"2.0.0\"}",
				resources("assets/beta/texture.png"));
		ModHealthSnapshot snapshot = snapshot(
				resolved("alpha", "1.0.0", "a.jar", false, false, List.of("virtual-api"),
						depends("minecraft", "1.21.11", true, true),
						depends("java", "21", true, true),
						depends("fabricloader", "0.20.1", true, true)),
				resolved("beta", "2.0.0", "b.jar", false, false, List.of(),
						depends("virtual-api", "1.0.0", true, true),
						depends("minecraft", "1.21.11", true, true)));
		ModHealthReport report = ModHealthScanner.scan(tempDir, snapshot);
		assertEquals(2, report.jarsScanned());
		assertEquals(2, report.activeMods());
		assertEquals(3, report.builtinMods());
		assertEquals(0, report.errors());
		assertEquals(0, report.warnings());
		assertTrue(report.clean());
		assertTrue(report.issues().isEmpty());
		assertTrue(report.summary().contains("2 JARs installed, 2 mods loaded, 0 errors, 0 warnings"));
		assertFalse(report.toText().contains(tempDir.toString()));
	}

	@Test
	void ownerInstallationFalsePositivesAreRegressionTested() throws Exception {
		// Mirrors the working OneClient shape: nested Fabric API modules, built-ins,
		// provided aliases, non-matching break ranges and a conflict with an absent mod.
		jar("fabric-api.jar", "{\"id\":\"fabric-api\",\"name\":\"Fabric API\",\"version\":\"0.141.7+1.21.11\"}");
		jar("modmenu.jar", "{\"id\":\"modmenu\",\"name\":\"Mod Menu\",\"version\":\"17.0.1\"}");
		jar("polydium.jar", "{\"id\":\"polydium\",\"name\":\"Polydium\",\"version\":\"1.4.43\"}");
		jar("oneconfig.jar", "{\"id\":\"oneconfig\",\"name\":\"OneConfig\",\"version\":\"1.12.0\"}");
		jar("sodium.jar", "{\"id\":\"sodium\",\"name\":\"Sodium\",\"version\":\"0.8.15+mc1.21.11\"}");
		jar("iris.jar", "{\"id\":\"iris\",\"name\":\"Iris\",\"version\":\"1.10.8+mc1.21.11\"}");
		jar("emf.jar", "{\"id\":\"entity_model_features\",\"name\":\"EMF\",\"version\":\"3.3.16\"}");
		jar("etf.jar", "{\"id\":\"entity_texture_features\",\"name\":\"ETF\",\"version\":\"7.2.9\"}");
		ModHealthSnapshot snapshot = snapshot(
				resolved("fabric-api", "0.141.7+1.21.11", "fabric-api.jar", false, false, List.of()),
				resolved("fabric-api-base", "1.0.5", "fabric-api.jar", false, true, List.of()),
				resolved("fabric-resource-loader-v0", "1.0.10", "fabric-api.jar", false, true, List.of()),
				resolved("fabric-key-binding-api-v1", "1.1.7", "fabric-api.jar", false, true, List.of()),
				resolved("modmenu", "17.0.1", "modmenu.jar", false, false, List.of(),
						depends("fabric-key-binding-api-v1", "1.1.7", true, true),
						depends("fabric-resource-loader-v0", "1.0.10", true, true)),
				resolved("oneconfig", "1.12.0", "oneconfig.jar", false, false,
						List.of("oneconfigv1", "oneconfigbootstrap"),
						depends("fabric-api", "0.141.7+1.21.11", true, true),
						breaks("hotwire", "0.9.8.1-beta.2", true, false)),
				resolved("polydium", "1.4.43", "polydium.jar", false, false, List.of(),
						depends("oneconfigv1", "1.12.0", true, true),
						depends("fabric-language-kotlin", "1.14.4", true, true),
						breaks("sodium", "0.8.15+mc1.21.11", true, false),
						conflicts("vulkanmod", "", false, false)),
				resolved("fabric-language-kotlin", "1.14.4", "fabric-language-kotlin.jar", false, false, List.of()),
				resolved("sodium", "0.8.15+mc1.21.11", "sodium.jar", false, false, List.of("indium"),
						depends("fabric-resource-loader-v0", "1.0.10", true, true),
						breaks("iris", "1.10.8+mc1.21.11", true, false),
						breaks("fabric-api", "0.141.7+1.21.11", true, false)),
				resolved("iris", "1.10.8+mc1.21.11", "iris.jar", false, false, List.of(),
						depends("fabric-resource-loader-v0", "1.0.10", true, true)),
				resolved("entity_model_features", "3.3.16", "emf.jar", false, false, List.of(),
						depends("entity_texture_features", "7.2.9", true, true),
						breaks("entity_texture_features", "7.2.9", true, false)),
				resolved("entity_texture_features", "7.2.9", "etf.jar", false, false, List.of(),
						breaks("entity_model_features", "3.3.16", true, false)));
		ModHealthReport report = ModHealthScanner.scan(tempDir, snapshot);
		assertEquals(8, report.jarsScanned());
		assertEquals(12, report.activeMods());
		assertEquals(3, report.nestedMods());
		assertEquals(3, report.builtinMods());
		assertEquals(0, report.errors(), () -> report.toText());
		assertEquals(0, report.warnings(), () -> report.toText());
		assertTrue(report.clean());
		assertFalse(report.toText().contains("Required dependency"));
		assertFalse(report.toText().contains("Declares a break"));
	}

	@Test
	void duplicateIdsMissingMetadataAndFilesAreReported() throws Exception {
		jar("a.jar", "{\"id\":\"alpha\",\"name\":\"Alpha\",\"version\":\"1.0.0\",\"environment\":\"server\","
				+ "\"mixins\":[\"missing.mixins.json\"],\"accessWidener\":\"missing.accesswidener\"}",
				resources("assets/shared/file.txt"));
		jar("c.jar", "{\"id\":\"alpha\",\"name\":\"Alpha Duplicate\",\"version\":\"1.0.0\"}");
		Path broken = tempDir.resolve("broken.jar");
		Files.writeString(broken, "plain text");
		ModHealthSnapshot snapshot = snapshot(
				resolved("alpha", "1.0.0", "a.jar", false, false, List.of()),
				resolved("beta", "1.0.0", "missing.jar", false, false, List.of(),
						depends("missing-lib", "", false, false)));
		ModHealthReport report = ModHealthScanner.scan(tempDir, snapshot);
		assertEquals(3, report.jarsScanned());
		assertEquals(2, report.activeMods());
		assertTrue(report.errors() >= 2, "duplicate id and unreadable JAR are errors");
		assertTrue(report.warnings() >= 4, "server-only, missing mixin, missing access widener and missing dependency");
		assertTrue(hasIssue(report, ModHealthIssue.Severity.ERROR, "Duplicate mod id in a.jar and c.jar"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.ERROR, "could not be opened as a ZIP archive"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.WARNING, "Server-only mod"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.WARNING, "Mixin config 'missing.mixins.json'"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.WARNING, "Access widener 'missing.accesswidener'"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.WARNING, "Required dependency 'missing-lib'"));
		String text = report.toText();
		assertTrue(text.contains("Control mod folder health report"));
		assertTrue(text.contains("Installed JARs scanned: 3"));
		assertTrue(text.contains("Active loaded mods: 2 (+ 3 built-in)"));
		assertTrue(text.contains("not a crash diagnosis"));
		assertFalse(text.contains(tempDir.toString()));
		assertFalse(text.toLowerCase().contains("username"));
	}

	@Test
	void versionPredicatesBreaksAndConflictsAreDistinguishedAndDeduplicated() throws Exception {
		ModHealthSnapshot snapshot = snapshot(
				resolved("alpha", "1.0.0", "", false, false, List.of(),
						depends("beta", "2.0.0", true, false),
						depends("absent-lib", "", false, false),
						breaks("beta", "2.0.0", true, true),
						depends("gamma", "1.0.0", true, true)),
				resolved("beta", "2.0.0", "", false, false, List.of(),
						breaks("alpha", "1.0.0", true, true),
						breaks("gamma", "1.0.0", true, false),
						conflicts("gamma", "1.0.0", true, true)),
				resolved("gamma", "1.0.0", "", false, false, List.of(),
						conflicts("beta", "2.0.0", true, true)));
		ModHealthReport report = ModHealthScanner.scan(null, snapshot);
		assertEquals(0, report.jarsScanned());
		assertEquals(3, report.activeMods());
		assertEquals(1, report.errors(), () -> report.toText());
		assertEquals(2, report.warnings(), () -> report.toText());
		assertEquals(1, report.infos(), () -> report.toText());
		assertTrue(hasIssue(report, ModHealthIssue.Severity.WARNING, "does not satisfy the declared version range"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.WARNING, "Required dependency 'absent-lib'"));
		assertEquals(1, countIssues(report, ModHealthIssue.Severity.ERROR));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.ERROR, "Mutual declared break with 'beta' 2.0.0"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.INFO, "Mutual declared conflict with 'gamma' 1.0.0"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.INFO, "soft; Fabric Loader does not block loading"));
		assertFalse(report.toText().contains("breaks with 'gamma'"), "non-matching break range is not a finding");
	}

	@Test
	void unloadedInstalledJarDependenciesAreNotConfirmedFailures() throws Exception {
		jar("newmod.jar", "{\"id\":\"newmod\",\"name\":\"New Mod\",\"version\":\"1.0.0\","
				+ "\"depends\":{\"missing-lib\":\"*\"}}");
		ModHealthReport report = ModHealthScanner.scan(tempDir, builtins());
		assertEquals(1, report.jarsScanned());
		assertEquals(0, report.activeMods());
		assertEquals(0, report.errors());
		assertEquals(0, report.warnings());
		assertTrue(report.clean());
		assertFalse(report.toText().contains("Required dependency 'missing-lib'"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.INFO, "not loaded in this session"));
	}

	@Test
	void resourceOverlapsAreInformationalNotWarnings() throws Exception {
		jar("a.jar", "{\"id\":\"alpha\",\"name\":\"Alpha\",\"version\":\"1.0.0\"}",
				resources("assets/shared/file.txt"));
		jar("b.jar", "{\"id\":\"beta\",\"name\":\"Beta\",\"version\":\"1.0.0\"}",
				resources("assets/shared/file.txt"));
		ModHealthSnapshot snapshot = snapshot(
				resolved("alpha", "1.0.0", "a.jar", false, false, List.of()),
				resolved("beta", "1.0.0", "b.jar", false, false, List.of()));
		ModHealthReport report = ModHealthScanner.scan(tempDir, snapshot);
		assertEquals(0, report.errors());
		assertEquals(0, report.warnings());
		assertEquals(1, report.infos());
		assertTrue(report.clean());
		assertTrue(hasIssue(report, ModHealthIssue.Severity.INFO, "assets/shared/file.txt"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.INFO, "usually harmless"));
		assertTrue(report.summary().contains("0 warnings"));
	}

	@Test
	void malformedUnreadableAndNonFabricJarsAreHandledWithoutCrashing() throws Exception {
		jar("broken-json.jar", "{broken");
		jar("no-id.jar", "{\"name\":\"No Id\",\"version\":\"1.0.0\"}");
		jar("no-version.jar", "{\"id\":\"noversion\",\"name\":\"No Version\"}");
		jar("not-fabric.jar", null);
		jar("not-object.jar", "[1,2,3]");
		jar("deep-json.jar", "[".repeat(4000) + "]".repeat(4000));
		Files.writeString(tempDir.resolve("not-a-zip.jar"), "plain text");
		jar("oversized.jar", "{\"id\":\"big\"}" + " ".repeat(ModHealthScanner.MAX_METADATA_BYTES + 16));
		ModHealthReport report = ModHealthScanner.scan(tempDir, ModHealthSnapshot.empty());
		assertEquals(8, report.jarsScanned());
		assertEquals(0, report.activeMods());
		assertTrue(hasIssue(report, ModHealthIssue.Severity.ERROR, "not valid JSON"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.ERROR, "has no mod id"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.ERROR, "is not a JSON object"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.WARNING, "has no version"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.INFO, "No fabric.mod.json found"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.ERROR, "could not be opened as a ZIP archive"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.ERROR, "too large to inspect"));
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("dependency checks were skipped")));
		assertFalse(report.toText().contains(tempDir.toString()));
	}

	@Test
	void missingFolderReturnsNoteInsteadOfThrowing() {
		ModHealthReport report = ModHealthScanner.scan(tempDir.resolve("missing"), builtins());
		assertEquals(0, report.jarsScanned());
		assertEquals(0, report.activeMods());
		assertEquals(3, report.builtinMods());
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("not found")));
		assertFalse(report.toText().contains(tempDir.toString()));
		assertTrue(ModHealthScanner.scan(null, ModHealthSnapshot.empty()).notes().stream()
				.anyMatch(note -> note.contains("not found")));
	}

	@Test
	void snapshotTruncationIsReportedInNotesAndTruncatedFlag() {
		List<String> provides = new ArrayList<>();
		for (int i = 0; i < ModHealthScanner.MAX_PROVIDES_PER_MOD + 5; i++) {
			provides.add("alias" + i);
		}
		List<ResolvedDependency> deps = new ArrayList<>();
		for (int i = 0; i < ModHealthScanner.MAX_DEPENDENCIES_PER_MOD + 2; i++) {
			deps.add(depends("heavy", "1.0.0", true, true));
		}
		List<ResolvedMod> mods = new ArrayList<>();
		mods.add(new ResolvedMod("heavy", "Heavy", "1.0.0", "", provides, false, false, false, deps));
		for (int i = 0; i <= ModHealthScanner.MAX_RESOLVED_MODS; i++) {
			mods.add(resolved("extra" + i, "1.0.0", "", false, false, List.of()));
		}
		ModHealthReport report = ModHealthScanner.scan(tempDir, new ModHealthSnapshot(mods));
		assertEquals(ModHealthScanner.MAX_RESOLVED_MODS, report.activeMods());
		assertTrue(report.truncated());
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("Provided aliases were truncated for heavy")));
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("Dependency list was truncated for heavy")));
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("mod list was truncated at 4096")));
		String text = report.toText();
		assertTrue(text.contains("Note: results were truncated by the scan limits."));
		assertTrue(text.contains("Provided aliases were truncated for heavy"));
	}

	@Test
	void nestedJarsAreNotedAndNotScannedDirectly() throws Exception {
		jar("nested.jar", "{\"id\":\"nested\",\"name\":\"Nested\",\"version\":\"1.0.0\"}",
				resources("META-INF/jars/inner.jar"));
		ModHealthSnapshot snapshot = snapshot(
				resolved("nested", "1.0.0", "nested.jar", false, false, List.of()),
				resolved("inner", "1.2.3", "nested.jar", false, true, List.of()));
		ModHealthReport report = ModHealthScanner.scan(tempDir, snapshot);
		assertEquals(2, report.activeMods());
		assertEquals(1, report.nestedMods());
		assertEquals(0, report.errors());
		assertEquals(0, report.warnings());
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("Nested jar entries were seen")));
	}
}
