package com.gingewe.control.navigation;

import com.gingewe.control.config.ControlConfig;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ToolCatalogTest {
	@Test
	void catalogHasSixUniqueToolsInStableOrder() {
		assertEquals(6, ToolCatalog.TOOLS.size());
		assertEquals(List.of("inspector", "quick_actions", "pack_xray", "sound_inspector", "input_scope", "modules"),
				ToolCatalog.ids());
		assertEquals(ToolCatalog.TOOLS.size(), ToolCatalog.ids().stream().distinct().count());
		assertEquals(ControlConfig.KNOWN_TOOLS, ToolCatalog.ids(), "config validation uses the shared catalog");
		for (ToolCatalog.Tool tool : ToolCatalog.TOOLS) {
			assertFalse(tool.name().isBlank());
			assertFalse(tool.shortName().isBlank());
			assertFalse(tool.category().isBlank());
			assertFalse(tool.description().isBlank());
			assertEquals(tool, ToolCatalog.byId(tool.id()));
			assertEquals(tool, ToolCatalog.byId("  " + tool.id().toUpperCase() + " "));
		}
		assertNull(ToolCatalog.byId("bogus"));
		assertNull(ToolCatalog.byId(null));
		assertFalse(ToolCatalog.isKnown("bogus"));
	}

	@Test
	void onlyInputScopeIsExperimentalAndModuleBackedToolsMapToModules() {
		for (ToolCatalog.Tool tool : ToolCatalog.TOOLS) {
			assertEquals(tool.id().equals("input_scope"), tool.experimental(), "experimental flag: " + tool.id());
		}
		assertEquals("input_scope", ToolCatalog.byId("input_scope").moduleId());
		assertEquals("inspector", ToolCatalog.byId("inspector").moduleId());
		assertEquals("quick_actions", ToolCatalog.byId("quick_actions").moduleId());
		assertEquals("pack_xray", ToolCatalog.byId("pack_xray").moduleId());
		assertEquals("sound_inspector", ToolCatalog.byId("sound_inspector").moduleId());
		assertNull(ToolCatalog.byId("modules").moduleId(), "Modules is the management card, not a module toggle");
	}
}
