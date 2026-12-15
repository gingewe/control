package com.gingewe.control.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HotkeyPreferenceTest {
	@Test
	void preservesSavedControlBindingWhenOptionsStillHasDefault() {
		assertEquals("key.keyboard.h", HotkeyPreference.choose("key.keyboard.f10", "key.keyboard.h", "key.keyboard.f10"));
	}

	@Test
	void customBindingInOptionsWinsOverStaleControlConfig() {
		assertEquals("key.keyboard.p", HotkeyPreference.choose("key.keyboard.p", "key.keyboard.f10", "key.keyboard.f10"));
		assertEquals("key.keyboard.p", HotkeyPreference.choose("key.keyboard.p", "key.keyboard.k", "key.keyboard.f10"));
	}

	@Test
	void unboundOrInvalidOptionsFallsBackToSavedConfigThenDefault() {
		assertEquals("key.keyboard.k", HotkeyPreference.choose("key.keyboard.unknown", "key.keyboard.k", "key.keyboard.f10"));
		assertEquals("key.keyboard.f10", HotkeyPreference.choose("not-a-key", "bad", "key.keyboard.f10"));
	}

	@Test
	void preservesMouseBindingsFromOptionsAndConfig() {
		assertEquals("key.mouse.4", HotkeyPreference.choose("key.mouse.4", "key.keyboard.f10", "key.keyboard.f10"));
		assertEquals("key.mouse.4", HotkeyPreference.choose("key.keyboard.f10", "key.mouse.4", "key.keyboard.f10"));
	}
}
