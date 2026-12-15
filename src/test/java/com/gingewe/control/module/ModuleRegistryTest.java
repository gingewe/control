package com.gingewe.control.module;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ModuleRegistryTest {
	private static final class TestModule extends ControlModule {
		final List<Boolean> changes = new ArrayList<>();

		TestModule(String id, String name, boolean experimental, boolean defaultEnabled) {
			super(id, name, "A module for " + name, experimental, defaultEnabled);
		}

		@Override
		protected void onEnabledChanged(boolean enabled) {
			changes.add(enabled);
		}
	}

	@Test
	void lifecycleCallbackFiresOnlyOnChange() {
		TestModule module = new TestModule("input_scope", "Input Scope", true, false);
		module.setEnabled(false);
		assertTrue(module.changes.isEmpty());
		module.setEnabled(true);
		module.setEnabled(true);
		module.setEnabled(false);
		assertEquals(List.of(true, false), module.changes);
		assertFalse(module.isEnabled());
		assertTrue(module.experimental());
	}

	@Test
	void registryRejectsDuplicatesAndFilters() {
		ModuleRegistry registry = new ModuleRegistry();
		registry.register(new TestModule("input_scope", "Input Scope", true, false));
		registry.register(new TestModule("inspector", "Inspector", false, true));
		assertThrows(IllegalArgumentException.class,
				() -> registry.register(new TestModule("inspector", "Other", false, true)));
		assertEquals(2, registry.modules().size());
		assertEquals(1, registry.filter("scope").size());
		assertEquals(1, registry.filter("INSPECT").size());
		assertEquals(2, registry.filter("  ").size());
		assertNotNull(registry.find("inspector"));
		assertNull(registry.find("missing"));
	}
}
