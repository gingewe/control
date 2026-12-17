package com.gingewe.control.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ConfigStoreTest {
	@TempDir
	Path tempDir;

	@Test
	void missingFileGivesSafeDefaults() {
		ConfigStore.LoadResult result = ConfigStore.load(tempDir.resolve("control.json"));
		assertFalse(result.recovered());
		assertNull(result.message());
		ControlConfig config = result.config();
		assertEquals(ControlConfig.CURRENT_VERSION, config.configVersion);
		assertEquals("key.keyboard.f10", config.controlHotkey);
		assertEquals("key.keyboard.i", config.inputScopeHotkey);
		assertFalse(config.inputScopeEnabled, "Input Scope must be disabled by default");
		assertTrue(config.inspectorEnabled);
		assertTrue(config.quickActionsEnabled);
		assertTrue(config.packXrayEnabled);
		assertFalse(config.performanceLabEnabled, "Performance Lab must be opt-in");
		assertTrue(config.changeReceiptEnabled);
		assertTrue(config.soundInspectorEnabled);
		assertEquals("blue", config.accentColor);
		assertFalse(config.reducedMotion);
		assertTrue(config.favoriteTools.isEmpty(), "favorites start empty");
		assertTrue(config.sidebarShortcuts.isEmpty(), "sidebar shortcuts are opt-in");
		assertFalse(result.migrated());
	}

	@Test
	void saveAndLoadRoundTrip() {
		Path file = tempDir.resolve("nested").resolve("control.json");
		ControlConfig config = new ControlConfig();
		config.controlHotkey = "key.keyboard.k";
		config.inputScopeHotkey = "key.mouse.left";
		config.inputScopeEnabled = true;
		config.inspectorEnabled = false;
		config.favoriteTools.add("inspector");
		config.sidebarShortcuts.add("sound_inspector");
		assertTrue(ConfigStore.save(file, config));

		ConfigStore.LoadResult result = ConfigStore.load(file);
		assertFalse(result.recovered());
		assertNull(result.message());
		assertEquals("key.keyboard.k", result.config().controlHotkey);
		assertEquals("key.mouse.left", result.config().inputScopeHotkey);
		assertTrue(result.config().inputScopeEnabled);
		assertFalse(result.config().inspectorEnabled);
		assertEquals(java.util.List.of("inspector"), result.config().favoriteTools);
		assertEquals(java.util.List.of("sound_inspector"), result.config().sidebarShortcuts);
		assertFalse(Files.exists(tempDir.resolve("nested").resolve("control.json.tmp")), "temporary file must be moved into place");
	}

	@Test
	void malformedFileRecoversAndBacksUp() throws Exception {
		Path file = tempDir.resolve("control.json");
		Files.writeString(file, "{ not valid json", StandardCharsets.UTF_8);

		ConfigStore.LoadResult result = ConfigStore.load(file);
		assertTrue(result.recovered());
		assertNotNull(result.message());
		assertTrue(result.message().contains("control.json.corrupt"));
		assertEquals("key.keyboard.f10", result.config().controlHotkey);
		Path backup = tempDir.resolve("control.json.corrupt");
		assertTrue(Files.exists(backup));
		assertEquals("{ not valid json", Files.readString(backup, StandardCharsets.UTF_8));
	}

	@Test
	void emptyFileRecovers() throws Exception {
		Path file = tempDir.resolve("control.json");
		Files.writeString(file, "   ", StandardCharsets.UTF_8);
		ConfigStore.LoadResult result = ConfigStore.load(file);
		assertTrue(result.recovered());
		assertFalse(result.config().inputScopeEnabled);
	}

	@Test
	void futureConfigVersionRecoversToDefaults() throws Exception {
		Path file = tempDir.resolve("control.json");
		Files.writeString(file, "{\"configVersion\": 99, \"controlHotkey\": \"key.keyboard.k\"}", StandardCharsets.UTF_8);
		ConfigStore.LoadResult result = ConfigStore.load(file);
		assertTrue(result.recovered());
		assertNotNull(result.message());
		assertTrue(result.message().contains("newer"));
		assertEquals("key.keyboard.f10", result.config().controlHotkey);
		assertTrue(Files.exists(tempDir.resolve("control.json.corrupt")));
	}

	@Test
	void invalidHotkeysAreReplacedWithDefaults() throws Exception {
		Path file = tempDir.resolve("control.json");
		FileWriteHelper.write(file, "{\"configVersion\": 1, \"controlHotkey\": \"not a key\", \"inputScopeHotkey\": \"key.keyboard.unknown\"}");
		ConfigStore.LoadResult result = ConfigStore.load(file);
		assertFalse(result.recovered());
		assertNotNull(result.message());
		assertEquals("key.keyboard.f10", result.config().controlHotkey);
		assertEquals("key.keyboard.i", result.config().inputScopeHotkey);
		assertTrue(result.config().inputScopeEnabled == false);
	}

	@Test
	void missingFieldsGetDefaults() throws Exception {
		Path file = tempDir.resolve("control.json");
		Files.writeString(file, "{}", StandardCharsets.UTF_8);
		ConfigStore.LoadResult result = ConfigStore.load(file);
		assertFalse(result.recovered());
		ControlConfig config = result.config();
		assertEquals(ControlConfig.CURRENT_VERSION, config.configVersion);
		assertEquals(ControlConfig.DEFAULT_CONTROL_HOTKEY, config.controlHotkey);
		assertFalse(config.inputScopeEnabled);
		assertTrue(config.packXrayEnabled);
		assertFalse(config.performanceLabEnabled);
		assertTrue(config.soundInspectorEnabled);
		assertEquals("blue", config.accentColor);
		assertTrue(config.favoriteTools.isEmpty());
		assertTrue(config.sidebarShortcuts.isEmpty());
	}

	@Test
	void invalidAccentIsReplacedWithDefault() throws Exception {
		Path file = tempDir.resolve("control.json");
		Files.writeString(file, "{\"configVersion\": 1, \"accentColor\": \"not-a-color\", \"controlHotkey\": \"key.keyboard.k\"}", StandardCharsets.UTF_8);
		ConfigStore.LoadResult result = ConfigStore.load(file);
		assertFalse(result.recovered());
		assertEquals("blue", result.config().accentColor);
		assertEquals("key.keyboard.k", result.config().controlHotkey, "existing saved user bindings must be preserved");
		assertEquals("Invalid config values were replaced with defaults.", result.message());
	}

	@Test
	void oversizedConfigRecoversToDefaultsAndBacksUp() throws Exception {
		Path file = tempDir.resolve("control.json");
		String prefix = "{\"configVersion\":1,\"controlHotkey\":\"key.keyboard.k\"}";
		Files.writeString(file, prefix + " ".repeat(300 * 1024), StandardCharsets.UTF_8);
		ConfigStore.LoadResult result = ConfigStore.load(file);
		assertTrue(result.recovered());
		assertNotNull(result.message());
		assertTrue(result.message().contains("too large"));
		assertEquals("key.keyboard.f10", result.config().controlHotkey);
		assertTrue(Files.exists(tempDir.resolve("control.json.corrupt")));
	}

	@Test
	void veryLargeConfigSkipsUnboundedBackupCopy() throws Exception {
		Path file = tempDir.resolve("control.json");
		Files.writeString(file, "{\"configVersion\":1}" + " ".repeat(1024 * 1024 + 64), StandardCharsets.UTF_8);
		ConfigStore.LoadResult result = ConfigStore.load(file);
		assertTrue(result.recovered());
		assertNotNull(result.message());
		assertTrue(result.message().contains("Backup skipped"));
		assertEquals("key.keyboard.f10", result.config().controlHotkey);
		assertFalse(Files.exists(tempDir.resolve("control.json.corrupt")), "a multi-megabyte config must not be copied as backup");
	}

	@Test
	void legacyConfigKeepsSavedBindingAndGetsNewDefaults() throws Exception {
		Path file = tempDir.resolve("control.json");
		Files.writeString(file, "{\"configVersion\": 1, \"controlHotkey\": \"key.keyboard.h\", \"inputScopeHotkey\": \"key.keyboard.i\"}", StandardCharsets.UTF_8);
		ConfigStore.LoadResult result = ConfigStore.load(file);
		assertFalse(result.recovered());
		assertEquals("key.keyboard.h", result.config().controlHotkey);
		assertTrue(result.config().packXrayEnabled);
		assertFalse(result.config().performanceLabEnabled);
		assertTrue(result.config().changeReceiptEnabled);
		assertEquals(ControlConfig.CURRENT_VERSION, result.config().configVersion);
		assertTrue(result.migrated());
		assertTrue(result.config().soundInspectorEnabled, "version 1 configs migrate to Sound Inspector enabled");
		assertEquals("blue", result.config().accentColor);
		assertFalse(result.config().reducedMotion);
	}

	@Test
	void versionTwoConfigKeepsSoundInspectorDisabled() throws Exception {
		Path file = tempDir.resolve("control.json");
		Files.writeString(file, "{\"configVersion\": 2, \"soundInspectorEnabled\": false, \"inspectorEnabled\": false}", StandardCharsets.UTF_8);
		ConfigStore.LoadResult result = ConfigStore.load(file);
		assertFalse(result.recovered());
		assertNull(result.message());
		assertEquals(ControlConfig.CURRENT_VERSION, result.config().configVersion);
		assertTrue(result.migrated());
		assertFalse(result.config().soundInspectorEnabled);
		assertFalse(result.config().inspectorEnabled, "version 2 module settings must be preserved");
		assertTrue(result.config().favoriteTools.isEmpty());
		assertTrue(result.config().sidebarShortcuts.isEmpty());
	}

	@Test
	void invalidNavigationToolsAreSanitized() throws Exception {
		Path file = tempDir.resolve("control.json");
		Files.writeString(file, "{\"configVersion\": 3, \"favoriteTools\": [\"inspector\", \"bogus\", \"inspector\", \"MODULES\"], "
				+ "\"sidebarShortcuts\": [\"sound_inspector\", \"unknown\", \"pack_xray\", \"quick_actions\", \"modules\", \"inspector\"]}",
				StandardCharsets.UTF_8);
		ConfigStore.LoadResult result = ConfigStore.load(file);
		assertFalse(result.recovered());
		assertEquals("Invalid config values were replaced with defaults.", result.message());
		assertFalse(result.migrated());
		assertEquals(java.util.List.of("inspector", "modules"), result.config().favoriteTools);
		assertEquals(java.util.List.of("sound_inspector", "pack_xray", "quick_actions", "modules"),
				result.config().sidebarShortcuts);
	}

	@Test
	void nullNavigationListsBecomeEmpty() throws Exception {
		Path file = tempDir.resolve("control.json");
		Files.writeString(file, "{\"configVersion\": 3, \"favoriteTools\": null, \"sidebarShortcuts\": null}", StandardCharsets.UTF_8);
		ConfigStore.LoadResult result = ConfigStore.load(file);
		assertFalse(result.recovered());
		assertTrue(result.config().favoriteTools.isEmpty());
		assertTrue(result.config().sidebarShortcuts.isEmpty());
	}

	@Test
	void versionOneConfigMigratesSoundInspectorEnabledWithoutRecoveryMessage() throws Exception {
		Path file = tempDir.resolve("control.json");
		Files.writeString(file, "{\"configVersion\": 1, \"soundInspectorEnabled\": false, \"controlHotkey\": \"key.keyboard.k\"}", StandardCharsets.UTF_8);
		ConfigStore.LoadResult result = ConfigStore.load(file);
		assertFalse(result.recovered());
		assertNull(result.message());
		assertEquals(ControlConfig.CURRENT_VERSION, result.config().configVersion);
		assertTrue(result.migrated());
		assertTrue(result.config().soundInspectorEnabled);
		assertEquals("key.keyboard.k", result.config().controlHotkey);
	}

	private static final class FileWriteHelper {
		static void write(Path path, String text) throws Exception {
			Files.writeString(path, text, StandardCharsets.UTF_8);
		}
	}
}
