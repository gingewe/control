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
	void unverifiedVulkanCombinationsAreCautionedNotClaimedBroken() {
		List<String> notes = EnvironmentCompatibility.notes(Set.of("vulkanmod", "polydium", "immediatelyfast"));
		assertTrue(notes.stream().anyMatch(note -> note.contains("unverified")));
		assertTrue(notes.stream().anyMatch(note -> note.contains("depends on the exact versions")));
		assertTrue(notes.stream().anyMatch(note -> note.contains("not been runtime-tested")));
	}

	@Test
	void sodiumAndIrisPairingIsNotSilentlyAssumedCompatible() {
		List<String> notes = EnvironmentCompatibility.notes(Set.of("sodium", "iris"));
		assertEquals(1, notes.size());
		assertTrue(notes.get(0).contains("version pairing"));
	}
}
