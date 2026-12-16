package com.gingewe.control.health;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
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

	private static boolean hasIssue(ModHealthReport report, ModHealthIssue.Severity severity, String text) {
		return report.issues().stream()
				.anyMatch(issue -> issue.severity() == severity && issue.line().contains(text));
	}

	@Test
	void cleanFolderWithSatisfiedDependenciesAndBuiltinsIsClean() throws Exception {
		jar("a.jar", "{\"id\":\"alpha\",\"name\":\"Alpha\",\"version\":\"1.0.0\",\"provides\":[\"virtual-api\"],"
				+ "\"depends\":{\"minecraft\":\"*\",\"java\":\"*\",\"fabricloader\":\"*\"},"
				+ "\"mixins\":[\"alpha.mixins.json\"],\"accessWidener\":\"alpha.accesswidener\"}",
				resources("alpha.mixins.json", "alpha.accesswidener", "assets/alpha/texture.png"));
		jar("b.jar", "{\"id\":\"beta\",\"name\":\"Beta\",\"version\":\"2.0.0\",\"depends\":{\"virtual-api\":\"*\"}}",
				resources("assets/beta/texture.png"));
		ModHealthReport report = ModHealthScanner.scan(tempDir);
		assertEquals(2, report.jarsScanned());
		assertEquals(2, report.modsFound());
		assertEquals(0, report.errors());
		assertEquals(0, report.warnings());
		assertTrue(report.clean());
		assertTrue(report.issues().isEmpty());
		assertTrue(report.summary().contains("2 JARs, 2 mods, 0 errors, 0 warnings"));
		assertFalse(report.toText().contains(tempDir.toString()));
	}

	@Test
	void duplicateIdsMissingDependenciesConflictsAndMissingFilesAreReported() throws Exception {
		jar("a.jar", "{\"id\":\"alpha\",\"name\":\"Alpha\",\"version\":\"1.0.0\",\"environment\":\"server\","
				+ "\"depends\":{\"missing-lib\":\"*\"},\"mixins\":[\"missing.mixins.json\"],"
				+ "\"accessWidener\":\"missing.accesswidener\",\"breaks\":{\"beta\":\"*\"}}",
				resources("assets/shared/file.txt"));
		jar("b.jar", "{\"id\":\"beta\",\"name\":\"Beta\",\"version\":\"1.0.0\",\"conflicts\":{\"alpha\":\"*\"}}",
				resources("assets/shared/file.txt"));
		jar("c.jar", "{\"id\":\"alpha\",\"name\":\"Alpha Duplicate\",\"version\":\"1.0.0\"}");
		ModHealthReport report = ModHealthScanner.scan(tempDir);
		assertEquals(3, report.jarsScanned());
		assertEquals(2, report.modsFound());
		assertTrue(report.errors() >= 3, "duplicate id and two declared conflicts are errors");
		assertTrue(report.warnings() >= 5, "missing dependency, mixin, access widener, server-only and resource overlap");
		assertTrue(hasIssue(report, ModHealthIssue.Severity.ERROR, "Duplicate mod id in a.jar and c.jar"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.WARNING, "Required dependency 'missing-lib'"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.WARNING, "Mixin config 'missing.mixins.json'"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.WARNING, "Access widener 'missing.accesswidener'"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.WARNING, "Server-only mod"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.WARNING, "assets/shared/file.txt"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.ERROR, "Declares a conflict with 'beta'"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.ERROR, "Declares a conflict with 'alpha'"));
		String text = report.toText();
		assertTrue(text.contains("Control mod folder health report"));
		assertTrue(text.contains("Version ranges are not evaluated"));
		assertFalse(text.contains(tempDir.toString()));
		assertFalse(text.toLowerCase().contains("username"));
	}

	@Test
	void absentConflictsAndProvidedIdsDoNotWarn() throws Exception {
		jar("a.jar", "{\"id\":\"alpha\",\"name\":\"Alpha\",\"version\":\"1.0.0\",\"provides\":[\"virtual-api\"],"
				+ "\"breaks\":{\"not-installed\":\"*\"}}");
		jar("b.jar", "{\"id\":\"beta\",\"name\":\"Beta\",\"version\":\"1.0.0\",\"depends\":{\"virtual-api\":\"*\"}}");
		ModHealthReport report = ModHealthScanner.scan(tempDir);
		assertEquals(0, report.errors());
		assertEquals(0, report.warnings());
		assertTrue(report.clean());
	}

	@Test
	void malformedUnreadableAndNonFabricJarsAreHandledWithoutCrashing() throws Exception {
		jar("broken-json.jar", "{broken");
		jar("no-id.jar", "{\"name\":\"No Id\",\"version\":\"1.0.0\"}");
		jar("no-version.jar", "{\"id\":\"noversion\",\"name\":\"No Version\"}");
		jar("not-fabric.jar", null);
		Files.writeString(tempDir.resolve("not-a-zip.jar"), "plain text");
		jar("oversized.jar", "{\"id\":\"big\"}" + " ".repeat(ModHealthScanner.MAX_METADATA_BYTES + 16));
		ModHealthReport report = ModHealthScanner.scan(tempDir);
		assertEquals(6, report.jarsScanned());
		assertEquals(1, report.modsFound());
		assertTrue(hasIssue(report, ModHealthIssue.Severity.ERROR, "not valid JSON"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.ERROR, "has no mod id"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.WARNING, "has no version"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.INFO, "No fabric.mod.json found"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.ERROR, "could not be opened as a ZIP archive"));
		assertTrue(hasIssue(report, ModHealthIssue.Severity.ERROR, "too large to inspect"));
		assertFalse(report.toText().contains(tempDir.toString()));
	}

	@Test
	void missingFolderReturnsNoteInsteadOfThrowing() {
		ModHealthReport report = ModHealthScanner.scan(tempDir.resolve("missing"));
		assertEquals(0, report.jarsScanned());
		assertEquals(0, report.modsFound());
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("not found")));
		assertFalse(report.toText().contains(tempDir.toString()));
		assertTrue(ModHealthScanner.scan(null).notes().stream().anyMatch(note -> note.contains("not found")));
	}

	@Test
	void nestedJarsAreNotedAndNotScanned() throws Exception {
		jar("nested.jar", "{\"id\":\"nested\",\"name\":\"Nested\",\"version\":\"1.0.0\"}",
				resources("META-INF/jars/inner.jar"));
		ModHealthReport report = ModHealthScanner.scan(tempDir);
		assertEquals(1, report.modsFound());
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("Nested jars")));
	}
}
