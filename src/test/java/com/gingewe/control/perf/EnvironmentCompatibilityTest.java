package com.gingewe.control.perf;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class EnvironmentCompatibilityTest {
	@Test
	void cleanAndOrdinaryModSetsHaveNoRendererWarnings() {
		assertTrue(EnvironmentCompatibility.notes(Set.of()).isEmpty());
		assertTrue(EnvironmentCompatibility.notes(Set.of("sodium", "lithium", "immediatelyfast")).isEmpty());
	}

	@Test
	void vulkanWithSodiumOrIrisIsFlaggedAsDocumentedIncompatibility() {
		List<String> notes = EnvironmentCompatibility.notes(Set.of("vulkanmod", "sodium"));
		assertTrue(notes.stream().anyMatch(note -> note.contains("incompatible")));
		List<String> irisNotes = EnvironmentCompatibility.notes(Set.of("vulkanmod", "iris"));
		assertTrue(irisNotes.stream().anyMatch(note -> note.contains("incompatible")));
	}

	@Test
	void vulkanCombinationsReportVerifiedStartupAndKnownConflicts() {
		List<String> notes = EnvironmentCompatibility.notes(Set.of("vulkanmod", "polydium", "immediatelyfast"));
		assertTrue(notes.stream().anyMatch(note -> note.contains("Polydium declares a conflict with VulkanMod")));
		assertTrue(notes.stream().anyMatch(note -> note.contains("failed in an isolated harness")));
		assertTrue(notes.stream().anyMatch(note -> note.contains("depends on the exact versions")));
		assertTrue(notes.stream().anyMatch(note -> note.contains("startup with VulkanMod 0.6.8+1.21.11 was verified")));
		assertTrue(notes.stream().anyMatch(note -> note.contains("interactive UI rendering is not verified")));
	}

	@Test
	void sodiumAndIrisPairingIsNotSilentlyAssumedCompatible() {
		List<String> notes = EnvironmentCompatibility.notes(Set.of("sodium", "iris"));
		assertEquals(1, notes.size());
		assertTrue(notes.get(0).contains("version pairing"));
	}
}
