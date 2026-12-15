package com.gingewe.control.inspector;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class KeybindInspectorTest {
	private static KeybindEntry entry(String name, String category, String keyName, String display) {
		return new KeybindEntry(name, category, keyName, display);
	}

	@Test
	void findsOverlappingBoundKeys() {
		List<KeybindEntry> entries = List.of(
				entry("Jump", "Movement", "key.keyboard.space", "Space"),
				entry("Open Inventory", "Inventory", "key.keyboard.e", "E"),
				entry("Sprint", "Movement", "key.keyboard.left.control", "Left Control"),
				entry("Open Control", "Misc", "key.keyboard.i", "I"),
				entry("Arm Input Scope", "Misc", "key.keyboard.i", "I")
		);
		List<KeybindConflict> conflicts = KeybindInspector.findOverlaps(entries);
		assertEquals(1, conflicts.size());
		assertEquals("key.keyboard.i", conflicts.get(0).boundKeyName());
		assertEquals(2, conflicts.get(0).entries().size());
		Set<String> names = KeybindInspector.conflictingKeyNames(conflicts);
		assertEquals(Set.of("key.keyboard.i"), names);
	}

	@Test
	void unboundMappingsDoNotConflict() {
		List<KeybindEntry> entries = List.of(
				entry("A", "Misc", "key.keyboard.unknown", "Not Bound"),
				entry("B", "Misc", "key.keyboard.unknown", "Not Bound"),
				entry("C", "Misc", "", "Not Bound")
		);
		assertTrue(KeybindInspector.findOverlaps(entries).isEmpty());
	}

	@Test
	void contextOnlyCategoriesAreNotReportedAsGameplayOverlaps() {
		List<KeybindEntry> entries = List.of(
				entry("Strafe Left", "Movement", "key.keyboard.a", "A"),
				new KeybindEntry("Reload Chunks", "Debug", "minecraft:debug", "key.keyboard.a", "A"),
				new KeybindEntry("Debug Overlay", "Debug", "minecraft:debug", "key.keyboard.f3", "F3"),
				new KeybindEntry("Debug Modifier", "Debug", "minecraft:debug", "key.keyboard.f3", "F3"),
				entry("Pick Block", "Gameplay", "key.mouse.middle", "Middle Button"),
				new KeybindEntry("Select On Hotbar", "Spectator", "minecraft:spectator", "key.mouse.middle", "Middle Button")
		);
		assertTrue(KeybindInspector.findOverlaps(entries).isEmpty());
	}

	@Test
	void filterMatchesNameCategoryOrKey() {
		List<KeybindEntry> entries = List.of(
				entry("Jump", "Movement", "key.keyboard.space", "Space"),
				entry("Open Inventory", "Inventory", "key.keyboard.e", "E")
		);
		assertEquals(2, KeybindInspector.filter(entries, "  ").size());
		assertEquals(1, KeybindInspector.filter(entries, "jump").size());
		assertEquals(1, KeybindInspector.filter(entries, "inventory").size());
		assertEquals(1, KeybindInspector.filter(entries, "space").size());
		assertTrue(KeybindInspector.filter(entries, "nothing").isEmpty());
	}
}
