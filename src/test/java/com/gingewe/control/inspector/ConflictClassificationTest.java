package com.gingewe.control.inspector;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConflictClassificationTest {
	private static KeybindEntry entry(String name, String category, String key, String display, String origin) {
		return new KeybindEntry(name, category, "mod:category", key, display, "key." + name, origin);
	}

	@Test
	void separatesConfirmedPotentialAndContextBindings() {
		List<KeybindEntry> entries = List.of(
				entry("A", "Misc", "key.keyboard.k", "K", "Mod A"),
				entry("B", "Misc", "key.keyboard.k", "K", "Mod B"),
				new KeybindEntry("Reload", "Debug", "minecraft:debug", "key.keyboard.a", "A", "key.debug.reload", "Minecraft"),
				entry("Strafe", "Movement", "key.keyboard.a", "A", "Minecraft"),
				new KeybindEntry("Debug Overlay", "Debug", "minecraft:debug", "key.keyboard.f3", "F3"),
				new KeybindEntry("Debug Modifier", "Debug", "minecraft:debug", "key.keyboard.f3", "F3"),
				entry("Only", "Misc", "key.keyboard.l", "L", "Mod C")
		);
		ConflictReport report = KeybindInspector.analyze(entries);
		assertEquals(1, report.confirmed().size());
		assertEquals("key.keyboard.k", report.confirmed().get(0).boundKeyName());
		assertEquals(ConflictKind.CONFIRMED, report.confirmed().get(0).kind());
		assertEquals(1, report.potential().size());
		assertEquals("key.keyboard.a", report.potential().get(0).boundKeyName());
		assertEquals(ConflictKind.POTENTIAL, report.potential().get(0).kind());
		assertEquals(1, report.contextSeparated().size());
		assertEquals("key.keyboard.f3", report.contextSeparated().get(0).boundKeyName());
		assertEquals(ConflictKind.CONTEXT_SEPARATED, report.contextSeparated().get(0).kind());
		assertEquals(1, KeybindInspector.findOverlaps(entries).size());
	}

	@Test
	void suggestsOnlyUnusedCandidateKeysAndNeverRemovesCurrentFromOtherBindings() {
		List<KeybindEntry> entries = List.of(
				entry("A", "Misc", "key.keyboard.f10", "F10", "Mod A"),
				entry("B", "Misc", "key.keyboard.f9", "F9", "Mod B"),
				entry("Target", "Misc", "key.keyboard.f8", "F8", "Mod C")
		);
		List<KeybindInspector.KeySuggestion> suggestions = KeybindInspector.suggestKeys(entries, entries.get(2), 3);
		assertEquals(3, suggestions.size());
		for (KeybindInspector.KeySuggestion suggestion : suggestions) {
			assertNotEquals("key.keyboard.f10", suggestion.keyName());
			assertNotEquals("key.keyboard.f9", suggestion.keyName());
			assertNotEquals("key.keyboard.f8", suggestion.keyName());
		}
		assertEquals(List.of("key.keyboard.f7", "key.keyboard.f6", "key.keyboard.f5"),
				suggestions.stream().map(KeybindInspector.KeySuggestion::keyName).toList());
	}

	@Test
	void originIsSearchable() {
		List<KeybindEntry> entries = List.of(
				entry("Attack", "Gameplay", "key.mouse.left", "Left Button", "Sodium (sodium 0.8.15)"),
				entry("Jump", "Movement", "key.keyboard.space", "Space", "Minecraft")
		);
		assertEquals(1, KeybindInspector.filter(entries, "sodium").size());
		assertEquals(1, KeybindInspector.filter(entries, "minecraft").size());
	}
}
