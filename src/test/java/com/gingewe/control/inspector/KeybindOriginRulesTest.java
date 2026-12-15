package com.gingewe.control.inspector;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KeybindOriginRulesTest {
	private static final Map<String, String> LABELS = Map.of(
			"hotwire", "Hotwire (hotwire 0.9.8.1)",
			"hotwire_extra", "Hotwire Extra (hotwire_extra 1.0)",
			"control", "Control (control 0.2.1-alpha)");
	private static final List<String> IDS = KeybindOriginRules.sortedIds(LABELS);

	@Test
	void resolvesLoadedModPrefixAndLongestIdWins() {
		assertEquals("Hotwire (hotwire 0.9.8.1)",
				KeybindOriginRules.resolve(LABELS, IDS, "key.hotwire.open", "minecraft:misc"));
		assertEquals("Hotwire Extra (hotwire_extra 1.0)",
				KeybindOriginRules.resolve(LABELS, IDS, "key.hotwire_extra.flip", "minecraft:misc"));
		assertEquals("Control (control 0.2.1-alpha)",
				KeybindOriginRules.resolve(LABELS, IDS, "key.control.open_menu", "minecraft:misc"));
	}

	@Test
	void resolvesCustomCategoryNamespaceWhenModIsLoaded() {
		assertEquals("Hotwire (hotwire 0.9.8.1)",
				KeybindOriginRules.resolve(LABELS, IDS, "key.custom.open", "hotwire"));
		assertEquals("Unknown",
				KeybindOriginRules.resolve(LABELS, IDS, "key.custom.open", "not_loaded"));
	}

	@Test
	void vanillaCategoryOnlyLabelsGenuineVanillaKeyNames() {
		assertEquals("Minecraft", KeybindOriginRules.resolve(LABELS, IDS, "key.attack", "minecraft"));
		assertEquals("Minecraft", KeybindOriginRules.resolve(LABELS, IDS, "key.debug.overlay", "minecraft"));
		assertEquals("Unknown", KeybindOriginRules.resolve(LABELS, IDS, "key.unknownmod.open", "minecraft"));
		assertEquals("Unknown", KeybindOriginRules.resolve(LABELS, IDS, "key.absentmod.open", "minecraft"));
	}
}
