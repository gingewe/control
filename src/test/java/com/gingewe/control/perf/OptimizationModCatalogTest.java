package com.gingewe.control.perf;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class OptimizationModCatalogTest {
	@Test
	void catalogIncludesPolydiumAndHasUniqueIds() {
		Set<String> ids = new HashSet<>();
		boolean polydium = false;
		for (OptimizationModCatalog.Entry entry : OptimizationModCatalog.known()) {
			assertTrue(ids.add(entry.id()), "duplicate optimization mod id: " + entry.id());
			assertFalse(entry.name().isBlank());
			if ("polydium".equals(entry.id()) && "Polydium".equals(entry.name())) {
				polydium = true;
			}
		}
		assertTrue(polydium, "Polydium must be listed in the diagnostic optimization mod list");
		assertTrue(ids.contains("sodium"));
		assertTrue(ids.contains("vulkanmod") == false, "VulkanMod is a renderer, not an optimization mod");
	}
}
