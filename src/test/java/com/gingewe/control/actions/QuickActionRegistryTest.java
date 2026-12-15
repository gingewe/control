package com.gingewe.control.actions;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class QuickActionRegistryTest {
	@Test
	void registerFilterAndRun() {
		QuickActionRegistry registry = new QuickActionRegistry();
		AtomicInteger counter = new AtomicInteger();
		registry.register(new ActionSpec("vanilla.video", "Open Video Settings", "Vanilla settings", "Opens video settings."), counter::incrementAndGet);
		registry.register(new ActionSpec("control.copy", "Copy version", "Local utility", "Copies version info."), () -> counter.addAndGet(10));

		assertEquals(2, registry.entries().size());
		assertEquals(2, registry.filter("").size());
		assertEquals(1, registry.filter("video").size());
		assertEquals(1, registry.filter("utility").size());
		assertEquals(1, registry.filter("version info").size());
		assertTrue(registry.filter("missing").isEmpty());

		assertTrue(registry.run("control.copy"));
		assertEquals(10, counter.get());
		assertFalse(registry.run("missing"));
		assertEquals(10, counter.get());
	}

	@Test
	void duplicateIdIsRejected() {
		QuickActionRegistry registry = new QuickActionRegistry();
		registry.register(new ActionSpec("id", "Title", "Category", "Description"), () -> {
		});
		assertThrows(IllegalArgumentException.class,
				() -> registry.register(new ActionSpec("id", "Other", "Category", "Description"), () -> {
				}));
	}
}
