package com.gingewe.control.navigation;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class ControlPageTest {
	@Test
	void primarySidebarKeepsSixEntriesAndPerformanceLab() {
		ControlPage[] primary = ControlPage.primaryPages();
		assertArrayEquals(new ControlPage[] {
				ControlPage.OVERVIEW, ControlPage.TOOLS, ControlPage.RECEIPT,
				ControlPage.PERFORMANCE, ControlPage.SETTINGS, ControlPage.ABOUT
		}, primary);
		assertTrue(ControlPage.PERFORMANCE.isToolPage() == false, "Performance Lab stays a primary page");
		assertTrue(ControlPage.MODULES.isToolPage());
		assertTrue(ControlPage.INSPECTOR.isToolPage());
		assertTrue(ControlPage.QUICK_ACTIONS.isToolPage());
		assertTrue(ControlPage.PACK_XRAY.isToolPage());
		assertTrue(ControlPage.SOUND.isToolPage());
	}

	@Test
	void fromKeyAcceptsEnumNamesAndLegacyAliases() {
		for (ControlPage page : ControlPage.values()) {
			assertEquals(page, ControlPage.fromKey(page.name()));
			assertEquals(page, ControlPage.fromKey(page.name().toLowerCase(Locale.ROOT)));
		}
		assertEquals(ControlPage.OVERVIEW, ControlPage.fromKey(null));
		assertEquals(ControlPage.OVERVIEW, ControlPage.fromKey("unknown"));
		assertEquals(ControlPage.OVERVIEW, ControlPage.fromKey("home"));
		assertEquals(ControlPage.QUICK_ACTIONS, ControlPage.fromKey("actions"));
		assertEquals(ControlPage.PACK_XRAY, ControlPage.fromKey("xray"));
		assertEquals(ControlPage.PACK_XRAY, ControlPage.fromKey("packxray"));
		assertEquals(ControlPage.PERFORMANCE, ControlPage.fromKey("perf"));
		assertEquals(ControlPage.SOUND, ControlPage.fromKey("sounds"));
		assertEquals(ControlPage.SOUND, ControlPage.fromKey("mixer"));
		assertEquals(ControlPage.RECEIPT, ControlPage.fromKey("change-receipt"));
	}

	@Test
	void commandKeysIncludeEveryDocumentedAlias() {
		List<String> keys = ControlPage.commandKeys();
		assertEquals(keys.size(), keys.stream().distinct().count(), "command keys must be unique");
		assertEquals(ControlPage.OVERVIEW, ControlPage.fromKey("home"));
		assertEquals(ControlPage.RECEIPT, ControlPage.fromKey("diagnostics"));
		assertEquals(ControlPage.RECEIPT, ControlPage.fromKey("health"));
		assertEquals(ControlPage.RECEIPT, ControlPage.fromKey("mod_health"));
		assertEquals(ControlPage.RECEIPT, ControlPage.fromKey("modhealth"));
		assertEquals(ControlPage.RECEIPT, ControlPage.fromKey("change_receipt"));
		assertEquals(ControlPage.PERFORMANCE, ControlPage.fromKey("performance_lab"));
		assertEquals(ControlPage.SOUND, ControlPage.fromKey("sound_inspector"));
		for (String key : List.of("home", "actions", "xray", "packxray", "perf", "performance_lab",
				"sounds", "mixer", "sound_inspector", "diagnostics", "health", "mod_health", "modhealth",
				"change_receipt", "tools", "receipt", "overview")) {
			assertTrue(keys.contains(key), "missing command key: " + key);
		}
	}
}
