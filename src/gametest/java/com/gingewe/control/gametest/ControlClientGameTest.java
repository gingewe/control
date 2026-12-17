package com.gingewe.control.gametest;

import com.gingewe.control.client.ControlClient;
import com.gingewe.control.client.ControlHomeScreen;
import com.gingewe.control.client.EnvironmentInfo;
import com.gingewe.control.client.PackXrayService;
import com.gingewe.control.client.PackXrayTextureCache;
import com.gingewe.control.client.PerformanceLabService;
import com.gingewe.control.client.HotkeyKind;
import com.gingewe.control.client.KeybindCollector;
import com.gingewe.control.client.KeybindOriginResolver;
import com.gingewe.control.client.ModMenuIntegration;
import com.gingewe.control.client.ScreenInspector;
import com.gingewe.control.client.SoundInspectorService;
import com.gingewe.control.sound.SoundResolver;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.gingewe.control.client.TextEntryGuard;
import com.gingewe.control.config.ConfigStore;
import com.gingewe.control.config.ControlConfig;
import com.gingewe.control.health.ModHealthReport;
import com.gingewe.control.input.InputScopeService;
import com.gingewe.control.input.InputStage;
import com.gingewe.control.input.InputTrace;
import com.gingewe.control.input.RouteStep;
import com.gingewe.control.input.SupportedKey;
import com.gingewe.control.inspector.KeybindConflict;
import com.gingewe.control.inspector.KeybindEntry;
import com.gingewe.control.inspector.KeybindInspector;
import com.gingewe.control.module.ControlModule;
import com.gingewe.control.navigation.ControlPage;
import com.gingewe.control.perf.BenchmarkComparison;
import com.gingewe.control.perf.FrameHistory;
import com.gingewe.control.perf.FrameStats;
import com.gingewe.control.receipt.ReceiptDiff;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.ChatOptionsScreen;
import net.minecraft.client.gui.screens.options.MouseSettingsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.packs.resources.Resource;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Automated in-game integration test for Control, run by Fabric Client GameTest
 * ({@code ./gradlew runClientGameTest}). Uses only the isolated flat test world;
 * never touches the user's normal Minecraft installation or worlds.
 */
@SuppressWarnings("UnstableApiUsage")
public final class ControlClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("ControlGameTest");
	private static final String OVERRIDE_PACK_DIR = "control-test-override";
	private static final String OVERRIDE_PACK_TITLE = "Control GameTest override pack";

	private static final int KEY_SPACE = GLFW.GLFW_KEY_SPACE;
	private static final int KEY_E = GLFW.GLFW_KEY_E;
	private static final int KEY_I = GLFW.GLFW_KEY_I;
	private static final int KEY_K = GLFW.GLFW_KEY_K;
	private static final int KEY_H = GLFW.GLFW_KEY_H;
	private static final int KEY_F10 = GLFW.GLFW_KEY_F10;
	private static final int KEY_T = GLFW.GLFW_KEY_T;
	private static final int KEY_W = GLFW.GLFW_KEY_W;
	private static final int KEY_ESCAPE = GLFW.GLFW_KEY_ESCAPE;
	private static final int KEY_TAB = GLFW.GLFW_KEY_TAB;
	private static final int KEY_ENTER = GLFW.GLFW_KEY_ENTER;
	private static final int KEY_UP = GLFW.GLFW_KEY_UP;
	private static final int KEY_DOWN = GLFW.GLFW_KEY_DOWN;
	private static final int KEY_LEFT = GLFW.GLFW_KEY_LEFT;
	private static final int KEY_RIGHT = GLFW.GLFW_KEY_RIGHT;
	private static final int KEY_BACKSPACE = GLFW.GLFW_KEY_BACKSPACE;

	@Override
	public void runTest(ClientGameTestContext context) {
		LOGGER.info("Control client game test starting");
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getClientWorld().waitForChunksRender();
			runFirstWorldChecks(context);
		}
		runTitleScreenChecks(context);
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getClientWorld().waitForChunksRender();
			runReconnectChecks(context);
		}
		LOGGER.info("Control client game test finished");
	}

	private void runFirstWorldChecks(ClientGameTestContext context) {
		context.getInput().setCursorPos(200, 120);
		context.waitTicks(3);

		Minecraft client = context.computeOnClient(c -> c);
		check("world loaded with player and level", client.player != null && client.level != null);

		ControlClient control = ControlClient.get();
		check("Control client initialized", control != null);
		ControlConfig config = control.config();
		InputScopeService scope = control.inputScope();
		check("default config: Input Scope disabled", !config.inputScopeEnabled && !control.inputScopeModule().isEnabled());
		check("default config: Inspector enabled", config.inspectorEnabled && control.inspectorModule().isEnabled());
		check("default config: Quick Actions enabled", config.quickActionsEnabled && control.quickActionsModule().isEnabled());
		check("default config: Pack X-Ray enabled", config.packXrayEnabled && control.packXrayModule().isEnabled());
		check("default config: Performance Lab opt-in disabled", !config.performanceLabEnabled && !control.performanceLabModule().isEnabled() && !control.performanceLab().isActive());
		check("default config: Change Receipt enabled", config.changeReceiptEnabled && control.changeReceiptModule().isEnabled());
		check("default config: Sound Inspector enabled", config.soundInspectorEnabled && control.soundInspectorModule().isEnabled());
		check("default accent and motion settings", "blue".equals(config.accentColor) && !config.reducedMotion);
		check("Input Scope inactive by default", !scope.isActive() && !scope.isArmed() && !scope.isVisible());
		List<String> controlMappings = new ArrayList<>();
		for (KeyMapping mapping : client.options.keyMappings) {
			if (mapping.getName().startsWith("key.control.")) {
				controlMappings.add(mapping.getName() + "=" + mapping.saveString());
			}
		}
		LOGGER.info("Control key mappings: {} config controlHotkey={} inputScopeHotkey={}",
				controlMappings, config.controlHotkey, config.inputScopeHotkey);
		check("Control hotkeys are registered in vanilla key mappings",
				hasKeyMapping(client, "key.control.open_menu", "key.keyboard.f10")
						&& hasKeyMapping(client, "key.control.arm_input_scope", "key.keyboard.i"));

		checkUnchangedInputBehavior(context);
		checkOptionalMods(context, control);
		checkHotwireCompatibility(context, control);
		checkPackXrayPrototype(context);
		String overridePackId = enableCustomOverridePack(context);
		try {
			checkCustomOverrideBackend(context, overridePackId);
			checkCustomOverrideNonPngRejected(context);
			checkSoundOverride(context, overridePackId);
			checkPackXrayUi(context, overridePackId);
		} finally {
			disableCustomOverridePack(context, overridePackId);
		}
		checkCustomOverrideRemoved(context);

		context.getInput().pressKey(KEY_I);
		context.waitTicks(2);
		check("disabled Input Scope ignores the arm hotkey", !scope.isArmed() && !scope.isVisible());
		context.getInput().holdKey(KEY_SPACE);
		context.waitTicks(2);
		context.getInput().releaseKey(KEY_SPACE);
		context.waitTicks(2);
		check("disabled Input Scope records no trace", scope.lastTrace() == null && !scope.isVisible());

		checkControlHomeAndNavigation(context, control);
		checkInspector(context, control);
		checkSoundInspector(context, control);
		checkQuickActions(context, control);
		checkSettingsAndAbout(context, control);
		checkPerformanceAndReceipt(context, control);
		captureLayoutVariants(context);
		checkResponsiveComparisonAndScroll(context, control);
		checkInputScopeInWorld(context, control);
		checkResourceReload(context, control);
		checkOnDiskConfig(context, control, true);
	}

	private void checkUnchangedInputBehavior(ClientGameTestContext context) {
		double startX = context.computeOnClient(c -> c.player.getX());
		double startZ = context.computeOnClient(c -> c.player.getZ());
		context.getInput().holdKey(KEY_W);
		context.waitTicks(10);
		context.getInput().releaseKey(KEY_W);
		context.waitTicks(2);
		double moved = context.computeOnClient(c -> Math.hypot(c.player.getX() - startX, c.player.getZ() - startZ));
		check("movement input still moves the player", moved > 0.05);

		double groundY = context.computeOnClient(c -> c.player.getY());
		context.getInput().holdKey(KEY_SPACE);
		double maxY = groundY;
		for (int i = 0; i < 6; i++) {
			context.waitTick();
			double y = context.computeOnClient(c -> c.player.getY());
			if (y > maxY) {
				maxY = y;
			}
		}
		context.getInput().releaseKey(KEY_SPACE);
		context.waitTicks(20);
		check("jump input still makes the player jump", maxY > groundY + 0.05);
	}

	private void checkOptionalMods(ClientGameTestContext context, ControlClient control) {
		List<String> loaded = new ArrayList<>();
		for (String id : List.of("sodium", "iris", "immediatelyfast", "modmenu", "hotwire")) {
			FabricLoader.getInstance().getModContainer(id)
					.ifPresent(container -> loaded.add(id + " " + container.getMetadata().getVersion().getFriendlyString()));
		}
		LOGGER.info("Optional compatibility mods loaded in this run: {}", loaded);
		boolean modMenuLoaded = FabricLoader.getInstance().isModLoaded("modmenu");
		boolean irisLoaded = FabricLoader.getInstance().isModLoaded("iris");
		check("Mod Menu integration availability matches the loaded mod list", ModMenuIntegration.available() == modMenuLoaded);
		if (modMenuLoaded) {
			List<ModMenuIntegration.ConfigurableMod> configurable = context.computeOnClient(c -> ModMenuIntegration.configurableMods());
			LOGGER.info("Mod Menu configurable mods: {}", configurable);
			check("Mod Menu configurable mod list is non-empty", configurable != null && !configurable.isEmpty());
			if (irisLoaded) {
				check("Mod Menu configurable mod list includes Iris",
						configurable.stream().anyMatch(mod -> "iris".equals(mod.id())));
			}
			boolean modsScreen = context.computeOnClient(c -> ModMenuIntegration.createModsScreen(new OptionsScreen(null, c.options)) != null);
			check("Mod Menu reflection bridge creates the Mods screen", modsScreen);
			check("Mod Menu reflection bridge rejects an unknown mod id",
					context.computeOnClient(c -> ModMenuIntegration.hasConfigScreenSafe("control_not_installed")) == false);
			for (ModMenuIntegration.ConfigurableMod mod : configurable) {
				check("Mod Menu config screen exists for " + mod.id(), ModMenuIntegration.hasConfigScreenSafe(mod.id()));
			}
		} else {
			check("Mod Menu configurable list is empty without Mod Menu",
					context.computeOnClient(c -> ModMenuIntegration.configurableMods().isEmpty()));
			check("Mod Menu reflection bridge stays inactive without Mod Menu",
					context.computeOnClient(c -> ModMenuIntegration.createModsScreen(new OptionsScreen(null, c.options)) == null));
		}
		checkModMenuNavigation(context, control, modMenuLoaded, irisLoaded);
	}

	private void checkModMenuNavigation(ClientGameTestContext context, ControlClient control, boolean modMenuLoaded, boolean irisLoaded) {
		if (!modMenuLoaded) {
			boolean opened = context.computeOnClient(c -> ControlClient.get().openModConfig("iris", c.screen));
			check("openModConfig fails cleanly without Mod Menu", !opened);
			String feedback = control.currentFeedback();
			check("openModConfig without Mod Menu reports feedback",
					feedback != null && feedback.contains("Mod Menu is not installed"));
			context.runOnClient(c -> ControlClient.get().clearFeedback());
			return;
		}
		openHome(context, ControlPage.QUICK_ACTIONS);
		boolean ran = context.computeOnClient(c -> ControlClient.get().actions().run("integration.modmenu.open"));
		check("Quick Actions Mod Menu action runs", ran);
		context.waitFor(c -> c.screen != null && !(c.screen instanceof ControlHomeScreen), 300);
		Screen modsScreen = screen(context);
		LOGGER.info("Mod Menu screen opened: {}", modsScreen == null ? "null" : modsScreen.getClass().getName());
		check("Quick Action opens Mod Menu screen",
				modsScreen != null && "com.terraformersmc.modmenu.gui.ModsScreen".equals(modsScreen.getClass().getName()));
		context.waitTicks(2);
		screenshot(context, "06b-mod-menu-screen");
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen instanceof ControlHomeScreen, 300);
		check("Esc returns from Mod Menu to Control Home", screen(context) instanceof ControlHomeScreen);
		if (irisLoaded) {
			context.getInput().typeChars("iris");
			context.waitTicks(2);
			checkEquals("Quick Actions search accepts iris", "iris", searchBoxValue(context));
			List<?> results = listField(screen(context), "paletteResults");
			check("Quick Actions search finds Iris config action", paletteContains(results, "Open config: Iris", "Installed mods"));
			int irisIndex = paletteIndexOf(results, "Open config: Iris", "Installed mods");
			int selectedIndex = (int) field(screen(context), "selectedIndex");
			for (int i = selectedIndex; i < irisIndex; i++) {
				context.getInput().pressKey(KEY_DOWN);
				context.waitTicks(1);
			}
			context.getInput().pressKey(KEY_ENTER);
			context.waitFor(c -> c.screen != null && !(c.screen instanceof ControlHomeScreen), 400);
			Screen irisScreen = screen(context);
			LOGGER.info("Iris config screen opened: {}", irisScreen == null ? "null" : irisScreen.getClass().getName());
			check("Quick Action opens Iris config screen",
					irisScreen != null && !(irisScreen instanceof ControlHomeScreen));
			context.waitTicks(2);
			screenshot(context, "06c-iris-config-screen");
			context.getInput().pressKey(KEY_ESCAPE);
			context.waitFor(c -> c.screen instanceof ControlHomeScreen, 400);
			check("Esc returns from Iris config to Control Home", screen(context) instanceof ControlHomeScreen);
		} else {
			boolean opened = context.computeOnClient(c -> ControlClient.get().openModConfig("iris", c.screen));
			check("openModConfig fails cleanly when Iris is not installed", !opened);
			String feedback = control.currentFeedback();
			check("openModConfig without a config screen reports feedback",
					feedback != null && feedback.contains("No config screen"));
			context.runOnClient(c -> ControlClient.get().clearFeedback());
		}
		boolean missingOpened = context.computeOnClient(c -> ControlClient.get().openModConfig("control_not_installed", c.screen));
		check("openModConfig rejects an unknown mod id", !missingOpened);
		check("unknown mod config reports feedback", control.currentFeedback() != null
				&& control.currentFeedback().contains("No config screen"));
		context.runOnClient(c -> ControlClient.get().clearFeedback());
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null, 300);
	}

	private void checkHotwireCompatibility(ClientGameTestContext context, ControlClient control) {
		boolean hotwireLoaded = FabricLoader.getInstance().isModLoaded("hotwire");
		List<KeybindEntry> entries = context.computeOnClient(KeybindCollector::collect);
		List<KeybindEntry> hotwireEntries = entries.stream()
				.filter(entry -> entry.translationKey().startsWith("key.hotwire."))
				.toList();
		LOGGER.info("Hotwire loaded={} entries={} origin={}", hotwireLoaded,
				hotwireEntries.stream().map(entry -> entry.name() + "=" + entry.boundKeyName() + " origin=" + entry.originOrUnknown()).toList(),
				KeybindOriginResolver.resolve("key.hotwire.open", "minecraft"));
		KeybindEntry fakeControlH = new KeybindEntry("Open Control", "Control", "control:misc", "key.keyboard.h", "H",
				"key.control.open_menu", "Control (control 0.2.1-alpha)");
		KeybindEntry fakeControlF10 = new KeybindEntry("Open Control", "Control", "control:misc", "key.keyboard.f10", "F10",
				"key.control.open_menu", "Control (control 0.2.1-alpha)");
		KeybindEntry fakeHotwireH = new KeybindEntry("Hotwire", "Hotwire", "hotwire:main", "key.keyboard.h", "H",
				"key.hotwire.open", "Hotwire (hotwire 0.9.8.1-beta.2+mc1.21.1-1.21.11)");
		var syntheticH = KeybindInspector.analyze(List.of(fakeControlH, fakeHotwireH));
		check("Inspector confirms a Control H and Hotwire H overlap", syntheticH.confirmed().size() == 1
				&& syntheticH.confirmed().get(0).entries().stream().anyMatch(entry -> entry.originOrUnknown().contains("Control"))
				&& syntheticH.confirmed().get(0).entries().stream().anyMatch(entry -> entry.originOrUnknown().contains("Hotwire")));
		check("Inspector reports no overlap for Control F10 and Hotwire H",
				KeybindInspector.analyze(List.of(fakeControlF10, fakeHotwireH)).confirmed().isEmpty());
		check("Control F10 does not overlap a confirmed Hotwire default binding",
				context.computeOnClient(c -> KeybindInspector.analyze(KeybindCollector.collect(c))).confirmed().stream()
						.noneMatch(conflict -> conflict.entries().stream().anyMatch(entry ->
								"key.control.open_menu".equals(entry.translationKey())
										&& conflict.entries().stream().anyMatch(other ->
												other.translationKey().startsWith("key.hotwire.")))));
		if (!hotwireLoaded) {
			check("key.hotwire.* is not mislabeled as a vanilla keybind without Hotwire",
					"Unknown".equals(KeybindOriginResolver.resolve("key.hotwire.open", "minecraft")));
			return;
		}
		check("Hotwire keybinds appear in the Inspector dataset", !hotwireEntries.isEmpty());
		check("Hotwire keybind origins resolve to Hotwire metadata", hotwireEntries.stream()
				.anyMatch(entry -> entry.originOrUnknown().contains("Hotwire")));
		check("key.hotwire.* resolves to Hotwire by metadata",
				KeybindOriginResolver.resolve("key.hotwire.open", "minecraft").contains("Hotwire"));
		List<KeybindEntry> boundHotwire = hotwireEntries.stream().filter(entry -> !entry.unbound()).toList();
		LOGGER.info("Bound Hotwire keybinds: {}", boundHotwire.stream()
				.map(entry -> entry.name() + " [" + entry.categoryId() + "]=" + entry.boundKeyName()).toList());
		if (!boundHotwire.isEmpty()) {
			KeybindEntry target = boundHotwire.get(0);
			String original = control.controlKeyMapping().saveString();
			context.runOnClient(c -> {
				control.controlKeyMapping().setKey(InputConstants.getKey(target.boundKeyName()));
				KeyMapping.resetMapping();
			});
			try {
				var report = context.computeOnClient(c -> KeybindInspector.analyze(KeybindCollector.collect(c)));
				check("Inspector finds a controlled conflict with Hotwire when Control uses " + target.boundKeyDisplay(),
						report.confirmed().stream().anyMatch(conflict -> conflict.boundKeyName().equals(target.boundKeyName())
								&& conflict.entries().stream().anyMatch(entry -> entry.translationKey().equals(target.translationKey()))
								&& conflict.entries().stream().anyMatch(entry -> entry.translationKey().equals("key.control.open_menu"))));
			} finally {
				context.runOnClient(c -> {
					control.controlKeyMapping().setKey(InputConstants.getKey(original));
					KeyMapping.resetMapping();
				});
			}
			check("Control binding restored after Hotwire conflict test",
					original.equals(control.controlKeyMapping().saveString()));
		}
	}

	private String enableCustomOverridePack(ClientGameTestContext context) {
		Path packDir = context.computeOnClient(c -> c.getResourcePackDirectory()).resolve(OVERRIDE_PACK_DIR);
		byte[] overridePng = fourColorPng();
		try {
			Files.createDirectories(packDir.resolve("assets/minecraft/blockstates"));
			Files.createDirectories(packDir.resolve("assets/minecraft/models/block"));
			Files.createDirectories(packDir.resolve("assets/minecraft/textures/block"));
			String format = String.valueOf(SharedConstants.RESOURCE_PACK_FORMAT_MAJOR);
			String meta = "{\"pack\":{\"pack_format\":" + format + ",\"min_format\":" + format
					+ ",\"max_format\":" + format + ",\"description\":\"" + OVERRIDE_PACK_TITLE + "\"}}";
			Files.writeString(packDir.resolve("pack.mcmeta"), meta, StandardCharsets.UTF_8);
			String blockstate = "{\"variants\":{\"\":{\"model\":\"minecraft:block/%s\"}}}";
			Files.writeString(packDir.resolve("assets/minecraft/blockstates/stone.json"),
					blockstate.formatted("stone"), StandardCharsets.UTF_8);
			Files.writeString(packDir.resolve("assets/minecraft/blockstates/grass_block.json"),
					blockstate.formatted("grass_block"), StandardCharsets.UTF_8);
			String model = "{\"parent\":\"minecraft:block/cube_all\",\"textures\":{\"all\":\"minecraft:block/control_override\"}}";
			Files.writeString(packDir.resolve("assets/minecraft/models/block/stone.json"), model, StandardCharsets.UTF_8);
			Files.writeString(packDir.resolve("assets/minecraft/models/block/grass_block.json"), model, StandardCharsets.UTF_8);
			Files.write(packDir.resolve("assets/minecraft/textures/block/control_override.png"), overridePng);
			Files.createDirectories(packDir.resolve("assets/control_test/blockstates"));
			Files.createDirectories(packDir.resolve("assets/control_test/models/block"));
			Files.createDirectories(packDir.resolve("assets/control_test/textures/block"));
			Files.writeString(packDir.resolve("assets/control_test/blockstates/bad_fixture.json"),
					"{\"variants\":{\"\":{\"model\":\"control_test:block/bad_fixture\"}}}", StandardCharsets.UTF_8);
			Files.writeString(packDir.resolve("assets/control_test/models/block/bad_fixture.json"),
					"{\"parent\":\"minecraft:block/cube_all\",\"textures\":{\"all\":\"control_test:block/bad_texture\"}}",
					StandardCharsets.UTF_8);
			Files.write(packDir.resolve("assets/control_test/textures/block/bad_texture.png"),
					"this is not a PNG file".getBytes(StandardCharsets.UTF_8));
			Files.createDirectories(packDir.resolve("assets/control_test/sounds/test"));
			String customSounds = "{\"test.sound\":{\"subtitle\":\"subtitles.control_test.test_sound\",\"sounds\":["
					+ "{\"name\":\"control_test:test/sample\",\"volume\":0.5,\"pitch\":1.25,\"weight\":2,\"stream\":true,\"preload\":false,\"attenuation_distance\":8},"
					+ "\"dig/stone1\","
					+ "{\"name\":\"minecraft:block.stone.break\",\"type\":\"event\",\"volume\":0.75}]}}";
			Files.writeString(packDir.resolve("assets/control_test/sounds.json"), customSounds, StandardCharsets.UTF_8);
			Files.write(packDir.resolve("assets/control_test/sounds/test/sample.ogg"),
					"declaration fixture, not decodable audio".getBytes(StandardCharsets.UTF_8));
			String overrideSounds = "{\"block.stone.break\":{\"replace\":true,\"subtitle\":\"subtitles.block.generic.break\","
					+ "\"sounds\":[{\"name\":\"control_test:test/sample\",\"volume\":0.5,\"pitch\":1.0}]}}";
			Files.writeString(packDir.resolve("assets/minecraft/sounds.json"), overrideSounds, StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new AssertionError("Could not write the isolated test resource pack", e);
		}
		int generationBefore = PackXrayService.cacheGeneration();
		String packId = context.computeOnClient(c -> {
			PackRepository repository = c.getResourcePackRepository();
			repository.reload();
			String found = repository.getAvailableIds().stream()
					.filter(id -> id.contains(OVERRIDE_PACK_DIR))
					.findFirst().orElse(null);
			if (found != null) {
				repository.addPack(found);
				c.options.updateResourcePacks(repository);
			}
			return found;
		});
		check("custom test resource pack is discovered by the repository", packId != null);
		if (packId == null) {
			throw new AssertionError("Custom resource pack was not found:" + packDir);
		}
		context.waitFor(c -> PackXrayService.cacheGeneration() > generationBefore && c.getOverlay() == null, 600);
		context.waitTicks(3);
		check("custom test resource pack is selected after reload",
				context.computeOnClient(c -> c.options.resourcePacks.contains(packId)));
		LOGGER.info("Custom override pack enabled: {}", packId);
		return packId;
	}

	private void disableCustomOverridePack(ClientGameTestContext context, String packId) {
		int generationBefore = PackXrayService.cacheGeneration();
		context.runOnClient(c -> {
			PackRepository repository = c.getResourcePackRepository();
			repository.removePack(packId);
			c.options.updateResourcePacks(repository);
		});
		context.waitFor(c -> PackXrayService.cacheGeneration() > generationBefore && c.getOverlay() == null, 600);
		context.waitTicks(3);
		LOGGER.info("Custom override pack disabled: {}", packId);
	}

	private void checkCustomOverrideBackend(ClientGameTestContext context, String packId) {
		PackXrayService.BlockReport stone = context.computeOnClient(c ->
				PackXrayService.inspectBlock(c, Identifier.fromNamespaceAndPath("minecraft", "stone")));
		LOGGER.info("Override stone blockstate candidates: {}", stone.blockstateCandidates());
		LOGGER.info("Override stone model candidates: {}", stone.modelCandidates());
		LOGGER.info("Override stone texture candidates: {}", stone.textureCandidates());
		check("override pack wins the stone blockstate stack", stone.blockstateCandidates().stream()
				.anyMatch(candidate -> candidate.winning() && candidate.packId().equals(packId)
						&& candidate.packName().equals(OVERRIDE_PACK_TITLE))
				&& stone.blockstateCandidates().stream().anyMatch(candidate -> "vanilla".equals(candidate.packId()) && !candidate.winning()));
		check("override pack wins the stone model candidate", stone.modelCandidates().stream()
				.anyMatch(candidate -> candidate.winning() && candidate.packId().equals(packId)
						&& candidate.packName().equals(OVERRIDE_PACK_TITLE))
				&& stone.modelCandidates().stream().anyMatch(candidate -> "vanilla".equals(candidate.packId()) && !candidate.winning()));
		check("override pack supplies the winning stone texture", stone.textureCandidates().values().stream()
				.flatMap(List::stream).anyMatch(candidate -> candidate.winning()
						&& candidate.packId().equals(packId)
						&& candidate.packName().equals(OVERRIDE_PACK_TITLE)
						&& "minecraft:textures/block/control_override.png".equals(candidate.resourcePath()))
				&& stone.textureCandidates().keySet().stream()
						.anyMatch(key -> key.equals("minecraft:textures/block/control_override.png")));
		check("override stone report resolves as supported", stone.registered() && stone.supported());
	}

	private void checkCustomOverrideNonPngRejected(ClientGameTestContext context) {
		PackXrayService.BlockReport fixture = context.computeOnClient(c ->
				PackXrayService.inspectBlock(c, Identifier.fromNamespaceAndPath("control_test", "bad_fixture")));
		check("non-PNG fixture report resolves its winning texture candidate",
				fixture.supported() && fixture.modelCandidates().stream().anyMatch(PackXrayService.ResourceCandidate::winning)
						&& fixture.textureCandidates().values().stream().flatMap(List::stream)
								.anyMatch(candidate -> candidate.winning()
										&& "control_test:textures/block/bad_texture.png".equals(candidate.resourcePath())));
		List<PackXrayService.ResourceCandidate> candidates = fixture.textureCandidates()
				.get("control_test:textures/block/bad_texture.png");
		PackXrayService.ResourceCandidate candidate = candidates == null ? null : candidates.stream()
				.filter(PackXrayService.ResourceCandidate::winning).findFirst().orElse(null);
		check("non-PNG fixture winning texture candidate exists", candidate != null);
		if (candidate == null) {
			return;
		}
		int cacheBefore = context.computeOnClient(c -> PackXrayTextureCache.size());
		PackXrayTextureCache.Preview first = context.computeOnClient(c -> PackXrayTextureCache.preview(c, candidate));
		check("non-PNG texture fixture is rejected before decode",
				!first.ok() && "Texture preview requires a PNG file.".equals(first.error()));
		check("non-PNG texture preview failure is not cached",
				context.computeOnClient(c -> PackXrayTextureCache.size()) == cacheBefore);
		PackXrayTextureCache.Preview second = context.computeOnClient(c -> PackXrayTextureCache.preview(c, candidate));
		check("non-PNG texture failure repeats without cache eviction",
				!second.ok() && "Texture preview requires a PNG file.".equals(second.error())
						&& context.computeOnClient(c -> PackXrayTextureCache.size()) == cacheBefore);
	}

	private void checkCustomOverrideRemoved(ClientGameTestContext context) {
		PackXrayService.BlockReport stone = context.computeOnClient(c ->
				PackXrayService.inspectBlock(c, Identifier.fromNamespaceAndPath("minecraft", "stone")));
		check("removing the override pack restores vanilla winners after reload",
				stone.modelCandidates().stream().anyMatch(candidate -> candidate.winning() && "vanilla".equals(candidate.packId()))
						&& stone.textureCandidates().values().stream().flatMap(List::stream)
								.noneMatch(candidate -> candidate.winning() && candidate.resourcePath().contains("control_override")));
		SoundInspectorService.InspectedEvent stoneSound = context.computeOnClient(c ->
				SoundInspectorService.inspect(c, Identifier.fromNamespaceAndPath("minecraft", "block.stone.break")));
		check("removing the override pack restores vanilla sound definitions",
				stoneSound.report().variants().size() == 4
						&& stoneSound.winningSoundsJsonCandidate() != null
						&& "vanilla".equals(stoneSound.winningSoundsJsonCandidate().packId()));
		check("removing the override pack removes its custom sound event",
				!context.computeOnClient(c -> SoundInspectorService.events(c)).contains("control_test:test.sound"));
		// Remove the temporary pack files after the reload completed.
		context.runOnClient(c -> {
			try {
				Path packDir = c.getResourcePackDirectory().resolve(OVERRIDE_PACK_DIR);
				if (Files.exists(packDir)) {
					try (var paths = Files.walk(packDir)) {
						paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
							try {
								Files.deleteIfExists(path);
							} catch (IOException ignored) {
								// Leftover test pack files are inside the isolated test directory only.
							}
						});
					}
				}
			} catch (IOException ignored) {
				// Leftover test pack files are inside the isolated test directory only.
			}
		});
	}

	private void checkPackXrayPrototype(ClientGameTestContext context) {
		PackXrayService.BlockReport stone = context.computeOnClient(c ->
				PackXrayService.inspectBlock(c, Identifier.fromNamespaceAndPath("minecraft", "stone")));
		LOGGER.info("Pack X-Ray prototype stone: model={} sources={}", stone.modelPath(), stone.modelCandidates());
		LOGGER.info("Pack X-Ray prototype stone textures: {}", stone.textureCandidates());
		check("Pack X-Ray resolves a registered vanilla block", stone.registered() && stone.supported());
		check("Pack X-Ray records blockstate candidates and model chain",
				!stone.blockstateCandidates().isEmpty() && !stone.modelChain().isEmpty() && !stone.textureRoles().isEmpty());
		check("Pack X-Ray treats a simple vanilla block honestly without notes", stone.notes().isEmpty());
		check("Pack X-Ray finds stone model candidates with one winning resource",
				!stone.modelCandidates().isEmpty()
						&& stone.modelCandidates().stream().filter(PackXrayService.ResourceCandidate::winning).count() == 1);
		check("Pack X-Ray finds referenced stone textures with winning resources",
				!stone.textureCandidates().isEmpty()
						&& stone.textureCandidates().values().stream().allMatch(candidates ->
								!candidates.isEmpty()
										&& candidates.stream().filter(PackXrayService.ResourceCandidate::winning).count() == 1));
		PackXrayService.BlockReport missingBlock = context.computeOnClient(c ->
				PackXrayService.inspectBlock(c, Identifier.fromNamespaceAndPath("minecraft", "control_missing_block")));
		check("Pack X-Ray returns an empty report for unknown blocks",
				!missingBlock.registered() && missingBlock.modelCandidates().isEmpty() && missingBlock.textureCandidates().isEmpty());
		check("Pack X-Ray reports missing resources as empty", context.computeOnClient(c ->
				PackXrayService.inspectResource(c, Identifier.fromNamespaceAndPath("minecraft", "textures/block/control_missing.png"))).isEmpty());

		PackXrayService.BlockReport fence = context.computeOnClient(c ->
				PackXrayService.inspectBlock(c, Identifier.fromNamespaceAndPath("minecraft", "oak_fence")));
		LOGGER.info("Pack X-Ray prototype oak_fence: model={} variant={} notes={} textures={}",
				fence.modelPath(), fence.variantKey(), fence.notes(), fence.textureCandidates().keySet());
		check("Pack X-Ray handles a multipart blockstate with an honest note", fence.registered()
				&& fence.notes().stream().anyMatch(note -> note.contains("Multipart"))
				&& !fence.blockstateCandidates().isEmpty() && !fence.modelCandidates().isEmpty());
		PackXrayService.BlockReport log = context.computeOnClient(c ->
				PackXrayService.inspectBlock(c, Identifier.fromNamespaceAndPath("minecraft", "oak_log")));
		LOGGER.info("Pack X-Ray prototype oak_log: model={} variant={} notes={} textures={}",
				log.modelPath(), log.variantKey(), log.notes(), log.textureCandidates().keySet());
		check("Pack X-Ray handles a multi-variant blockstate with an honest note", log.registered()
				&& log.notes().stream().anyMatch(note -> note.contains("variants"))
				&& !log.modelCandidates().isEmpty() && !log.textureRoles().isEmpty());
		check("Pack X-Ray bounds texture roles per block",
				fence.textureRoles().size() <= 4 && log.textureRoles().size() <= 4);
	}

	private void checkSoundInspector(ClientGameTestContext context, ControlClient control) {
		ControlHomeScreen sound = openHome(context, ControlPage.SOUND);
		List<?> events = listField(sound, "soundEvents");
		check("Sound Inspector lists loaded sound events", events.size() > 100);
		check("Sound Inspector lists vanilla block and UI events",
				events.contains("minecraft:block.stone.break") && events.contains("minecraft:ui.button.click"));
		check("Sound Inspector selects a default event", "minecraft:ui.button.click".equals(field(sound, "soundSelectedEvent")));
		List<?> mixerRows = listField(sound, "soundMixerRows");
		check("Sound Inspector mixer lists every vanilla channel", mixerRows.size() == SoundSource.values().length);
		if (!mixerRows.isEmpty()) {
			Object masterRow = mixerRows.get(0);
			check("Sound Inspector mixer row 0 is Master at 100%",
					"master".equals(paletteAccessor(masterRow, "sourceId"))
							&& SoundInspectorService.categoryLabel(SoundSource.MASTER).equals(paletteAccessor(masterRow, "label"))
							&& "100%".equals(paletteAccessor(masterRow, "valueText"))
							&& ((Number) paletteAccessor(masterRow, "effectivePercent")).intValue() == 100);
		}
		screenshot(context, "17-home-sound");

		context.getInput().typeChars("block.stone.break");
		context.waitTicks(2);
		ControlHomeScreen filtered = (ControlHomeScreen) screen(context);
		checkEquals("Sound Inspector search filters to the stone break event", 1, listField(filtered, "soundEvents").size());
		checkEquals("Sound Inspector selects the filtered event", "minecraft:block.stone.break", field(filtered, "soundSelectedEvent"));
		SoundInspectorService.InspectedEvent inspected = (SoundInspectorService.InspectedEvent) field(filtered, "soundReport");
		check("Sound Inspector resolves the vanilla stone break event",
				inspected != null && inspected.report().defined() && inspected.report().registered());
		if (inspected != null) {
			checkEquals("stone break subtitle key", "subtitles.block.generic.break", inspected.report().subtitleKey());
			checkEquals("stone break has four vanilla variants", 4, inspected.report().variants().size());
			check("stone break variants resolve vanilla sound files", inspected.variantResources().stream()
					.allMatch(entry -> entry.variant().file() && entry.candidates().stream()
							.anyMatch(candidate -> candidate.winning() && "vanilla".equals(candidate.packId()))));
			check("stone break sounds.json winner is vanilla", inspected.winningSoundsJsonCandidate() != null
					&& "vanilla".equals(inspected.winningSoundsJsonCandidate().packId()));
		}

		context.getInput().pressKey(KEY_TAB);
		context.waitTicks(1);
		context.getInput().pressKey(KEY_ENTER);
		context.waitTicks(2);
		ControlHomeScreen previewed = (ControlHomeScreen) screen(context);
		String previewStatus = String.valueOf(field(previewed, "soundPreviewStatus"));
		check("Sound Inspector preview reports a request for a loaded event", previewStatus.startsWith("Preview requested"));

		double originalMaster = context.computeOnClient(c -> c.options.getSoundSourceVolume(SoundSource.MASTER));
		int minusX = intField(previewed, "soundMixerRow0MinusX");
		int minusY = intField(previewed, "soundMixerRow0MinusY");
		clickAt(context, minusX + 6.5, minusY + 6.5);
		context.waitTicks(1);
		double lowered = context.computeOnClient(c -> c.options.getSoundSourceVolume(SoundSource.MASTER));
		double expectedLowered = Math.max(0.0, Math.round((originalMaster - 0.05) * 100.0) / 100.0);
		check("Mixer minus lowers Master by 5%", Math.abs(lowered - expectedLowered) < 1e-6);
		ControlHomeScreen loweredHome = (ControlHomeScreen) screen(context);
		Object loweredRow = listField(loweredHome, "soundMixerRows").get(0);
		check("Mixer row shows the lowered percentage",
				String.valueOf(paletteAccessor(loweredRow, "valueText")).equals(Math.round(lowered * 100.0) + "%"));
		Path optionsPath = context.computeOnClient(c -> c.gameDirectory.toPath().resolve("options.txt"));
		String optionsText = readTextFile(optionsPath);
		double savedMaster = optionsText.lines().filter(line -> line.startsWith("soundCategory_master:"))
				.map(line -> Double.parseDouble(line.substring("soundCategory_master:".length())))
				.findFirst().orElse(Double.NaN);
		check("Mixer change is saved to options.txt", Math.abs(savedMaster - lowered) < 1e-4);
		int plusX = intField(loweredHome, "soundMixerRow0PlusX");
		int plusY = intField(loweredHome, "soundMixerRow0PlusY");
		clickAt(context, plusX + 6.5, plusY + 6.5);
		context.waitTicks(1);
		double restored = context.computeOnClient(c -> c.options.getSoundSourceVolume(SoundSource.MASTER));
		check("Mixer plus restores Master", Math.abs(restored - originalMaster) < 1e-6);

		context.runOnClient(c -> ControlClient.get().clearFeedback());
		scrollHomeToFieldVisible(context, "soundDetailTop", 120, 120);
		screenshot(context, "17b-home-sound-detail");

		SoundInspectorService.PreviewResult missing = context.computeOnClient(c ->
				SoundInspectorService.preview(c, Identifier.fromNamespaceAndPath("control_test", "missing_sound")));
		check("Sound Inspector preview rejects an unknown event", !missing.started() && missing.message().contains("Preview unavailable"));
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);
	}

	private void checkSoundOverride(ClientGameTestContext context, String overridePackId) {
		List<String> events = context.computeOnClient(SoundInspectorService::events);
		check("override pack adds its sound event to the event list", events.contains("control_test:test.sound"));
		check("override pack keeps vanilla sound events in the event list", events.contains("minecraft:block.stone.break"));
		SoundInspectorService.InspectedEvent custom = context.computeOnClient(c ->
				SoundInspectorService.inspect(c, Identifier.fromNamespaceAndPath("control_test", "test.sound")));
		check("override sound event resolves from the custom pack", custom.report().defined() && !custom.report().registered());
		checkEquals("override sound event subtitle key", "subtitles.control_test.test_sound", custom.report().subtitleKey());
		checkEquals("override sound event has three variants", 3, custom.report().variants().size());
		if (custom.report().variants().size() == 3) {
			SoundResolver.Variant sample = custom.report().variants().get(0);
			check("override sample variant keeps declared fields", sample.file()
					&& "control_test:sounds/test/sample.ogg".equals(sample.resourcePath())
					&& sample.volume() == 0.5F && sample.pitch() == 1.25F && sample.weight() == 2
					&& sample.stream() && !sample.preload() && sample.attenuationDistance() == 8);
			check("override sample variant comes from the override pack layer",
					overridePackId.equals(sample.packId()) && OVERRIDE_PACK_TITLE.equals(sample.packName()));
			SoundResolver.Variant unqualified = custom.report().variants().get(1);
			check("unqualified override sound name resolves in the minecraft namespace",
					"minecraft:sounds/dig/stone1.ogg".equals(unqualified.resourcePath()));
			SoundResolver.Variant alias = custom.report().variants().get(2);
			check("override event reference variant is labeled as an event", alias.eventReference()
					&& "minecraft:block.stone.break".equals(alias.name()) && alias.resourcePath() == null);
			SoundInspectorService.VariantResources sampleResources = custom.variantResources().get(0);
			check("override sample file winner is the override pack", sampleResources.candidates().stream()
					.anyMatch(candidate -> candidate.winning() && overridePackId.equals(candidate.packId())
							&& OVERRIDE_PACK_TITLE.equals(candidate.packName())));
			SoundInspectorService.VariantResources vanillaResources = custom.variantResources().get(1);
			check("vanilla sound file candidate still resolves from vanilla", vanillaResources.candidates().stream()
					.anyMatch(candidate -> candidate.winning() && "vanilla".equals(candidate.packId())));
		}
		check("override sounds.json layer is listed for the custom event", custom.report().layers().stream()
				.anyMatch(layer -> overridePackId.equals(layer.packId()) && OVERRIDE_PACK_TITLE.equals(layer.packName())));
		check("override sounds.json winner is the override pack", custom.winningSoundsJsonCandidate() != null
				&& overridePackId.equals(custom.winningSoundsJsonCandidate().packId()));
		check("custom event is loaded by the real SoundManager", context.computeOnClient(c ->
				c.getSoundManager().getSoundEvent(Identifier.fromNamespaceAndPath("control_test", "test.sound")) != null));

		SoundInspectorService.InspectedEvent stone = context.computeOnClient(c ->
				SoundInspectorService.inspect(c, Identifier.fromNamespaceAndPath("minecraft", "block.stone.break")));
		check("override pack replaces the vanilla stone break definition", stone.report().defined()
				&& stone.report().variants().size() == 1
				&& "control_test:sounds/test/sample.ogg".equals(stone.report().variants().get(0).resourcePath()));
		check("replace layer is recorded with the override pack", stone.report().layers().stream()
				.anyMatch(layer -> layer.replace() && layer.replacedEarlier() && overridePackId.equals(layer.packId())));
		check("replace note is reported", stone.report().notes().stream()
				.anyMatch(note -> note.contains("replaces earlier definitions")));
		check("override pack wins the stone break sounds.json stack", stone.soundsJsonCandidates().stream()
				.anyMatch(candidate -> candidate.winning() && overridePackId.equals(candidate.packId()))
				&& stone.soundsJsonCandidates().stream().anyMatch(candidate -> !candidate.winning() && "vanilla".equals(candidate.packId())));
		check("replaced stone break variant winner is the override pack", stone.variantResources().stream()
				.flatMap(entry -> entry.candidates().stream())
				.anyMatch(candidate -> candidate.winning() && overridePackId.equals(candidate.packId())));

		ControlHomeScreen home = openHome(context, ControlPage.SOUND);
		context.getInput().typeChars("control_test:test.sound");
		context.waitTicks(2);
		ControlHomeScreen filtered = (ControlHomeScreen) screen(context);
		checkEquals("Sound Inspector finds the override event through search", "control_test:test.sound", field(filtered, "soundSelectedEvent"));
		scrollHomeToFieldVisible(context, "soundDetailTop", 120, 120);
		screenshot(context, "17c-home-sound-override");
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);
	}

	private void checkPackXrayUi(ClientGameTestContext context, String overridePackId) {
		context.runOnClient(c -> {
			if (c.player != null) {
				c.player.setXRot(90.0F);
			}
		});
		context.waitTicks(4);
		var targeted = context.computeOnClient(c -> PackXrayService.targetBlock(c));
		check("aiming down targets a visible block for Pack X-Ray UI", targeted != null);
		ControlHomeScreen xray = openHome(context, ControlPage.PACK_XRAY);
		Object report = field(xray, "xrayReport");
		check("Pack X-Ray page resolves the targeted block", report != null);
		check("Pack X-Ray page report is supported for the targeted block",
				report instanceof PackXrayService.BlockReport block && block.supported());
		if (report instanceof PackXrayService.BlockReport block) {
			check("Pack X-Ray UI shows the override pack winning the targeted block",
					!block.textureCandidates().isEmpty() && block.textureCandidates().values().stream()
							.allMatch(candidates -> candidates.stream().anyMatch(candidate -> candidate.winning()
									&& candidate.packId().equals(overridePackId)
									&& candidate.packName().equals(OVERRIDE_PACK_TITLE))));
		}
		check("Pack X-Ray page selects a default texture tab", field(xray, "xraySelectedTexture") != null);
		Object preview = field(xray, "xrayPreview");
		check("Pack X-Ray page loads a texture preview", preview instanceof PackXrayTextureCache.Preview image && image.ok());
		check("Pack X-Ray preview decodes the override texture dimensions", preview instanceof PackXrayTextureCache.Preview image
				&& image.width() == 16 && image.height() == 16
				&& "control".equals(image.textureId().getNamespace()));
		screenshot(context, "05b-home-pack-xray-target");
		scrollHomeToBottom(context, 90);
		Path detailsShot = screenshot(context, "05c-home-pack-xray-override-details");
		checkPreviewRenderedPixels(context, xray, detailsShot);
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);
		context.runOnClient(c -> {
			if (c.player != null) {
				c.player.setXRot(0.0F);
			}
		});
		context.waitTicks(2);
	}

	private void checkControlHomeAndNavigation(ClientGameTestContext context, ControlClient control) {
		InputScopeService scope = control.inputScope();
		context.getInput().pressKey(KEY_F10);
		context.waitForScreen(ControlHomeScreen.class);
		context.waitTicks(2);
		Screen open = screen(context);
		check("Control hotkey opens Control Home in gameplay", open instanceof ControlHomeScreen);
		ControlHomeScreen home = (ControlHomeScreen) open;
		checkEquals("Control Home opens on Overview", ControlPage.OVERVIEW, pageOf(home));
		check("Overview search box is not focused on open", context.computeOnClient(c -> editBox(c.screen) != null && c.screen.getFocused() == null));
		check("Overview search field has a clickable region", intField(home, "searchFieldW") > 40 && intField(home, "searchFieldH") >= 18);
		check("Input Scope does not arm while Control Home is open", !scope.isArmed());
		screenshot(context, "01-home-overview-default");

		int sfx = intField(home, "searchFieldX");
		int sfy = intField(home, "searchFieldY");
		int sfw = intField(home, "searchFieldW");
		int sfh = intField(home, "searchFieldH");
		clickAt(context, sfx + sfw / 2.0, sfy + sfh / 2.0);
		check("clicking the search field focuses the search box", context.computeOnClient(c -> editBox(c.screen) != null && c.screen.getFocused() == editBox(c.screen)));
		clickAt(context, sfx + 2, sfy + 60);
		check("clicking an unrelated area blurs the search box", context.computeOnClient(c -> c.screen.getFocused() == null));

		context.getInput().typeChars("insp");
		context.waitTicks(2);
		checkEquals("typed global search text appears in the search box", "insp", searchBoxValue(context));
		check("typing auto-focuses the search box for keyboard input", context.computeOnClient(c -> editBox(c.screen) != null && c.screen.getFocused() == editBox(c.screen)));
		check("global search shows Inspector results", !listField(screen(context), "overviewResults").isEmpty());
		for (int i = 0; i < 4; i++) {
			context.getInput().pressKey(KEY_BACKSPACE);
		}
		context.waitTicks(2);
		checkEquals("backspace clears the search text", "", searchBoxValue(context));
		screenshot(context, "01b-home-overview-dashboard");
		scrollHomeToBottom(context, 90);
		screenshot(context, "01c-home-overview-lower");

		context.getInput().pressKey(KEY_TAB);
		context.waitTicks(1);
		check("Tab moves focus off the search box", context.computeOnClient(c -> c.screen.getFocused() == null));
		context.getInput().pressKey(KEY_RIGHT);
		context.waitTicks(2);
		checkEquals("Right arrow switches from Overview to Tools", ControlPage.TOOLS, pageOf((ControlHomeScreen) screen(context)));
		check("Tools search box is not focused on page switch", context.computeOnClient(c -> editBox(c.screen) != null && c.screen.getFocused() == null));
		check("Tools page lists all six tools", listField(screen(context), "visibleTools").size() == 6);
		screenshot(context, "02-home-tools-default");

		context.getInput().pressKey(KEY_TAB);
		context.waitTicks(1);
		check("Tab focuses the search box on Tools", context.computeOnClient(c -> editBox(c.screen) != null && c.screen.getFocused() == editBox(c.screen)));
		context.getInput().pressKey(KEY_TAB);
		context.waitTicks(1);
		check("Tab toggles focus off the search box again", context.computeOnClient(c -> c.screen.getFocused() == null));

		context.getInput().typeChars("xray");
		context.waitTicks(2);
		checkEquals("typed tool search text appears in the search box", "xray", searchBoxValue(context));
		List<?> filteredTools = listField(screen(context), "visibleTools");
		check("tool search filters to Pack X-Ray", filteredTools.size() == 1 && toolId(filteredTools.get(0)).equals("pack_xray"));
		for (int i = 0; i < 4; i++) {
			context.getInput().pressKey(KEY_BACKSPACE);
		}
		context.waitTicks(2);
		checkEquals("backspace clears the tool search text", "", searchBoxValue(context));
		check("clearing tool search restores all six tools", listField(screen(context), "visibleTools").size() == 6);

		ControlHomeScreen toolsHome = (ControlHomeScreen) screen(context);
		clickAt(context, intField(toolsHome, "toolFavorite0X") + 8, intField(toolsHome, "toolFavorite0Y") + 8);
		context.waitTicks(2);
		check("star toggles Inspector favorite", control.isToolFavorite("inspector") && control.config().favoriteTools.contains("inspector"));
		check("favorite saved to control.json", ConfigStore.load(control.configPath()).config().favoriteTools.contains("inspector"));
		screenshot(context, "02b-home-tools-favorited");
		ControlHomeScreen toolsFavorited = (ControlHomeScreen) screen(context);
		clickAt(context, intField(toolsFavorited, "toolPin0X") + 8, intField(toolsFavorited, "toolPin0Y") + 8);
		context.waitTicks(2);
		check("pin toggles Inspector sidebar shortcut", control.isSidebarShortcut("inspector") && control.config().sidebarShortcuts.contains("inspector"));
		check("sidebar shortcut saved to control.json", ConfigStore.load(control.configPath()).config().sidebarShortcuts.contains("inspector"));
		screenshot(context, "02c-home-tools-pinned");
		ControlHomeScreen toolsPinned = (ControlHomeScreen) screen(context);
		clickAt(context, intField(toolsPinned, "toolsFavoritesFilterX") + intField(toolsPinned, "toolsFavoritesFilterW") / 2.0,
				intField(toolsPinned, "toolsFavoritesFilterY") + 9);
		context.waitTicks(2);
		List<?> favoriteTools = listField(screen(context), "visibleTools");
		check("Favorites filter shows only favorited tools", favoriteTools.size() == 1 && toolId(favoriteTools.get(0)).equals("inspector"));
		screenshot(context, "02d-home-tools-favorites-filter");
		ControlHomeScreen toolsFiltered = (ControlHomeScreen) screen(context);
		clickAt(context, intField(toolsFiltered, "toolsAllFilterX") + intField(toolsFiltered, "toolsAllFilterW") / 2.0,
				intField(toolsFiltered, "toolsAllFilterY") + 9);
		context.waitTicks(2);
		check("All filter restores all tools", listField(screen(context), "visibleTools").size() == 6);

		ControlHomeScreen toolsWithShortcut = (ControlHomeScreen) screen(context);
		clickAt(context, intField(toolsWithShortcut, "sidebarShortcut0X") + intField(toolsWithShortcut, "sidebarShortcut0W") / 2.0,
				intField(toolsWithShortcut, "sidebarShortcut0Y") + intField(toolsWithShortcut, "sidebarShortcut0H") / 2.0);
		context.waitTicks(2);
		checkEquals("sidebar shortcut opens Inspector", ControlPage.INSPECTOR, pageOf((ControlHomeScreen) screen(context)));
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);

		openHome(context, ControlPage.TOOLS);
		context.getInput().pressKey(KEY_DOWN);
		context.waitTicks(2);
		checkEquals("Down selects the second tool card", 1, field(screen(context), "selectedIndex"));
		ControlHomeScreen toolsScrolled = (ControlHomeScreen) screen(context);
		check("keyboard selection scrolls the Tools page at narrow height", intField(toolsScrolled, "pageScroll") > 0);
		check("selected tool card stays inside the visible body",
				intField(toolsScrolled, "toolSelectedY") >= intField(toolsScrolled, "bodyClipTop")
						&& intField(toolsScrolled, "toolSelectedY") + intField(toolsScrolled, "toolSelectedH")
								<= intField(toolsScrolled, "bodyClipBottom"));
		context.getInput().pressKey(KEY_UP);
		context.waitTicks(2);
		checkEquals("Up selects the first tool card again", 0, field(screen(context), "selectedIndex"));
		check("Up resets Tools page scroll", intField(screen(context), "pageScroll") == 0);
		context.getInput().pressKey(KEY_DOWN);
		context.waitTicks(2);
		context.getInput().pressKey(KEY_ENTER);
		context.waitTicks(2);
		checkEquals("Enter opens the selected tool card", ControlPage.QUICK_ACTIONS, pageOf((ControlHomeScreen) screen(context)));
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);

		ControlHomeScreen toolsClick = openHome(context, ControlPage.TOOLS);
		clickAt(context, intField(toolsClick, "toolCard0X") + 24, intField(toolsClick, "toolCard0Y") + intField(toolsClick, "toolCard0H") / 2.0);
		context.waitTicks(2);
		checkEquals("clicking a tool card opens Inspector", ControlPage.INSPECTOR, pageOf((ControlHomeScreen) screen(context)));
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);

		ControlHomeScreen toolsCleanup = openHome(context, ControlPage.TOOLS);
		clickAt(context, intField(toolsCleanup, "toolPin0X") + 8, intField(toolsCleanup, "toolPin0Y") + 8);
		context.waitTicks(2);
		ControlHomeScreen toolsCleanup2 = (ControlHomeScreen) screen(context);
		clickAt(context, intField(toolsCleanup2, "toolFavorite0X") + 8, intField(toolsCleanup2, "toolFavorite0Y") + 8);
		context.waitTicks(2);
		check("unpin and unfavorite restore empty navigation lists",
				control.config().sidebarShortcuts.isEmpty() && control.config().favoriteTools.isEmpty());
		check("navigation list cleanup saved to control.json",
				ConfigStore.load(control.configPath()).config().sidebarShortcuts.isEmpty()
						&& ConfigStore.load(control.configPath()).config().favoriteTools.isEmpty());

		// Shortcut limit: four pinned tools render, a fifth pin is rejected with clear feedback.
		String[] pinnedIds = {"inspector", "quick_actions", "pack_xray", "sound_inspector"};
		context.runOnClient(c -> {
			for (String id : pinnedIds) {
				ControlClient.get().toggleSidebarShortcut(id);
			}
		});
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);
		openHome(context, ControlPage.TOOLS);
		for (int i = 0; i < 4; i++) {
			context.getInput().pressKey(KEY_DOWN);
			context.waitTicks(1);
		}
		context.waitTicks(2);
		ControlHomeScreen shortcutSelected = (ControlHomeScreen) screen(context);
		checkEquals("keyboard selects the fifth tool card", 4, field(shortcutSelected, "selectedIndex"));
		check("all four pinned shortcuts render in the sidebar", intField(shortcutSelected, "sidebarShortcutsVisible") == 4);
		clickAt(context, intField(shortcutSelected, "toolPinSelectedX") + 8, intField(shortcutSelected, "toolPinSelectedY") + 8);
		context.waitTicks(2);
		check("fifth shortcut is rejected at the limit",
				control.config().sidebarShortcuts.size() == 4 && !control.config().sidebarShortcuts.contains("input_scope"));
		String limitFeedback = control.currentFeedback();
		check("shortcut limit gives clear feedback", limitFeedback != null && limitFeedback.contains("Shortcut limit: 4 max"));
		screenshot(context, "02f-home-tools-shortcut-limit");
		context.runOnClient(c -> {
			for (String id : pinnedIds) {
				ControlClient.get().toggleSidebarShortcut(id);
			}
		});
		check("shortcut limit cleanup is saved",
				ConfigStore.load(control.configPath()).config().sidebarShortcuts.isEmpty());

		context.getInput().pressKey(KEY_RIGHT);
		context.waitTicks(2);
		ControlHomeScreen diagnostics = (ControlHomeScreen) screen(context);
		checkEquals("Right arrow switches from Tools to Diagnostics", ControlPage.RECEIPT, pageOf(diagnostics));
		checkEquals("Diagnostics page title groups Change Receipt and Mod Health", "Diagnostics", ControlPage.RECEIPT.title());
		check("Diagnostics subtitle names both tools",
				ControlPage.RECEIPT.subtitle().contains("Change Receipt") && ControlPage.RECEIPT.subtitle().contains("Mod Health"));
		check("deep-link aliases preserve old and new page keys",
				ControlPage.fromKey("diagnostics") == ControlPage.RECEIPT && ControlPage.fromKey("receipt") == ControlPage.RECEIPT
						&& ControlPage.fromKey("tools") == ControlPage.TOOLS && ControlPage.fromKey("actions") == ControlPage.QUICK_ACTIONS
						&& ControlPage.fromKey("xray") == ControlPage.PACK_XRAY && ControlPage.fromKey("packxray") == ControlPage.PACK_XRAY
						&& ControlPage.fromKey("perf") == ControlPage.PERFORMANCE && ControlPage.fromKey("performance_lab") == ControlPage.PERFORMANCE
						&& ControlPage.fromKey("sounds") == ControlPage.SOUND && ControlPage.fromKey("mixer") == ControlPage.SOUND
						&& ControlPage.fromKey("sound_inspector") == ControlPage.SOUND && ControlPage.fromKey("home") == ControlPage.OVERVIEW
						&& ControlPage.fromKey("health") == ControlPage.RECEIPT && ControlPage.fromKey("mod_health") == ControlPage.RECEIPT
						&& ControlPage.fromKey("modhealth") == ControlPage.RECEIPT && ControlPage.fromKey("change_receipt") == ControlPage.RECEIPT);
		check("command registration uses every documented alias",
				ControlPage.commandKeys().containsAll(List.of("home", "actions", "xray", "packxray", "perf", "performance_lab",
						"sounds", "mixer", "sound_inspector", "diagnostics", "health", "mod_health", "modhealth", "change_receipt")));
		int receiptDetailsBottom = intField(diagnostics, "receiptDetailsBottom");
		int modHealthTop = intField(diagnostics, "modHealthCardTop");
		check("Mod Health card starts after the complete Change Receipt section",
				receiptDetailsBottom > intField(diagnostics, "bodyClipTop") && modHealthTop == receiptDetailsBottom);
		check("Quick Actions include Tools and Diagnostics entries",
				!control.actions().filter("Open Control Tools").isEmpty() && !control.actions().filter("Open Control Diagnostics").isEmpty());
		screenshot(context, "02e-home-diagnostics");
		context.getInput().pressKey(KEY_LEFT);
		context.waitTicks(2);
		checkEquals("Left arrow returns from Diagnostics to Tools", ControlPage.TOOLS, pageOf((ControlHomeScreen) screen(context)));
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);

		ControlHomeScreen modulesHome = openHome(context, ControlPage.MODULES);
		context.getInput().pressKey(KEY_TAB);
		context.waitTicks(1);
		check("Tab focuses the search box on Modules", context.computeOnClient(c -> editBox(c.screen) != null && c.screen.getFocused() == editBox(c.screen)));
		context.getInput().pressKey(KEY_TAB);
		context.waitTicks(1);
		check("Tab toggles focus off the search box again", context.computeOnClient(c -> c.screen.getFocused() == null));

		context.getInput().typeChars("insp");
		context.waitTicks(2);
		checkEquals("typed module search text appears in the search box", "insp", searchBoxValue(context));
		List<?> filtered = listField(screen(context), "visibleModules");
		check("search filters the module list to Inspector and Sound Inspector",
				filtered.size() == 2 && filtered.stream().map(module -> ((ControlModule) module).id())
						.toList().containsAll(List.of("inspector", "sound_inspector")));
		for (int i = 0; i < 4; i++) {
			context.getInput().pressKey(KEY_BACKSPACE);
		}
		context.waitTicks(2);
		checkEquals("backspace clears the search text", "", searchBoxValue(context));
		check("clearing search restores all seven modules", listField(screen(context), "visibleModules").size() == 7);

		modulesHome = (ControlHomeScreen) screen(context);
		clickAt(context, intField(modulesHome, "moduleRow0X") + 24, intField(modulesHome, "moduleRow0Y") + intField(modulesHome, "moduleRow0H") / 2.0);
		check("clicking a module row blurs search instead of keeping it focused", context.computeOnClient(c -> c.screen.getFocused() == null));
		checkEquals("clicking the module row selects it", 0, field(screen(context), "selectedIndex"));

		context.getInput().pressKey(KEY_TAB);
		context.waitTicks(1);
		check("Tab focuses the search box after a row click", context.computeOnClient(c -> editBox(c.screen) != null && c.screen.getFocused() == editBox(c.screen)));
		context.getInput().pressKey(KEY_TAB);
		context.waitTicks(1);
		check("Tab moves focus off the search box on Modules", context.computeOnClient(c -> c.screen.getFocused() == null));
		context.getInput().pressKey(KEY_DOWN);
		context.waitTicks(1);
		checkEquals("Down moves selection to Inspector", 1, field(screen(context), "selectedIndex"));
		context.getInput().pressKey(KEY_UP);
		context.waitTicks(1);
		checkEquals("Up moves selection back to Input Scope", 0, field(screen(context), "selectedIndex"));
		context.getInput().pressKey(KEY_DOWN);
		context.waitTicks(1);
		screenshot(context, "03-home-modules-inspector-selected");

		context.getInput().pressKey(KEY_ENTER);
		context.waitTicks(2);
		check("Enter toggles Inspector off", !control.inspectorModule().isEnabled() && !control.config().inspectorEnabled);
		check("Inspector toggle saved to control.json",
				Files.exists(control.configPath()) && !ConfigStore.load(control.configPath()).config().inspectorEnabled);
		context.getInput().pressKey(KEY_ENTER);
		context.waitTicks(2);
		check("Enter toggles Inspector back on", control.inspectorModule().isEnabled() && control.config().inspectorEnabled);

		context.getInput().pressKey(KEY_RIGHT);
		context.waitTicks(2);
		checkEquals("Right arrow from a tool page moves to the next primary page", ControlPage.RECEIPT, pageOf((ControlHomeScreen) screen(context)));
		context.getInput().pressKey(KEY_LEFT);
		context.waitTicks(2);
		checkEquals("Left arrow returns to Tools from Diagnostics", ControlPage.TOOLS, pageOf((ControlHomeScreen) screen(context)));

		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);
		check("Esc closes Control Home back to gameplay", screen(context) == null);
		context.getInput().pressKey(KEY_H);
		context.waitTicks(3);
		Screen afterH = screen(context);
		check("old default H does not open Control Home on fresh config", !(afterH instanceof ControlHomeScreen));
		if (afterH != null) {
			LOGGER.info("H opened an external screen: {}", afterH.getClass().getName());
			context.getInput().pressKey(KEY_ESCAPE);
			context.waitFor(c -> c.screen == null, 200);
		}
	}

	private void checkInspector(ClientGameTestContext context, ControlClient control) {
		ControlHomeScreen home = openHome(context, ControlPage.INSPECTOR);
		int mappingCount = context.computeOnClient(c -> c.options.keyMappings.length);
		checkEquals("Inspector lists every registered key mapping", mappingCount, listField(home, "visibleKeybinds").size());
		check("Inspector opened from gameplay has no previous screen", home.previousScreen() == null);
		screenshot(context, "03-home-inspector-default");
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);

		// Previous-screen inspection using a real vanilla screen.
		context.runOnClient(c -> c.setScreen(new OptionsScreen(null, c.options)));
		context.waitForScreen(OptionsScreen.class);
		context.runOnClient(c -> ControlClient.get().openHomePage(ControlPage.INSPECTOR));
		context.waitTicks(2);
		Screen open = screen(context);
		check("Inspector opens over the previous screen", open instanceof ControlHomeScreen);
		ScreenInspector.ScreenInfo info = (ScreenInspector.ScreenInfo) field(open, "screenInfo");
		check("Inspector captured the previous OptionsScreen",
				info != null && info.simpleClassName().equals("OptionsScreen") && !info.title().isBlank());
		check("Inspector found widgets on OptionsScreen", info != null && !info.widgets().isEmpty());
		check("Inspector resolved the OptionsScreen source class", info != null && !"Unknown source".equals(info.source()));
		LOGGER.info("Inspector previous screen source: {}", info == null ? "null" : info.source());
		screenshot(context, "04-home-inspector-previous-screen");
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitForScreen(OptionsScreen.class);
		check("Esc returns from Control Home to the previous OptionsScreen", screen(context) instanceof OptionsScreen);
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);

		// Overlap detection with a real duplicate binding in the live options.
		List<KeybindConflict> defaultOverlaps = context.computeOnClient(c -> KeybindInspector.findOverlaps(KeybindCollector.collect(c)));
		LOGGER.info("Default keybind overlaps after context-only exclusion: {}", defaultOverlaps.stream()
				.map(conflict -> conflict.boundKeyDisplay() + "=" + conflict.entries().stream().map(KeybindEntry::name).toList())
				.toList());
		check("no Debug or Spectator category keybind is reported as a conflict",
				defaultOverlaps.stream().flatMap(conflict -> conflict.entries().stream()).noneMatch(KeybindEntry::contextOnly));
		var defaultReport = context.computeOnClient(c -> KeybindInspector.analyze(KeybindCollector.collect(c)));
		check("default keybinds have no confirmed overlaps", defaultReport.confirmed().isEmpty());
		for (var potential : defaultReport.potential()) {
			LOGGER.info("Potential overlap {}: {}", potential.boundKeyDisplay(), potential.entries().stream()
				.map(entry -> entry.name() + " [" + entry.categoryId() + "]").toList());
		}
		check("context-separated groups contain only context-only bindings", defaultReport.contextSeparated().stream()
				.allMatch(conflict -> conflict.entries().stream().allMatch(KeybindEntry::contextOnly)));
		List<KeybindEntry> originEntries = context.computeOnClient(KeybindCollector::collect);
		check("keybind origin resolves Control from key metadata", originEntries.stream()
				.filter(entry -> "key.control.open_menu".equals(entry.translationKey()))
				.anyMatch(entry -> entry.originOrUnknown().contains("Control")));
		check("default keybinds report no overlaps with installed mods", defaultOverlaps.isEmpty());
		String originalAttackKey = context.computeOnClient(c -> c.options.keyAttack.saveString());
		String useKey = context.computeOnClient(c -> c.options.keyUse.saveString());
		String attackName = context.computeOnClient(c -> Component.translatable(c.options.keyAttack.getName()).getString());
		context.runOnClient(c -> {
			c.options.keyAttack.setKey(InputConstants.getKey(useKey));
			KeyMapping.resetMapping();
		});
		try {
			List<KeybindEntry> collected = context.computeOnClient(KeybindCollector::collect);
			List<KeybindConflict> overlaps = KeybindInspector.findOverlaps(collected);
			check("keybind overlap detection finds the injected duplicate",
					overlaps.stream().anyMatch(conflict -> conflict.entries().stream().anyMatch(entry -> entry.name().equals(attackName))));
			context.runOnClient(c -> ControlClient.get().openHomePage(ControlPage.INSPECTOR));
			context.waitTicks(2);
			ControlHomeScreen overlapHome = (ControlHomeScreen) screen(context);
			check("Inspector shows the duplicate keybind overlap", !listField(overlapHome, "conflicts").isEmpty());
			screenshot(context, "05-home-inspector-overlap");
			context.getInput().pressKey(KEY_ESCAPE);
			context.waitFor(c -> c.screen == null);
		} finally {
			context.runOnClient(c -> {
				c.options.keyAttack.setKey(InputConstants.getKey(originalAttackKey));
				KeyMapping.resetMapping();
			});
		}
		String restoredKey = context.computeOnClient(c -> c.options.keyAttack.saveString());
		checkEquals("duplicate binding restored after overlap test", originalAttackKey, restoredKey);

		boolean reboundControl = context.computeOnClient(c -> {
			KeybindEntry openEntry = KeybindCollector.collect(c).stream()
					.filter(entry -> "key.control.open_menu".equals(entry.translationKey()))
					.findFirst().orElse(null);
			boolean ok = KeybindCollector.rebind(c, openEntry, InputConstants.getKey("key.keyboard.k"));
			ControlClient.get().syncHotkeysFromMappings();
			return ok;
		});
		check("Inspector direct rebind changes the selected Control binding", reboundControl
				&& "key.keyboard.k".equals(control.controlKeyMapping().saveString()));
		check("Inspector direct rebind syncs the saved config", "key.keyboard.k".equals(control.config().controlHotkey)
				&& "key.keyboard.k".equals(ConfigStore.load(control.configPath()).config().controlHotkey));
		context.runOnClient(c -> {
			KeybindEntry openEntry = KeybindCollector.collect(c).stream()
					.filter(entry -> "key.control.open_menu".equals(entry.translationKey()))
					.findFirst().orElse(null);
			KeybindCollector.rebind(c, openEntry, InputConstants.getKey("key.keyboard.f10"));
			ControlClient.get().syncHotkeysFromMappings();
		});
		check("Inspector direct rebind restores F10", "key.keyboard.f10".equals(control.config().controlHotkey)
				&& "key.keyboard.f10".equals(control.controlKeyMapping().saveString()));
	}

	private void checkQuickActions(ClientGameTestContext context, ControlClient control) {
		ControlHomeScreen home = openHome(context, ControlPage.QUICK_ACTIONS);
		checkEquals("Quick Actions page opened", ControlPage.QUICK_ACTIONS, pageOf(home));
		List<?> palette = listField(home, "paletteResults");
		check("Quick Actions palette has default results", !palette.isEmpty());
		check("Quick Actions includes the vanilla Video Settings action", paletteContains(palette, "Open Video Settings", "Vanilla settings"));
		screenshot(context, "06-home-quick-actions-default");

		context.getInput().typeChars("video");
		context.waitTicks(2);
		checkEquals("Quick Actions search accepts typed text", "video", searchBoxValue(context));
		List<?> filtered = listField(screen(context), "paletteResults");
		boolean optionalRuntimeMods = FabricLoader.getInstance().isModLoaded("sodium") || FabricLoader.getInstance().isModLoaded("immediatelyfast");
		if (optionalRuntimeMods) {
			check("Quick Actions search includes Video Settings",
					filtered.stream().anyMatch(result -> paletteTitle(result).equals("Open Video Settings")));
		} else {
			check("Quick Actions search filters to Video Settings",
					filtered.size() == 1 && paletteTitle(filtered.get(0)).equals("Open Video Settings"));
		}
		context.getInput().pressKey(KEY_ENTER);
		context.waitForScreen(VideoSettingsScreen.class);
		check("Enter runs the selected Quick Action and opens Video Settings", screen(context) instanceof VideoSettingsScreen);
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitForScreen(ControlHomeScreen.class);
		checkEquals("Esc from a vanilla screen returns to Control Home with its query", "video", searchBoxValue(context));
		for (int i = 0; i < 5; i++) {
			context.getInput().pressKey(KEY_BACKSPACE);
		}
		context.waitTicks(2);
		checkEquals("Quick Actions search cleared", "", searchBoxValue(context));

		context.getInput().typeChars("control");
		context.waitTicks(2);
		List<?> modResults = listField(screen(context), "paletteResults");
		check("Quick Actions mod search finds Control metadata",
				paletteContains(modResults, "Mod: Control", "Installed mods")
						|| paletteContains(modResults, "Open config: Control", "Installed mods"));
		for (int i = 0; i < 7; i++) {
			context.getInput().pressKey(KEY_BACKSPACE);
		}
		context.waitTicks(2);

		context.getInput().typeChars("jump");
		context.waitTicks(2);
		List<?> keyResults = listField(screen(context), "paletteResults");
		check("Quick Actions keybind search finds Jump", paletteContainsPrefix(keyResults, "Keybind: ", "Keybinds"));
		context.getInput().pressKey(KEY_ENTER);
		context.waitTicks(2);
		ControlHomeScreen inspector = (ControlHomeScreen) screen(context);
		checkEquals("Keybind result opens the Inspector page", ControlPage.INSPECTOR, pageOf(inspector));
		checkEquals("Keybind result filters Inspector by the keybind name", "Jump", searchBoxValue(context));
		check("Keybind filter shows a matching keybind", !listField(inspector, "visibleKeybinds").isEmpty());
		screenshot(context, "07-home-inspector-filtered-jump");
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);

		// Disabling the module removes the palette and shows the disabled page.
		context.runOnClient(c -> ControlClient.get().setModuleEnabled(ControlClient.get().quickActionsModule(), false));
		check("Quick Actions disable is saved",
				!control.config().quickActionsEnabled && !ConfigStore.load(control.configPath()).config().quickActionsEnabled);
		ControlHomeScreen disabledHome = openHome(context, ControlPage.QUICK_ACTIONS);
		check("disabled Quick Actions palette is empty", listField(disabledHome, "paletteResults").isEmpty());
		check("disabled Quick Actions page exposes a direct enable control",
				intField(disabledHome, "disabledButtonW") > 50 && intField(disabledHome, "disabledButtonH") >= 16);
		screenshot(context, "08-home-quick-actions-disabled");
		int enableX = intField(disabledHome, "disabledButtonX");
		int enableY = intField(disabledHome, "disabledButtonY");
		int enableW = intField(disabledHome, "disabledButtonW");
		int enableH = intField(disabledHome, "disabledButtonH");
		clickAt(context, enableX + enableW / 2.0, enableY + enableH / 2.0);
		context.waitTicks(2);
		check("Quick Actions direct enable control re-enables the module",
				control.quickActionsModule().isEnabled() && control.config().quickActionsEnabled
						&& ConfigStore.load(control.configPath()).config().quickActionsEnabled);
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);

		// Local utility actions.
		boolean copied = context.computeOnClient(c -> ControlClient.get().actions().run("control.copy_version"));
		check("copy version action runs", copied);
		String clipboard = context.computeOnClient(c -> c.keyboardHandler.getClipboard());
		checkEquals("copy version action copies the version summary", control.buildVersionSummary(), clipboard);

		assertVanillaAction(context, "vanilla.options", OptionsScreen.class);
		assertVanillaAction(context, "vanilla.video", VideoSettingsScreen.class);
		assertVanillaAction(context, "vanilla.sound", SoundOptionsScreen.class);
		assertVanillaAction(context, "vanilla.controls", ControlsScreen.class);
		assertVanillaAction(context, "vanilla.keybinds", KeyBindsScreen.class);
		assertVanillaAction(context, "vanilla.mouse", MouseSettingsScreen.class);
		assertVanillaAction(context, "vanilla.accessibility", AccessibilityOptionsScreen.class);
		assertVanillaAction(context, "vanilla.chat", ChatOptionsScreen.class);
		assertVanillaAction(context, "vanilla.skin", SkinCustomizationScreen.class);
	}

	private void assertVanillaAction(ClientGameTestContext context, String id, Class<? extends Screen> expected) {
		boolean ran = context.computeOnClient(c -> ControlClient.get().actions().run(id));
		check("Quick Action " + id + " runs", ran);
		context.waitForScreen(expected);
		check("Quick Action " + id + " opens " + expected.getSimpleName(), expected.isInstance(screen(context)));
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);
	}

	private void checkSettingsAndAbout(ClientGameTestContext context, ControlClient control) {
		context.waitFor(c -> ControlClient.get().currentFeedback() == null, 200);
		ControlHomeScreen settings = openHome(context, ControlPage.SETTINGS);
		checkEquals("Settings page opened", ControlPage.SETTINGS, pageOf(settings));
		screenshot(context, "09-home-settings");
		scrollHomeToBottom(context, 90);
		screenshot(context, "09c-home-settings-bottom");
		check("Settings page has no search box", !(boolean) field(settings, "searchVisible"));

		context.runOnClient(c -> ControlClient.get().setHotkey(HotkeyKind.INPUT_SCOPE, InputConstants.getKey("key.keyboard.k")));
		check("Input Scope hotkey rebind updates the KeyMapping", "key.keyboard.k".equals(control.inputScopeKeyMapping().saveString()));
		check("Input Scope hotkey rebind updates config",
				"key.keyboard.k".equals(control.config().inputScopeHotkey)
						&& "key.keyboard.k".equals(ConfigStore.load(control.configPath()).config().inputScopeHotkey));
		check("hotkey rebind shows feedback", control.currentFeedback() != null && control.currentFeedback().contains("Hotkey saved"));
		context.runOnClient(c -> ControlClient.get().setHotkey(HotkeyKind.INPUT_SCOPE, InputConstants.getKey("key.keyboard.i")));
		check("Input Scope hotkey restore persists", "key.keyboard.i".equals(ConfigStore.load(control.configPath()).config().inputScopeHotkey));

		context.runOnClient(c -> ControlClient.get().setHotkey(HotkeyKind.CONTROL_HOME, InputConstants.getKey("key.keyboard.p")));
		check("Control Home hotkey rebind updates the KeyMapping", "key.keyboard.p".equals(control.controlKeyMapping().saveString()));
		check("Control Home hotkey rebind updates config",
				"key.keyboard.p".equals(control.config().controlHotkey)
						&& "key.keyboard.p".equals(ConfigStore.load(control.configPath()).config().controlHotkey));
		context.runOnClient(c -> ControlClient.get().setHotkey(HotkeyKind.CONTROL_HOME, InputConstants.getKey("key.keyboard.f10")));
		check("Control Home hotkey restore persists", "key.keyboard.f10".equals(ConfigStore.load(control.configPath()).config().controlHotkey));

		context.runOnClient(c -> {
			ControlClient.get().setAccentColor("violet");
			ControlClient.get().setReducedMotion(true);
		});
		check("accent color and reduced motion persist", "violet".equals(ConfigStore.load(control.configPath()).config().accentColor)
				&& ConfigStore.load(control.configPath()).config().reducedMotion);
		ControlHomeScreen themed = openHome(context, ControlPage.SETTINGS);
		screenshot(context, "09b-home-settings-violet-reduced-motion");
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);
		context.runOnClient(c -> {
			ControlClient.get().setAccentColor("blue");
			ControlClient.get().setReducedMotion(false);
		});
		check("accent color and reduced motion restore", "blue".equals(ConfigStore.load(control.configPath()).config().accentColor)
				&& !ConfigStore.load(control.configPath()).config().reducedMotion);

		context.waitFor(c -> ControlClient.get().currentFeedback() == null, 200);
		ControlHomeScreen about = openHome(context, ControlPage.ABOUT);
		checkEquals("About page opened", ControlPage.ABOUT, pageOf(about));
		check("About reports launcher and modpack as Unknown", EnvironmentInfo.launcherLabel().contains("Unknown")
				&& EnvironmentInfo.modpackLabel().contains("Unknown"));
		check("About component list never guesses an OneClient mod id", EnvironmentInfo.optionalComponents().stream()
				.noneMatch(component -> "oneclient".equals(component.id())));
		check("About renderer info is safe", EnvironmentInfo.rendererInfo() != null);
		check("About lists all optional component entries", listField(about, "environmentComponents").size() == 8);
		boolean expectedCompatNotes = FabricLoader.getInstance().isModLoaded("sodium") && FabricLoader.getInstance().isModLoaded("iris");
		check("About compatibility notes match installed renderer mods",
				!listField(about, "environmentNotes").isEmpty() == expectedCompatNotes);
		screenshot(context, "10-home-about");
		scrollHomeToBottom(context, 90);
		screenshot(context, "10b-home-about-components");
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);
	}

	private void checkPerformanceAndReceipt(ClientGameTestContext context, ControlClient control) {
		ControlHomeScreen disabledPerf = openHome(context, ControlPage.PERFORMANCE);
		check("disabled Performance Lab page exposes a direct enable control",
				intField(disabledPerf, "disabledButtonW") > 50 && intField(disabledPerf, "disabledButtonH") >= 16);
		screenshot(context, "11d-home-performance-disabled");
		int enableX = intField(disabledPerf, "disabledButtonX");
		int enableY = intField(disabledPerf, "disabledButtonY");
		int enableW = intField(disabledPerf, "disabledButtonW");
		int enableH = intField(disabledPerf, "disabledButtonH");
		clickAt(context, enableX + enableW / 2.0, enableY + enableH / 2.0);
		context.waitTicks(2);
		check("Performance Lab direct enable control activates opt-in sampling",
				control.performanceLabModule().isEnabled() && control.config().performanceLabEnabled && control.performanceLab().isActive());
		check("Performance Lab enable is saved", ConfigStore.load(control.configPath()).config().performanceLabEnabled);
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);
		context.waitTicks(25);
		check("Performance Lab samples frames while enabled", control.performanceLab().frameSampleCount() > 0);
		check("Performance Lab samples client ticks", control.performanceLab().tickStats().samples() > 0);
		check("Performance Lab graph uses bounded time buckets", context.computeOnClient(c -> {
			long[] buckets = new long[FrameHistory.BUCKET_COUNT];
			int count = ControlClient.get().performanceLab().copyGraphHistory(buckets, buckets.length);
			int filled = 0;
			for (long bucket : buckets) {
				if (bucket > 0L) {
					filled++;
				}
			}
			return count == FrameHistory.BUCKET_COUNT && filled > 0;
		}));

		// FPS parity with Minecraft's own FPS counter, both capped and uncapped.
		int originalFpsLimit = context.computeOnClient(c -> c.options.framerateLimit().get());
		context.runOnClient(c -> c.options.framerateLimit().set(30));
		context.runOnClient(c -> control.performanceLab().resetWindow());
		long cappedUntil = System.currentTimeMillis() + 2500L;
		context.waitFor(c -> System.currentTimeMillis() >= cappedUntil, 400);
		int cappedMinecraftFps = context.computeOnClient(Minecraft::getFps);
		double cappedLabFps = context.computeOnClient(c -> ControlClient.get().performanceLab().frameStats().avgFps());
		int cappedSamples = context.computeOnClient(c -> ControlClient.get().performanceLab().frameSampleCount());
		LOGGER.info("FPS parity at 30 FPS cap: Minecraft={} lab={} samples={}", cappedMinecraftFps, cappedLabFps, cappedSamples);
		check("FPS parity at 30 FPS cap collects samples", cappedSamples > 5);
		check("FPS measurement matches Minecraft at capped FPS", fpsClose(cappedLabFps, cappedMinecraftFps));
		context.runOnClient(c -> c.options.framerateLimit().set(260));
		context.runOnClient(c -> control.performanceLab().resetWindow());
		long uncappedUntil = System.currentTimeMillis() + 2500L;
		context.waitFor(c -> System.currentTimeMillis() >= uncappedUntil, 400);
		int uncappedMinecraftFps = context.computeOnClient(Minecraft::getFps);
		double uncappedLabFps = context.computeOnClient(c -> ControlClient.get().performanceLab().frameStats().avgFps());
		int uncappedSamples = context.computeOnClient(c -> control.performanceLab().frameSampleCount());
		LOGGER.info("FPS parity uncapped: Minecraft={} lab={} samples={}", uncappedMinecraftFps, uncappedLabFps, uncappedSamples);
		check("FPS parity uncapped collects samples", uncappedSamples > 5);
		check("FPS measurement matches Minecraft uncapped", fpsClose(uncappedLabFps, uncappedMinecraftFps));
		context.runOnClient(c -> c.options.framerateLimit().set(originalFpsLimit));

		int ignoredBefore = control.performanceLab().ignoredFrameGaps();
		openHome(context, ControlPage.PERFORMANCE);
		long pauseUntil = System.currentTimeMillis() + 1200L;
		context.waitFor(c -> System.currentTimeMillis() >= pauseUntil, 300);
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);
		context.waitTicks(8);
		check("screen-open pause is skipped and not counted as an ignored frame gap",
				control.performanceLab().ignoredFrameGaps() == ignoredBefore);
		check("screen-open pause does not create a huge frame sample",
				control.performanceLab().frameStats().maxFrameMs() < 700.0);

		context.runOnClient(c -> control.performanceLab().startSession("GameTest A"));
		context.waitTicks(15);
		context.runOnClient(c -> control.performanceLab().stopSession());
		context.runOnClient(c -> control.performanceLab().startSession("GameTest B"));
		context.waitTicks(8);
		long samplesBeforePause = control.performanceLab().recordingSampleCount();
		check("recording tracks full-session samples", samplesBeforePause > 0);
		ControlHomeScreen perfRecording = openHome(context, ControlPage.PERFORMANCE);
		context.waitTicks(6);
		check("recording is marked paused while a screen is open", control.performanceLab().isPaused());
		check("paused recording does not add frame samples", control.performanceLab().recordingSampleCount() == samplesBeforePause);
		check("recording elapsed time continues while active time pauses",
				control.performanceLab().recordingElapsedSeconds() > control.performanceLab().recordingActiveSeconds());
		check("Performance page reports live recording and pause state",
				Boolean.TRUE.equals(field(perfRecording, "perfRecording")) && Boolean.TRUE.equals(field(perfRecording, "perfRecordingPaused")));
		String recordingStatus = String.valueOf(field(perfRecording, "perfRecordingStatus"));
		check("Performance page reports recorded frames and duration",
				recordingStatus.contains("frames") && recordingStatus.contains("s")
						&& String.valueOf(field(perfRecording, "perfRecordingPausedNote")).contains("Paused"));
		scrollHomeToBottom(context, 20);
		screenshot(context, "11c-home-performance-recording-paused");
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);
		context.waitTicks(8);
		check("recording resumes after closing Control", !control.performanceLab().isPaused()
				&& control.performanceLab().recordingSampleCount() > samplesBeforePause);
		long fullRecordingTarget = 700L;
		context.waitFor(c -> ControlClient.get().performanceLab().recordingSampleCount() > fullRecordingTarget, 500);
		long samplesBeforeStop = control.performanceLab().recordingSampleCount();
		check("full recording exceeds 700 frames", samplesBeforeStop > fullRecordingTarget);
		check("live frame window stays bounded during a long recording",
				control.performanceLab().frameSampleCount() <= PerformanceLabService.LIVE_MAX_SAMPLES);
		context.runOnClient(c -> control.performanceLab().stopSession());
		check("manual benchmark sessions are saved in memory", control.performanceLab().sessions().size() == 2);
		check("benchmark sessions record window seconds and spike rate fields",
				control.performanceLab().sessions().stream().allMatch(session -> session.windowSeconds > 0.0));
		var fullSession = control.performanceLab().sessions().get(1);
		check("saved session statistics cover the entire recording, not just the live window",
				fullSession.samples > fullRecordingTarget && fullSession.samples <= samplesBeforeStop
						&& fullSession.samples >= samplesBeforeStop - 2);
		check("saved session reports accurate elapsed and active duration",
				fullSession.elapsedSeconds > fullSession.windowSeconds && fullSession.windowSeconds > 0.5);
		check("benchmark sessions are saved locally", Files.exists(FabricLoader.getInstance().getConfigDir().resolve("control-benchmarks.json")));
		ControlHomeScreen perf = openHome(context, ControlPage.PERFORMANCE);
		context.waitTicks(2);
		check("Performance page lists saved sessions", listField(perf, "perfSessionRows").size() == 2);
		check("Performance page has a before/after comparison", !listField(perf, "perfComparison").isEmpty());
		boolean comparisonConsistent = true;
		for (Object rowObject : listField(perf, "perfComparison")) {
			BenchmarkComparison.Row row = (BenchmarkComparison.Row) rowObject;
			String delta = row.deltaText();
			boolean zero = delta.startsWith("0.0");
			if (row.changed() == zero) {
				comparisonConsistent = false;
			}
			if (row.changed() && row.improved() != (row.higherIsBetter() == delta.startsWith("+"))) {
				comparisonConsistent = false;
			}
			if (row.changed() && !delta.startsWith("+") && !delta.startsWith("-")) {
				comparisonConsistent = false;
			}
		}
		check("comparison delta, sign, color state and changed() agree after display rounding", comparisonConsistent);
		String[] perfCardValues = (String[]) field(perf, "perfCardValues");
		String[] perfCardSubs = (String[]) field(perf, "perfCardSubs");
		String perfCurrentFpsText = String.valueOf(field(perf, "perfCurrentFpsText"));
		check("Performance page shows measured average and Minecraft's 1 s counter in separate cards",
				perfCardValues.length == 5 && perfCardValues[0].equals(String.valueOf(field(perf, "perfAvgText")))
						&& perfCardValues[1].equals(perfCurrentFpsText) && perfCurrentFpsText.endsWith(" fps")
						&& !perfCardValues[1].equals(perfCardValues[0]));
		FrameStats perfFrames = (FrameStats) field(perf, "perfFrames");
		check("Performance card labels describe the actual measurement windows",
				perfCardSubs.length == 5 && perfFrames.samples() > 0
						&& perfFrames.windowSeconds() <= PerformanceLabService.LIVE_WINDOW_SECONDS + 0.001
						&& perfCardSubs[0].equals(String.valueOf(field(perf, "perfCurrentSub")))
						&& perfCardSubs[0].equals(expectedWindowLabel(perfFrames.windowSeconds()))
						&& perfCardSubs[1].equals("1 s counter")
						&& perfCardSubs[2].equals("p99 in window")
						&& perfCardSubs[3].equals("p95 in window")
						&& perfCardSubs[4].equals("used / max"));
		check("Frame-time graph exposes millisecond axis labels",
				String.valueOf(field(perf, "perfGraphTopLabel")).endsWith(" ms")
						&& String.valueOf(field(perf, "perfGraphMidLabel")).endsWith(" ms"));
		boolean expectedCompatNotes = FabricLoader.getInstance().isModLoaded("sodium") && FabricLoader.getInstance().isModLoaded("iris");
		check("Performance environment notes match installed renderer mods",
				!listField(perf, "environmentNotes").isEmpty() == expectedCompatNotes);
		screenshot(context, "11-home-performance");
		scrollHomeToBottom(context, 38);
		screenshot(context, "11a-home-performance-comparison");
		scrollHomeToBottom(context, 6);
		screenshot(context, "11b-home-performance-sessions");
		scrollHomeToBottom(context, 90);
		screenshot(context, "11e-home-performance-environment");
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);
		boolean diagnosticsRan = context.computeOnClient(c -> ControlClient.get().actions().run("control.copy_perf_diagnostics"));
		check("diagnostics export action runs", diagnosticsRan);
		String diagnostics = context.computeOnClient(c -> c.keyboardHandler.getClipboard());
		check("diagnostics export contains privacy note and local sessions",
				diagnostics.contains("privacyNote") && diagnostics.contains("GameTest A") && diagnostics.contains("GameTest B"));
		check("diagnostics export excludes player and server fields",
				!diagnostics.contains("playerName") && !diagnostics.contains("serverAddress") && !diagnostics.contains("accessToken"));
		check("diagnostics compatibility notes match installed renderer mods",
				diagnostics.contains("compatibilityNotes") == expectedCompatNotes);
		context.runOnClient(c -> ControlClient.get().setModuleEnabled(ControlClient.get().performanceLabModule(), false));
		check("Performance Lab disable stops sampling and saves",
				!control.performanceLab().isActive() && !control.config().performanceLabEnabled
						&& !ConfigStore.load(control.configPath()).config().performanceLabEnabled);

		check("Change Receipt starts without a baseline", !control.changeReceipt().hasBaseline());
		boolean noBaselineCopied = context.computeOnClient(c -> ControlClient.get().actions().run("control.copy_support_report"));
		check("support report copy action runs without a baseline", noBaselineCopied);
		String noBaselineReport = context.computeOnClient(c -> c.keyboardHandler.getClipboard());
		check("support report without a baseline is explicit and has no diff sections",
				noBaselineReport.contains("Baseline saved: none") && noBaselineReport.contains("No baseline is saved yet")
						&& noBaselineReport.contains("does not prove") && !noBaselineReport.contains("Mods added")
						&& !noBaselineReport.contains("Settings changed") && !noBaselineReport.contains("control ["));
		boolean baselineSaved = context.computeOnClient(c -> ControlClient.get().changeReceipt().saveBaseline(c));
		Path baselinePath = FabricLoader.getInstance().getConfigDir().resolve("control-baseline.json");
		check("Change Receipt saves a local baseline", baselineSaved && control.changeReceipt().hasBaseline()
				&& Files.exists(baselinePath));
		JsonObject onDiskBaseline = JsonParser.parseString(readTextFile(baselinePath)).getAsJsonObject();
		JsonArray baselineMods = onDiskBaseline.getAsJsonArray("mods");
		List<String> baselineModIds = new ArrayList<>();
		for (var element : baselineMods) {
			baselineModIds.add(element.getAsJsonObject().get("id").getAsString());
		}
		check("baseline stores loaded mod IDs and excludes builtin pseudo-mods", baselineModIds.contains("control")
				&& baselineModIds.contains("fabric-api") && !baselineModIds.contains("minecraft")
				&& !baselineModIds.contains("java") && !baselineModIds.contains("fabricloader"));
		String baselineText = readTextFile(baselinePath);
		String baselineLower = baselineText.toLowerCase(Locale.ROOT);
		check("baseline file contains no player, server, token or path fields",
				!baselineLower.contains("player") && !baselineLower.contains("server") && !baselineLower.contains("token")
						&& !baselineText.contains("Player0") && !baselineText.contains("C:\\\\"));
		Boolean originalBob = context.computeOnClient(c -> c.options.bobView().get());
		context.runOnClient(c -> {
			c.options.bobView().set(false);
			c.options.save();
		});
		ControlHomeScreen receipt = openHome(context, ControlPage.RECEIPT);
		ReceiptDiff.Diff diff = (ReceiptDiff.Diff) field(receipt, "receiptDiff");
		check("Change Receipt detects a supported Minecraft setting change",
				diff != null && diff.settingChanges().stream().anyMatch(change -> change.key().equals("bobView")));
		String report = (String) field(receipt, "receiptReport");
		check("support report is sanitized and makes no causal claim",
				report.contains("Control support report") && report.contains("bobView") && report.contains("does not prove"));
		check("support report lists the exact setting transition",
				report.contains("~ bobView: " + originalBob + " -> false"));
		check("support report omits player and local path details",
				!report.contains("Player0") && !report.contains("C:\\\\") && !report.contains("localhost")
						&& !report.toLowerCase(Locale.ROOT).contains("access token")
						&& !report.toLowerCase(Locale.ROOT).contains("playername")
						&& !report.toLowerCase(Locale.ROOT).contains("serveraddress"));
		screenshot(context, "12-home-receipt");
		scrollHomeToBottom(context, 90);
		screenshot(context, "12b-home-receipt-report");
		boolean reportCopied = context.computeOnClient(c -> ControlClient.get().actions().run("control.copy_support_report"));
		check("support report copy action runs", reportCopied);
		String copiedReport = context.computeOnClient(c -> c.keyboardHandler.getClipboard());
		check("support report clipboard contains sanitized report", copiedReport.contains("Control support report")
				&& copiedReport.contains("bobView") && !copiedReport.contains("Player0"));
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);
		context.runOnClient(c -> {
			c.options.bobView().set(originalBob);
			c.options.save();
		});

		// Baseline reload persistence.
		context.runOnClient(c -> control.changeReceipt().init(FabricLoader.getInstance().getConfigDir()));
		check("saved baseline persists across Change Receipt init", control.changeReceipt().hasBaseline()
				&& control.changeReceipt().recoveryNotice() == null);
		ReceiptDiff.Diff diffAfterRestore = context.computeOnClient(c -> control.changeReceipt().diff(c));
		check("restored settings show no setting diff against the reloaded baseline",
				diffAfterRestore.settingChanges().isEmpty());

		// Synthetic added, removed and updated mod entries in the saved baseline.
		JsonArray syntheticMods = new JsonArray();
		String addedModId = null;
		String addedModName = null;
		for (var element : baselineMods) {
			JsonObject mod = element.getAsJsonObject().deepCopy();
			String id = mod.get("id").getAsString();
			if ("control".equals(id)) {
				mod.addProperty("version", "0.0.1-synthetic");
				syntheticMods.add(mod);
			} else if (addedModId == null) {
				addedModId = id;
				addedModName = mod.get("name").getAsString();
			} else {
				syntheticMods.add(mod);
			}
		}
		JsonObject syntheticOld = new JsonObject();
		syntheticOld.addProperty("id", "synthetic-old");
		syntheticOld.addProperty("name", "Synthetic Old");
		syntheticOld.addProperty("version", "1.0");
		syntheticMods.add(syntheticOld);
		onDiskBaseline.add("mods", syntheticMods);
		writeTextFile(baselinePath, ConfigStore.GSON.toJson(onDiskBaseline));
		context.runOnClient(c -> control.changeReceipt().init(FabricLoader.getInstance().getConfigDir()));
		ReceiptDiff.Diff syntheticDiff = context.computeOnClient(c -> control.changeReceipt().diff(c));
		String finalAddedModId = addedModId;
		String finalAddedModName = addedModName;
		check("Change Receipt detects an added mod from a synthetic baseline",
				finalAddedModId != null && syntheticDiff.added().stream().anyMatch(mod -> mod.id().equals(finalAddedModId)));
		check("Change Receipt detects a removed mod from a synthetic baseline",
				syntheticDiff.removed().stream().anyMatch(mod -> mod.id().equals("synthetic-old")));
		check("Change Receipt detects an updated mod version from a synthetic baseline",
				syntheticDiff.updated().stream().anyMatch(mod -> mod.id().equals("control")
						&& "0.0.1-synthetic".equals(mod.beforeVersion())
						&& control.modVersion().equals(mod.afterVersion())));
		String syntheticReport = context.computeOnClient(c -> control.changeReceipt().supportReport(c));
		check("synthetic support report lists added, removed and updated mods",
				finalAddedModName != null && syntheticReport.contains("+ " + finalAddedModName)
						&& syntheticReport.contains("synthetic-old")
						&& syntheticReport.contains("0.0.1-synthetic -> " + control.modVersion()));
		context.runOnClient(c -> control.changeReceipt().saveBaseline(c));
		check("baseline restored after synthetic diff test", control.changeReceipt().hasBaseline());

		// Malformed baseline recovery.
		writeTextFile(baselinePath, "{broken");
		context.runOnClient(c -> control.changeReceipt().init(FabricLoader.getInstance().getConfigDir()));
		String recovery = control.changeReceipt().recoveryNotice();
		LOGGER.info("Change Receipt recovery notice: {}", recovery);
		check("malformed baseline is rejected without loading partial data", !control.changeReceipt().hasBaseline());
		check("malformed baseline backs up the file and reports recovery feedback",
				recovery != null && recovery.contains("control-baseline.json.corrupt"));
		check("malformed baseline backup exists on disk",
				Files.exists(FabricLoader.getInstance().getConfigDir().resolve("control-baseline.json.corrupt")));
		ControlHomeScreen recoveryReceipt = openHome(context, ControlPage.RECEIPT);
		check("receipt page shows no baseline after a rejected file", field(recoveryReceipt, "receiptBaseline") == null);
		check("receipt page has a recovery notice while the file is rejected", field(recoveryReceipt, "receiptBaseline") == null
				&& control.changeReceipt().recoveryNotice() != null);
		screenshot(context, "12c-home-receipt-recovery");
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);
		boolean resaved = context.computeOnClient(c -> control.changeReceipt().saveBaseline(c));
		check("baseline can be saved again after malformed-file recovery", resaved && control.changeReceipt().hasBaseline()
				&& control.changeReceipt().recoveryNotice() == null);

		// Read-only mod folder health scan on the Change Receipt page.
		Path modsDir = FabricLoader.getInstance().getGameDir().resolve("mods");
		Path healthJarA = modsDir.resolve("control-health-a.jar");
		Path healthJarB = modsDir.resolve("control-health-b.jar");
		Path healthJarC = modsDir.resolve("control-health-c.jar");
		try {
			try {
				Files.createDirectories(modsDir);
			} catch (IOException e) {
				throw new AssertionError("Could not create test mods folder " + modsDir, e);
			}
			writeSyntheticModJar(healthJarA, "{\"schemaVersion\":1,\"id\":\"health-a\",\"name\":\"Health A\",\"version\":\"1.0.0\",\"environment\":\"server\",\"depends\":{\"health-missing\":\"*\"},\"mixins\":[\"health-a.mixins.json\"]}",
					"assets/control_health/shared.txt", "META-INF/jars/health-nested.jar");
			writeSyntheticModJar(healthJarB, "{\"schemaVersion\":1,\"id\":\"health-a\",\"name\":\"Health A Duplicate\",\"version\":\"1.0.0\"}",
					"assets/control_health/shared.txt");
			writeSyntheticModJar(healthJarC, "{\"schemaVersion\":1,\"id\":\"health-c\",\"name\":\"Health C\",\"environment\":\"server\",\"mixins\":[\"health-c.mixins.json\"]}",
					"assets/control_health/c.txt");
			ControlHomeScreen healthHome = openHome(context, ControlPage.RECEIPT);
			context.waitTicks(2);
			scrollHomeToFieldVisible(context, "healthScanButtonY", 20, 100);
			healthHome = (ControlHomeScreen) screen(context);
			int scanX = intField(healthHome, "healthScanButtonX");
			int scanY = intField(healthHome, "healthScanButtonY");
			int scanW = intField(healthHome, "healthScanButtonW");
			int scanH = intField(healthHome, "healthScanButtonH");
			check("receipt page exposes a mod health scan button", scanW > 50 && scanH >= 16);
			clickAt(context, scanX + scanW / 2.0, scanY + scanH / 2.0);
			context.waitFor(c -> ControlClient.get().modHealth().report() != null
					&& !ControlClient.get().modHealth().isScanning(), 400);
			context.waitTicks(3);
			ModHealthReport healthReport = (ModHealthReport) field(healthHome, "modHealthReport");
			check("mod health scan produces a report", healthReport != null && healthReport == control.modHealth().report());
			check("mod health scan separates installed JARs from loaded mods", healthReport != null
					&& healthReport.jarsScanned() == 3 && healthReport.activeMods() > 0 && healthReport.builtinMods() >= 2
					&& healthReport.summary().contains("JARs installed") && healthReport.summary().contains("mods loaded"));
			String healthText = healthReport == null ? "" : healthReport.toText();
			check("mod health scan finds duplicate ids, missing mixin files, server-only mods and resource overlap",
					healthText.contains("Duplicate mod id") && healthText.contains("health-a.mixins.json")
							&& healthText.contains("Server-only mod") && healthText.contains("assets/control_health/shared.txt"));
			check("mod health scan does not report unverified dependencies as failures",
					!healthText.contains("Required dependency 'health-missing'") && !healthText.contains("missing-lib")
							&& healthText.contains("not loaded in this session")
							&& healthReport != null && healthReport.errors() >= 1 && healthReport.infos() >= 2);
			check("mod health report is sanitized and contains no local paths",
					healthText.contains("Control mod folder health report") && !healthText.contains(modsDir.toString())
							&& !healthText.contains("Player0"));
			check("health card renders scan notes about nested jar entries",
					listField(healthHome, "healthNoteLines").stream().map(String::valueOf)
							.anyMatch(line -> line.contains("Nested jar entries")));
			context.getInput().pressKey(KEY_RIGHT);
			context.waitTicks(2);
			context.getInput().pressKey(KEY_LEFT);
			context.waitTicks(3);
			ModHealthReport preservedHealth = (ModHealthReport) field(healthHome, "modHealthReport");
			check("mod health scan result is preserved when navigating between pages",
					preservedHealth != null && preservedHealth == healthReport);
			scrollHomeToFieldVisible(context, "healthCopyButtonY", 20, 100);
			healthHome = (ControlHomeScreen) screen(context);
			int copyX = intField(healthHome, "healthCopyButtonX");
			int copyY = intField(healthHome, "healthCopyButtonY");
			int copyW = intField(healthHome, "healthCopyButtonW");
			int copyH = intField(healthHome, "healthCopyButtonH");
			check("receipt page exposes a health report copy button", copyW > 50 && copyH >= 16);
			clickAt(context, copyX + copyW / 2.0, copyY + copyH / 2.0);
			context.waitTicks(2);
			String copiedHealth = context.computeOnClient(c -> c.keyboardHandler.getClipboard());
			check("health report copy puts the sanitized report on the clipboard",
					copiedHealth.contains("Control mod folder health report") && copiedHealth.contains("health-a")
							&& !copiedHealth.contains(modsDir.toString()));
			int healthIssueCount = healthReport == null ? 0 : healthReport.issues().size();
			check("synthetic health report has more than six findings", healthIssueCount > 6);
			int expandW = intField(healthHome, "healthExpandButtonW");
			int expandH = intField(healthHome, "healthExpandButtonH");
			check("truncated health findings expose an expand button", expandW > 40 && expandH >= 16);
			scrollHomeToFieldVisible(context, "modHealthCardTop", 24, 100);
			ControlHomeScreen healthScrolled = (ControlHomeScreen) screen(context);
			screenshot(context, "12d-home-receipt-health");
			int collapsedMaxScroll = intField(healthScrolled, "pageMaxScroll");
			scrollHomeToFieldVisible(context, "healthExpandButtonY", 20, 100);
			healthScrolled = (ControlHomeScreen) screen(context);
			int currentExpandX = intField(healthScrolled, "healthExpandButtonX");
			int currentExpandY = intField(healthScrolled, "healthExpandButtonY");
			int currentExpandW = intField(healthScrolled, "healthExpandButtonW");
			int currentExpandH = intField(healthScrolled, "healthExpandButtonH");
			clickAt(context, currentExpandX + currentExpandW / 2.0, currentExpandY + currentExpandH / 2.0);
			context.waitTicks(2);
			check("health findings expand to show all entries", Boolean.TRUE.equals(field(healthScrolled, "healthExpanded")));
			check("expanded health findings add scrollable content", intField(healthScrolled, "pageMaxScroll") > collapsedMaxScroll);
			screenshot(context, "12d-home-receipt-health-expanded");
			scrollHomeToBottom(context, 30);
			screenshot(context, "12d-home-receipt-health-expanded-lower");
			scrollHomeToFieldVisible(context, "healthExpandButtonY", 18, 60);
			ControlHomeScreen healthExpanded = (ControlHomeScreen) screen(context);
			clickAt(context, intField(healthExpanded, "healthExpandButtonX") + intField(healthExpanded, "healthExpandButtonW") / 2.0,
					intField(healthExpanded, "healthExpandButtonY") + intField(healthExpanded, "healthExpandButtonH") / 2.0);
			context.waitTicks(2);
			check("health findings collapse again", Boolean.FALSE.equals(field(healthExpanded, "healthExpanded")));
			scrollHomeToFieldVisible(context, "healthExpandButtonY", 18, 60);
			ControlHomeScreen healthReExpand = (ControlHomeScreen) screen(context);
			clickAt(context, intField(healthReExpand, "healthExpandButtonX") + intField(healthReExpand, "healthExpandButtonW") / 2.0,
					intField(healthReExpand, "healthExpandButtonY") + intField(healthReExpand, "healthExpandButtonH") / 2.0);
			context.waitTicks(2);
			check("health findings re-expand before page switch", Boolean.TRUE.equals(field(healthReExpand, "healthExpanded")));
			context.getInput().pressKey(KEY_RIGHT);
			context.waitTicks(2);
			check("navigating right leaves the Receipt page",
					screen(context) instanceof ControlHomeScreen otherHome && pageOf(otherHome) != ControlPage.RECEIPT);
			long previousHealthVersion = control.modHealth().reportVersion();
			ModHealthReport previousHealthReport = control.modHealth().report();
			check("mod health scan can be requested again", context.computeOnClient(c -> ControlClient.get().modHealth().requestScan()));
			context.waitFor(c -> ControlClient.get().modHealth().reportVersion() > previousHealthVersion
					&& !ControlClient.get().modHealth().isScanning(), 400);
			context.waitTicks(2);
			context.getInput().pressKey(KEY_LEFT);
			context.waitTicks(3);
			ControlHomeScreen healthAfterRescan = (ControlHomeScreen) screen(context);
			check("new health report resets expanded findings when returning to Receipt",
					pageOf(healthAfterRescan) == ControlPage.RECEIPT && Boolean.FALSE.equals(field(healthAfterRescan, "healthExpanded")));
			check("Receipt page adopts the new health report version",
					field(healthAfterRescan, "modHealthReport") == control.modHealth().report()
							&& control.modHealth().report() != previousHealthReport
							&& ((Number) field(healthAfterRescan, "healthReportVersion")).longValue() == control.modHealth().reportVersion());
			context.getInput().pressKey(KEY_ESCAPE);
			context.waitFor(c -> c.screen == null);
		} finally {
			deleteQuietly(healthJarA);
			deleteQuietly(healthJarB);
			deleteQuietly(healthJarC);
		}
	}

	private void captureLayoutVariants(ClientGameTestContext context) {
		context.waitFor(c -> ControlClient.get().currentFeedback() == null, 200);
		int defaultWidth = context.computeOnClient(c -> c.getWindow().getWidth());
		int defaultHeight = context.computeOnClient(c -> c.getWindow().getHeight());
		LOGGER.info("Default test window: {}x{}", defaultWidth, defaultHeight);

		captureScale(context, "layout-854x480-scale1-", 854, 480, 1, ControlPage.TOOLS, ControlPage.MODULES, ControlPage.QUICK_ACTIONS);
		captureScale(context, "layout-854x480-scale2-", 854, 480, 2, ControlPage.TOOLS, ControlPage.MODULES, ControlPage.INSPECTOR);
		captureScale(context, "layout-1280x720-auto-", 1280, 720, 0,
				ControlPage.OVERVIEW, ControlPage.TOOLS, ControlPage.MODULES, ControlPage.INSPECTOR, ControlPage.QUICK_ACTIONS,
				ControlPage.PACK_XRAY, ControlPage.SOUND, ControlPage.PERFORMANCE, ControlPage.RECEIPT,
				ControlPage.SETTINGS, ControlPage.ABOUT);
		captureScale(context, "layout-1280x720-scale1-", 1280, 720, 1, ControlPage.TOOLS, ControlPage.MODULES);
		captureScale(context, "layout-640x360-auto-", 640, 360, 0, ControlPage.TOOLS, ControlPage.RECEIPT, ControlPage.MODULES, ControlPage.QUICK_ACTIONS, ControlPage.SOUND);

		context.getInput().resizeWindow(defaultWidth, defaultHeight);
		context.runOnClient(c -> {
			c.options.guiScale().set(0);
			c.resizeDisplay();
		});
		context.waitTicks(3);
	}

	private void checkResponsiveComparisonAndScroll(ClientGameTestContext context, ControlClient control) {
		int defaultWidth = context.computeOnClient(c -> c.getWindow().getWidth());
		int defaultHeight = context.computeOnClient(c -> c.getWindow().getHeight());
		boolean wasEnabled = control.performanceLabModule().isEnabled();
		if (!wasEnabled) {
			context.runOnClient(c -> ControlClient.get().setModuleEnabled(ControlClient.get().performanceLabModule(), true));
			context.waitTicks(8);
		}
		try {
			// Wide layout: 4-column comparison table at 640x360 (GUI scale auto/1).
			context.getInput().resizeWindow(640, 360);
			context.runOnClient(c -> {
				c.options.guiScale().set(0);
				c.resizeDisplay();
			});
			context.waitTicks(3);
			ControlHomeScreen wide = openHome(context, ControlPage.PERFORMANCE);
			context.waitTicks(2);
			check("wide comparison uses the four-column table", Boolean.FALSE.equals(field(wide, "perfComparisonStacked")));
			check("performance page overflows and shows a scrollbar", intField(wide, "pageMaxScroll") > 0
					&& Boolean.TRUE.equals(field(wide, "scrollbarVisible"))
					&& intField(wide, "scrollbarThumbH") >= 12
					&& intField(wide, "scrollbarThumbH") <= intField(wide, "scrollbarTrackH"));
			int scrollTop = intField(wide, "pageScroll");
			int thumbTop = intField(wide, "scrollbarThumbY");
			scrollHomeToFieldVisible(context, "perfGraphTop", 80, 140);
			screenshot(context, "11h-home-performance-graph-axis");
			scrollHomeToFieldVisible(context, "perfComparisonTop", 110, 140);
			ControlHomeScreen wideComparison = (ControlHomeScreen) screen(context);
			check("mouse wheel scrolls to the comparison table", intField(wideComparison, "pageScroll") > scrollTop
					&& intField(wideComparison, "perfComparisonTop") >= intField(wideComparison, "bodyClipTop")
					&& intField(wideComparison, "perfComparisonTop") < intField(wideComparison, "bodyClipBottom"));
			check("scrollbar thumb moves when scrolled", intField(wideComparison, "scrollbarThumbY") > thumbTop);
			screenshot(context, "11f-home-performance-comparison-wide");
			scrollHomeToBottom(context, 90);
			ControlHomeScreen wideBottom = (ControlHomeScreen) screen(context);
			check("mouse wheel scrolling clamps at the bottom",
					intField(wideBottom, "pageScroll") == intField(wideBottom, "pageMaxScroll"));
			check("scrollbar thumb reaches the track bottom at max scroll",
					intField(wideBottom, "scrollbarThumbY") + intField(wideBottom, "scrollbarThumbH")
							== intField(wideBottom, "scrollbarTrackY") + intField(wideBottom, "scrollbarTrackH"));
			context.runOnClient(c -> {
				if (c.screen != null) {
					for (int i = 0; i < 200; i++) {
						c.screen.mouseScrolled(200.0, 120.0, 0.0, 6.0);
					}
				}
			});
			context.waitTicks(2);
			ControlHomeScreen wideTop = (ControlHomeScreen) screen(context);
			check("mouse wheel scrolling clamps at the top", intField(wideTop, "pageScroll") == 0
					&& intField(wideTop, "scrollbarThumbY") == intField(wideTop, "scrollbarTrackY"));
			context.getInput().pressKey(KEY_ESCAPE);
			context.waitFor(c -> c.screen == null);

			// Narrow layout: 854x480 at GUI scale 2 (427x240 scaled) stacks comparison rows.
			context.getInput().resizeWindow(854, 480);
			context.runOnClient(c -> {
				c.options.guiScale().set(2);
				c.resizeDisplay();
			});
			context.waitTicks(3);
			ControlHomeScreen narrow = openHome(context, ControlPage.PERFORMANCE);
			context.waitTicks(2);
			int scaledWidth = context.computeOnClient(c -> c.getWindow().getGuiScaledWidth());
			check("narrow test viewport is actually narrow", scaledWidth <= 440);
			check("narrow comparison switches to stacked rows", Boolean.TRUE.equals(field(narrow, "perfComparisonStacked")));
			scrollHomeToFieldVisible(context, "perfComparisonTop", 110, 180);
			ControlHomeScreen narrowComparison = (ControlHomeScreen) screen(context);
			check("narrow comparison table is reachable by scrolling",
					intField(narrowComparison, "perfComparisonTop") >= intField(narrowComparison, "bodyClipTop")
							&& intField(narrowComparison, "perfComparisonTop") < intField(narrowComparison, "bodyClipBottom"));
			screenshot(context, "11g-home-performance-comparison-narrow");
			context.getInput().pressKey(KEY_ESCAPE);
			context.waitFor(c -> c.screen == null);

			ControlHomeScreen narrowReceipt = openHome(context, ControlPage.RECEIPT);
			context.waitTicks(2);
			check("narrow receipt page overflows and shows a scrollbar", intField(narrowReceipt, "pageMaxScroll") > 0
					&& Boolean.TRUE.equals(field(narrowReceipt, "scrollbarVisible")));
			scrollHomeToBottom(context, 90);
			ControlHomeScreen narrowReceiptBottom = (ControlHomeScreen) screen(context);
			check("narrow receipt scrolling clamps at the bottom",
					intField(narrowReceiptBottom, "pageScroll") == intField(narrowReceiptBottom, "pageMaxScroll"));
			screenshot(context, "12e-home-receipt-narrow-bottom");
			context.getInput().pressKey(KEY_ESCAPE);
			context.waitFor(c -> c.screen == null);
		} finally {
			context.getInput().resizeWindow(defaultWidth, defaultHeight);
			context.runOnClient(c -> {
				c.options.guiScale().set(0);
				c.resizeDisplay();
			});
			context.waitTicks(3);
			if (!wasEnabled) {
				context.runOnClient(c -> ControlClient.get().setModuleEnabled(ControlClient.get().performanceLabModule(), false));
				context.waitTicks(2);
			}
		}
	}

	private static void scrollHomeToFieldVisible(ClientGameTestContext context, String fieldName, int minVisible, int maxSteps) {
		for (int i = 0; i < maxSteps; i++) {
			int top = context.computeOnClient(c -> {
				if (!(c.screen instanceof ControlHomeScreen home)) {
					return -1;
				}
				return intField(home, fieldName);
			});
			int clipTop = context.computeOnClient(c -> c.screen instanceof ControlHomeScreen home ? intField(home, "bodyClipTop") : 0);
			int clipBottom = context.computeOnClient(c -> c.screen instanceof ControlHomeScreen home ? intField(home, "bodyClipBottom") : 0);
			int targetVisible = Math.min(minVisible, Math.max(24, clipBottom - clipTop - 12));
			if (top >= clipTop && top + targetVisible <= clipBottom) {
				return;
			}
			boolean scrollDown = top > clipBottom - targetVisible;
			context.runOnClient(c -> {
				if (c.screen != null) {
					c.screen.mouseScrolled(5.0, 120.0, 0.0, scrollDown ? -6.0 : 6.0);
				}
			});
			context.waitTicks(1);
		}
	}

	private void captureScale(ClientGameTestContext context, String prefix, int width, int height, int guiScale, ControlPage... pages) {
		context.getInput().resizeWindow(width, height);
		context.runOnClient(c -> {
			c.options.guiScale().set(guiScale);
			c.resizeDisplay();
		});
		context.waitTicks(3);
		for (ControlPage page : pages) {
			openHome(context, page);
			int scaledWidth = context.computeOnClient(c -> c.getWindow().getGuiScaledWidth());
			int scaledHeight = context.computeOnClient(c -> c.getWindow().getGuiScaledHeight());
			LOGGER.info("Layout capture {} page {} window {}x{} scale option {} scaled {}x{}",
					prefix, page, width, height, guiScale, scaledWidth, scaledHeight);
			screenshot(context, prefix + page.name().toLowerCase(Locale.ROOT));
			context.getInput().pressKey(KEY_ESCAPE);
			context.waitFor(c -> c.screen == null);
		}
	}

	private void checkInputScopeInWorld(ClientGameTestContext context, ControlClient control) {
		InputScopeService scope = control.inputScope();

		// Enable Input Scope through Control Home keyboard navigation.
		ControlHomeScreen modules = openHome(context, ControlPage.MODULES);
		context.getInput().typeChars("input");
		context.waitTicks(1);
		checkEquals("module search narrows to Input Scope", "input", searchBoxValue(context));
		check("module search shows only Input Scope", listField(modules, "visibleModules").size() == 1);
		context.getInput().pressKey(KEY_TAB);
		context.waitTicks(1);
		context.getInput().pressKey(KEY_ENTER);
		context.waitTicks(2);
		check("keyboard Enter enables Input Scope",
				control.inputScopeModule().isEnabled() && control.config().inputScopeEnabled && scope.isActive());
		check("enabled Input Scope saved to control.json", ConfigStore.load(control.configPath()).config().inputScopeEnabled);
		screenshot(context, "11-home-modules-input-scope-enabled");
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);

		// Rebound arm hotkey is honored; the old hotkey no longer arms.
		context.runOnClient(c -> ControlClient.get().setHotkey(HotkeyKind.INPUT_SCOPE, InputConstants.getKey("key.keyboard.k")));
		context.runOnClient(c -> scope.clear());
		context.getInput().pressKey(KEY_I);
		context.waitTicks(2);
		check("old arm hotkey no longer arms after rebind", !scope.isArmed());
		context.getInput().pressKey(KEY_K);
		context.waitTicks(2);
		check("rebound arm hotkey arms Input Scope in gameplay", scope.isArmed());
		context.runOnClient(c -> ControlClient.get().setHotkey(HotkeyKind.INPUT_SCOPE, InputConstants.getKey("key.keyboard.i")));
		context.runOnClient(c -> scope.clear());
		context.waitTicks(2);

		// Gameplay Space route.
		context.getInput().pressKey(KEY_I);
		context.waitTicks(1);
		check("arm hotkey I arms Input Scope in gameplay", scope.isArmed());
		context.getInput().holdKey(KEY_SPACE);
		context.waitTicks(2);
		context.getInput().releaseKey(KEY_SPACE);
		context.waitTicks(1);
		InputTrace spaceTrace = scope.lastTrace();
		check("Space gameplay trace recorded",
				spaceTrace != null && spaceTrace.key() == SupportedKey.SPACE && spaceTrace.gameplayContext());
		check("Space gameplay: KEYBOARD_HANDLER observed", hasStage(spaceTrace, InputStage.KEYBOARD_HANDLER));
		check("Space gameplay: GAMEPLAY_KEYMAP observed", hasStage(spaceTrace, InputStage.GAMEPLAY_KEYMAP));
		check("Space gameplay: JUMP_INPUT observed (KeyboardInputMixin active)", hasStage(spaceTrace, InputStage.JUMP_INPUT));
		check("Space gameplay route has 3 observed steps", routeObserved(spaceTrace, 3));
		check("Input Scope overlay visible after gameplay trace", scope.isVisible());
		screenshot(context, "12-input-scope-gameplay-overlay");

		// Gameplay E route opens the inventory and records the final stage.
		context.getInput().pressKey(KEY_I);
		context.waitTicks(1);
		context.getInput().pressKey(KEY_E);
		context.waitForScreen(InventoryScreen.class);
		InputTrace eTrace = scope.lastTrace();
		check("E gameplay trace recorded", eTrace != null && eTrace.key() == SupportedKey.E && eTrace.gameplayContext());
		check("E gameplay: KEYBOARD_HANDLER observed", hasStage(eTrace, InputStage.KEYBOARD_HANDLER));
		check("E gameplay: GAMEPLAY_KEYMAP observed", hasStage(eTrace, InputStage.GAMEPLAY_KEYMAP));
		check("E gameplay: INVENTORY_OPENED observed", hasStage(eTrace, InputStage.INVENTORY_OPENED));
		check("E gameplay route has 3 observed steps", routeObserved(eTrace, 3));
		check("E opens the vanilla inventory screen", screen(context) instanceof InventoryScreen);
		check("Input Scope overlay visible over the inventory screen", scope.isVisible());
		screenshot(context, "13-input-scope-inventory-overlay");

		// Inventory screen routes: screen input path, no gameplay stages.
		context.getInput().pressKey(KEY_I);
		context.waitTicks(1);
		check("arm hotkey works inside the inventory screen", scope.isArmed());
		context.getInput().pressKey(KEY_SPACE);
		context.waitTicks(1);
		InputTrace inventorySpace = scope.lastTrace();
		check("Space in inventory uses the screen context",
				inventorySpace != null && inventorySpace.key() == SupportedKey.SPACE
						&& !inventorySpace.gameplayContext() && "InventoryScreen".equals(inventorySpace.screenContext()));
		check("Space in inventory: KEYBOARD_HANDLER observed", hasStage(inventorySpace, InputStage.KEYBOARD_HANDLER));
		check("Space in inventory: SCREEN_INPUT observed", hasStage(inventorySpace, InputStage.SCREEN_INPUT));
		check("Space in inventory: gameplay stages not observed",
				!hasStage(inventorySpace, InputStage.GAMEPLAY_KEYMAP)
						&& !hasStage(inventorySpace, InputStage.JUMP_INPUT)
						&& !hasStage(inventorySpace, InputStage.INVENTORY_OPENED));
		check("Space in inventory route has 2 observed steps", routeObserved(inventorySpace, 2));
		check("inventory and gameplay routes differ", !routeStages(inventorySpace).equals(routeStages(spaceTrace)));
		screenshot(context, "14-input-scope-inventory-screen-route");

		// Rebind while the inventory screen is open: cached screen handlers must read the live key mapping.
		context.runOnClient(c -> {
			KeybindEntry armEntry = KeybindCollector.collect(c).stream()
					.filter(entry -> "key.control.arm_input_scope".equals(entry.translationKey()))
					.findFirst().orElse(null);
			check("Input Scope arm keybind exists", armEntry != null);
			boolean rebound = KeybindCollector.rebind(c, armEntry, InputConstants.getKey("key.keyboard.k"));
			check("Input Scope arm keybind rebinds to K", rebound);
		});
		context.waitFor(c -> "key.keyboard.k".equals(ControlClient.get().config().inputScopeHotkey), 100);
		check("arm keybind rebind syncs scoped mapping and config",
				"key.keyboard.k".equals(control.inputScopeKeyMapping().saveString())
						&& "key.keyboard.k".equals(control.config().inputScopeHotkey)
						&& "key.keyboard.k".equals(ConfigStore.load(control.configPath()).config().inputScopeHotkey));
		context.runOnClient(c -> scope.clear());
		context.getInput().pressKey(KEY_K);
		context.waitTicks(2);
		check("rebound arm hotkey works inside the open inventory screen", scope.isArmed());
		context.runOnClient(c -> {
			KeybindEntry armEntry = KeybindCollector.collect(c).stream()
					.filter(entry -> "key.control.arm_input_scope".equals(entry.translationKey()))
					.findFirst().orElse(null);
			KeybindCollector.rebind(c, armEntry, InputConstants.getKey("key.keyboard.i"));
			ControlClient.get().syncHotkeysFromMappings();
			scope.clear();
		});
		context.waitTicks(2);
		check("arm keybind restored to I",
				"key.keyboard.i".equals(control.inputScopeKeyMapping().saveString())
						&& "key.keyboard.i".equals(control.config().inputScopeHotkey)
						&& "key.keyboard.i".equals(ConfigStore.load(control.configPath()).config().inputScopeHotkey));

		// A focus change to a nested text-entry field must clear state without another key event.
		context.runOnClient(c -> {
			Screen current = c.screen;
			if (current != null) {
				current.setFocused(findRecipeBook(current));
			}
		});
		context.waitTicks(3);
		check("focus change to recipe book disarms and clears trace without another key event",
				!scope.isArmed() && scope.lastTrace() == null);
		context.runOnClient(c -> {
			if (c.screen != null) {
				c.screen.setFocused(null);
			}
		});
		context.getInput().pressKey(KEY_I);
		context.waitTicks(1);
		check("re-armed after clearing recipe book focus", scope.isArmed());
		context.getInput().pressKey(KEY_E);
		context.waitTicks(1);
		InputTrace inventoryE = scope.lastTrace();
		check("E in inventory uses the screen context",
				inventoryE != null && inventoryE.key() == SupportedKey.E && !inventoryE.gameplayContext()
						&& hasStage(inventoryE, InputStage.SCREEN_INPUT));
		check("E in inventory: gameplay stages not observed",
				!hasStage(inventoryE, InputStage.GAMEPLAY_KEYMAP) && !hasStage(inventoryE, InputStage.INVENTORY_OPENED));
		check("E in inventory route has 2 observed steps", routeObserved(inventoryE, 2));
		context.waitTicks(1);
		check("E closes the inventory screen in vanilla", screen(context) == null);
		context.getInput().pressKey(KEY_E);
		context.waitForScreen(InventoryScreen.class);
		check("E reopens the inventory screen", screen(context) instanceof InventoryScreen);

		// Recipe book search is a nested text-entry field; focus must disarm and block tracing.
		String screenDescription = context.computeOnClient(c -> describeScreen(c.screen));
		LOGGER.info("Inventory screen before recipe book focus: {}", screenDescription);
		context.runOnClient(c -> {
			Screen current = c.screen;
			if (current != null) {
				RecipeBookComponent<?> book = findRecipeBook(current);
				LOGGER.info("Recipe book widget found: {}", book == null ? "null" : book.getClass().getName());
				current.setFocused(book);
				LOGGER.info("Screen focus after recipe book set: {}",
						current.getFocused() == null ? "null" : current.getFocused().getClass().getName());
			}
			ControlClient.get().inputScope().clear();
		});
		check("recipe book focus is classified as text entry", context.computeOnClient(c -> TextEntryGuard.isTextEntry(c.screen)));
		context.getInput().pressKey(KEY_I);
		context.waitTicks(2);
		check("text-entry focus blocks arming inside the inventory", !scope.isArmed() && scope.lastTrace() == null);
		context.getInput().pressKey(KEY_SPACE);
		context.waitTicks(1);
		check("text-entry focus records no screen trace", scope.lastTrace() == null);
		context.runOnClient(c -> {
			if (c.screen != null) {
				c.screen.setFocused(null);
			}
		});
		check("clearing recipe book focus restores normal inventory handling",
				context.computeOnClient(c -> !TextEntryGuard.isTextEntry(c.screen)));
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);

		// Chat via the real gameplay chat key: disarm, drop trace, never record typed text.
		context.getInput().pressKey(KEY_I);
		context.waitTicks(1);
		check("armed before opening chat", scope.isArmed());
		context.getInput().pressKey(KEY_T);
		context.waitForScreen(ChatScreen.class);
		check("chat opens from the gameplay chat key", screen(context) instanceof ChatScreen);
		check("opening chat disarms Input Scope", !scope.isArmed());
		check("opening chat clears trace and overlay", scope.lastTrace() == null && !scope.isVisible());
		check("ChatScreen is classified as text entry", context.computeOnClient(c -> TextEntryGuard.isTextEntry(c.screen)));
		context.getInput().typeChars("testtext");
		context.waitTicks(2);
		check("typing in chat keeps Input Scope disarmed and empty",
				!scope.isArmed() && scope.lastTrace() == null && !scope.isVisible());
		checkEquals("typed text reached the vanilla chat field only", "testtext",
				context.computeOnClient(c -> editBoxValue(c.screen)));
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);

		// A pending gameplay trace is dropped immediately when a text-entry screen opens.
		context.runOnClient(c -> scope.clear());
		context.getInput().pressKey(KEY_I);
		context.waitTicks(1);
		context.getInput().holdKey(KEY_SPACE);
		context.waitTicks(1);
		context.getInput().releaseKey(KEY_SPACE);
		context.waitTicks(1);
		check("gameplay trace exists before chat opens",
				scope.lastTrace() != null && scope.lastTrace().key() == SupportedKey.SPACE);
		context.getInput().pressKey(KEY_T);
		context.waitForScreen(ChatScreen.class);
		check("pending trace is dropped when text entry opens", scope.lastTrace() == null && !scope.isArmed());
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);

		// Auto-disarm after 5 seconds of real time.
		context.runOnClient(c -> scope.clear());
		context.getInput().pressKey(KEY_I);
		context.waitTicks(1);
		check("armed for auto-disarm test", scope.isArmed());
		long disarmDeadline = System.currentTimeMillis() + 5400L;
		context.waitFor(c -> System.currentTimeMillis() >= disarmDeadline, 400);
		context.waitTicks(2);
		check("Input Scope auto-disarms after 5 seconds", !scope.isArmed());
		context.getInput().holdKey(KEY_SPACE);
		context.waitTicks(2);
		context.getInput().releaseKey(KEY_SPACE);
		context.waitTicks(1);
		check("keys after auto-disarm are ignored", scope.lastTrace() == null && !scope.isVisible());

		// Clear trace local action.
		context.getInput().pressKey(KEY_I);
		context.waitTicks(1);
		context.getInput().pressKey(KEY_E);
		context.waitForScreen(InventoryScreen.class);
		check("trace present before clear action", scope.lastTrace() != null);
		boolean cleared = context.computeOnClient(c -> ControlClient.get().actions().run("control.clear_trace"));
		check("clear trace action clears Input Scope", cleared && scope.lastTrace() == null && !scope.isVisible());
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);

		// Disabling the module clears state and ignores the hotkey.
		context.runOnClient(c -> scope.clear());
		context.getInput().pressKey(KEY_I);
		context.waitTicks(1);
		context.getInput().holdKey(KEY_SPACE);
		context.waitTicks(1);
		context.getInput().releaseKey(KEY_SPACE);
		context.waitTicks(1);
		check("trace exists before disabling module", scope.lastTrace() != null);
		context.runOnClient(c -> ControlClient.get().setModuleEnabled(ControlClient.get().inputScopeModule(), false));
		context.waitTicks(2);
		check("disabling Input Scope clears state",
				!scope.isActive() && !scope.isArmed() && scope.lastTrace() == null && !scope.isVisible());
		check("disabling Input Scope is saved",
				!control.config().inputScopeEnabled && !ConfigStore.load(control.configPath()).config().inputScopeEnabled);
		context.getInput().pressKey(KEY_I);
		context.waitTicks(2);
		check("disabled Input Scope ignores the arm hotkey again", !scope.isArmed() && !scope.isVisible());
		context.runOnClient(c -> ControlClient.get().setModuleEnabled(ControlClient.get().inputScopeModule(), true));
		context.waitTicks(1);
		check("re-enabling Input Scope activates it",
				scope.isActive() && control.config().inputScopeEnabled
						&& ConfigStore.load(control.configPath()).config().inputScopeEnabled);
	}

	private void checkResourceReload(ClientGameTestContext context, ControlClient control) {
		InputScopeService scope = control.inputScope();
		int xrayGeneration = PackXrayService.cacheGeneration();
		int soundGeneration = SoundInspectorService.cacheGeneration();
		openHome(context, ControlPage.MODULES);
		CompletableFuture<Void> reloadWithHome = context.computeOnClient(Minecraft::reloadResourcePacks);
		context.waitFor(c -> reloadWithHome.isDone(), 400);
		reloadWithHome.join();
		context.waitFor(c -> c.getOverlay() == null, 400);
		context.waitTicks(3);
		Screen afterReload = screen(context);
		LOGGER.info("Screen after resource reload: {}", afterReload == null ? "null" : afterReload.getClass().getSimpleName());
		check("resource reload keeps the client running with Control loaded", context.computeOnClient(c -> c.player != null && c.level != null));
		if (afterReload instanceof ControlHomeScreen) {
			screenshot(context, "15-home-after-resource-reload");
			context.getInput().pressKey(KEY_ESCAPE);
			context.waitFor(c -> c.screen == null);
		} else {
			context.setScreen(() -> null);
			context.waitFor(c -> c.screen == null);
		}

		CompletableFuture<Void> reloadInGameplay = context.computeOnClient(Minecraft::reloadResourcePacks);
		context.waitFor(c -> reloadInGameplay.isDone(), 400);
		reloadInGameplay.join();
		context.waitFor(c -> c.getOverlay() == null, 400);
		context.waitTicks(3);
		check("resource reload invalidates the Pack X-Ray cache", PackXrayService.cacheGeneration() > xrayGeneration);
		check("resource reload invalidates the Sound Inspector cache", SoundInspectorService.cacheGeneration() > soundGeneration);
		check("Input Scope stays enabled after resource reload", scope.isActive() && control.inputScopeModule().isEnabled());
		context.getInput().pressKey(KEY_F10);
		context.waitForScreen(ControlHomeScreen.class);
		check("Control hotkey still works after resource reload", screen(context) instanceof ControlHomeScreen);
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);
	}

	private void runTitleScreenChecks(ClientGameTestContext context) {
		context.waitFor(c -> c.screen instanceof TitleScreen && c.getOverlay() == null, 400);
		context.waitTicks(3);
		check("disconnect returns to the title screen", screen(context) instanceof TitleScreen);
		ControlClient control = ControlClient.get();
		InputScopeService scope = control.inputScope();
		check("disconnect clears Input Scope armed state and trace",
				!scope.isArmed() && !scope.isVisible() && scope.lastTrace() == null);
		context.getInput().pressKey(KEY_I);
		context.waitTicks(2);
		check("title screen can not arm Input Scope", !scope.isArmed() && !scope.isVisible());
		check("title screen has no stale Input Scope overlay", !scope.isVisible());
		screenshot(context, "16-title-after-disconnect");
		checkOnDiskConfig(context, control, true);
	}

	private void runReconnectChecks(ClientGameTestContext context) {
		context.waitTicks(3);
		Minecraft client = context.computeOnClient(c -> c);
		check("reconnected world loaded", client.player != null && client.level != null);
		ControlClient control = ControlClient.get();
		InputScopeService scope = control.inputScope();
		check("Input Scope remains enabled after reconnect",
				control.config().inputScopeEnabled && control.inputScopeModule().isEnabled() && scope.isActive());
		checkEquals("saved Control hotkey persists across worlds", ControlConfig.DEFAULT_CONTROL_HOTKEY, control.config().controlHotkey);
		checkEquals("saved Input Scope hotkey persists across worlds", ControlConfig.DEFAULT_INPUT_SCOPE_HOTKEY, control.config().inputScopeHotkey);
		checkOnDiskConfig(context, control, true);
		context.getInput().pressKey(KEY_I);
		context.waitTicks(1);
		check("arm hotkey works after reconnect", scope.isArmed());
		context.getInput().pressKey(KEY_E);
		context.waitForScreen(InventoryScreen.class);
		InputTrace trace = scope.lastTrace();
		check("inventory route still observed after reconnect",
				trace != null && trace.key() == SupportedKey.E
						&& hasStage(trace, InputStage.KEYBOARD_HANDLER)
						&& hasStage(trace, InputStage.GAMEPLAY_KEYMAP)
						&& hasStage(trace, InputStage.INVENTORY_OPENED));
		context.getInput().pressKey(KEY_ESCAPE);
		context.waitFor(c -> c.screen == null);
		check("closing inventory returns to gameplay after reconnect", screen(context) == null);
	}

	private void checkOnDiskConfig(ClientGameTestContext context, ControlClient control, boolean enabledExpected) {
		ConfigStore.LoadResult result = ConfigStore.load(control.configPath());
		ControlConfig disk = result.config();
		ControlConfig live = control.config();
		check("control.json exists on disk", Files.exists(control.configPath()));
		check("on-disk config has no recovery message", !result.recovered() && result.message() == null);
		check("on-disk config version matches", disk.configVersion == ControlConfig.CURRENT_VERSION);
		check("on-disk module flags match live config",
				disk.inputScopeEnabled == live.inputScopeEnabled
						&& disk.inspectorEnabled == live.inspectorEnabled
						&& disk.quickActionsEnabled == live.quickActionsEnabled
						&& disk.packXrayEnabled == live.packXrayEnabled
						&& disk.soundInspectorEnabled == live.soundInspectorEnabled
						&& disk.performanceLabEnabled == live.performanceLabEnabled
						&& disk.changeReceiptEnabled == live.changeReceiptEnabled);
		check("on-disk appearance settings match live config",
				disk.accentColor.equals(live.accentColor) && disk.reducedMotion == live.reducedMotion);
		check("on-disk hotkeys match live config",
				disk.controlHotkey.equals(live.controlHotkey) && disk.inputScopeHotkey.equals(live.inputScopeHotkey));
		check("on-disk navigation lists match live config",
				disk.favoriteTools.equals(live.favoriteTools) && disk.sidebarShortcuts.equals(live.sidebarShortcuts));
		if (enabledExpected) {
			check("on-disk config keeps Input Scope enabled", disk.inputScopeEnabled);
		}
	}

	private static ControlHomeScreen openHome(ClientGameTestContext context, ControlPage page) {
		context.runOnClient(c -> ControlClient.get().openHomePage(page));
		context.waitTicks(2);
		Screen screen = screen(context);
		check("Control Home page " + page + " opened", screen instanceof ControlHomeScreen);
		ControlHomeScreen home = (ControlHomeScreen) screen;
		checkEquals("Control Home shows page " + page, page, pageOf(home));
		return home;
	}

	private static Path screenshot(ClientGameTestContext context, String name) {
		Path saved = context.takeScreenshot(TestScreenshotOptions.of(name)
				.disableCounterPrefix()
				.withDestinationDir(screenshotDirectory()));
		LOGGER.info("SCREENSHOT {}", saved.toAbsolutePath());
		return saved;
	}

	private static Path screenshotDirectory() {
		Path gameDir = FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize();
		Path root = gameDir;
		for (int i = 0; i < 3 && root.getParent() != null; i++) {
			root = root.getParent();
		}
		boolean compatRun = FabricLoader.getInstance().isModLoaded("sodium")
				|| FabricLoader.getInstance().isModLoaded("iris")
				|| FabricLoader.getInstance().isModLoaded("immediatelyfast")
				|| FabricLoader.getInstance().isModLoaded("modmenu");
		return root.resolve("artifacts").resolve("phase4").resolve(compatRun ? "compat-screenshots" : "screenshots");
	}

	private static String expectedWindowLabel(double seconds) {
		if (seconds <= 0.0) {
			return "no samples yet";
		}
		if (seconds < 0.995) {
			return String.format(Locale.ROOT, "last %.2f s", seconds);
		}
		if (seconds < 9.95) {
			return String.format(Locale.ROOT, "last %.1f s", seconds);
		}
		return "last " + Math.round(seconds) + " s";
	}

	private static boolean fpsClose(double labFps, int minecraftFps) {
		double expected = Math.max(0, minecraftFps);
		if (expected <= 0.0 || !Double.isFinite(labFps)) {
			return false;
		}
		return Math.abs(labFps - expected) <= Math.max(4.0, expected * 0.15);
	}

	private static void clickAt(ClientGameTestContext context, double x, double y) {
		context.runOnClient(c -> {
			if (c.screen != null) {
				c.screen.mouseClicked(new MouseButtonEvent(x, y, new MouseButtonInfo(0, 0)), false);
			}
		});
		context.waitTicks(1);
	}

	private static int intField(Object target, String name) {
		return ((Number) field(target, name)).intValue();
	}

	private static byte[] fourColorPng() {
		BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		int[] colors = {0xFFFF3B30, 0xFF34C759, 0xFF0A84FF, 0xFFFFD60A};
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				int index = (y >= 8 ? 2 : 0) + (x >= 8 ? 1 : 0);
				image.setRGB(x, y, colors[index]);
			}
		}
		try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			ImageIO.write(image, "png", out);
			return out.toByteArray();
		} catch (IOException e) {
			throw new AssertionError("Could not create the four-color test texture", e);
		}
	}

	private static void checkPreviewRenderedPixels(ClientGameTestContext context, ControlHomeScreen home, Path screenshotPath) {
		int boxX = intField(home, "xrayPreviewBoxX");
		int boxY = intField(home, "xrayPreviewBoxY");
		int boxW = intField(home, "xrayPreviewBoxW");
		int boxH = intField(home, "xrayPreviewBoxH");
		int clipTop = intField(home, "bodyClipTop");
		int clipBottom = intField(home, "bodyClipBottom");
		check("Pack X-Ray preview box is visible in the content area",
				boxW >= 30 && boxH >= 30 && boxX >= 0 && boxY >= clipTop && boxY + boxH <= clipBottom);
		int guiW = context.computeOnClient(c -> c.screen.width);
		int guiH = context.computeOnClient(c -> c.screen.height);
		BufferedImage shot;
		try {
			shot = ImageIO.read(screenshotPath.toFile());
		} catch (IOException e) {
			throw new AssertionError("Could not read Pack X-Ray screenshot " + screenshotPath, e);
		}
		check("Pack X-Ray screenshot is readable", shot != null && shot.getWidth() > 0 && shot.getHeight() > 0);
		double scaleX = shot.getWidth() / (double) guiW;
		double scaleY = shot.getHeight() / (double) guiH;
		int[][] centers = {{0, 0}, {1, 0}, {0, 1}, {1, 1}};
		int[][] expected = {{255, 59, 48}, {52, 199, 89}, {10, 132, 255}, {255, 214, 10}};
		String[] labels = {"top-left red", "top-right green", "bottom-left blue", "bottom-right yellow"};
		java.util.Set<Integer> quantized = new java.util.HashSet<>();
		for (int i = 0; i < centers.length; i++) {
			double fx = centers[i][0] == 0 ? 0.25 : 0.75;
			double fy = centers[i][1] == 0 ? 0.25 : 0.75;
			int px = (int) Math.round((boxX + boxW * fx) * scaleX);
			int py = (int) Math.round((boxY + boxH * fy) * scaleY);
			int r = 0;
			int g = 0;
			int b = 0;
			int samples = 0;
			for (int dy = -1; dy <= 1; dy++) {
				for (int dx = -1; dx <= 1; dx++) {
					int sx = Math.max(0, Math.min(shot.getWidth() - 1, px + dx));
					int sy = Math.max(0, Math.min(shot.getHeight() - 1, py + dy));
					int rgb = shot.getRGB(sx, sy);
					r += (rgb >> 16) & 0xFF;
					g += (rgb >> 8) & 0xFF;
					b += rgb & 0xFF;
					samples++;
				}
			}
			r /= samples;
			g /= samples;
			b /= samples;
			check("Pack X-Ray preview renders " + labels[i] + " pixels at " + px + "," + py + " (rgb " + r + "," + g + "," + b + ")",
					Math.abs(r - expected[i][0]) <= 30 && Math.abs(g - expected[i][1]) <= 30 && Math.abs(b - expected[i][2]) <= 30);
			quantized.add(((r / 32) << 16) | ((g / 32) << 8) | (b / 32));
		}
		check("Pack X-Ray preview screenshot has four distinct rendered colors", quantized.size() == 4);
	}

	private static void check(String name, boolean condition) {
		if (!condition) {
			throw new AssertionError("CHECK FAILED: " + name);
		}
		LOGGER.info("CHECK PASS: {}", name);
	}

	private static void checkEquals(String name, Object expected, Object actual) {
		if (expected == null ? actual != null : !expected.equals(actual)) {
			throw new AssertionError("CHECK FAILED: " + name + " (expected=" + expected + ", actual=" + actual + ")");
		}
		LOGGER.info("CHECK PASS: {}", name);
	}

	private static boolean hasKeyMapping(Minecraft client, String translationKey, String boundKey) {
		for (KeyMapping mapping : client.options.keyMappings) {
			if (translationKey.equals(mapping.getName()) && boundKey.equals(mapping.saveString())) {
				return true;
			}
		}
		return false;
	}

	private static boolean hasStage(InputTrace trace, InputStage stage) {
		return trace != null && trace.hasStage(stage);
	}

	private static boolean routeObserved(InputTrace trace, int expectedSteps) {
		if (trace == null) {
			return false;
		}
		List<RouteStep> route = trace.route();
		if (route.size() != expectedSteps) {
			return false;
		}
		for (RouteStep step : route) {
			if (!step.observed()) {
				return false;
			}
		}
		return true;
	}

	private static List<InputStage> routeStages(InputTrace trace) {
		List<InputStage> stages = new ArrayList<>();
		for (RouteStep step : trace.route()) {
			stages.add(step.stage());
		}
		return stages;
	}

	private static Screen screen(ClientGameTestContext context) {
		return context.computeOnClient(c -> c.screen);
	}

	private static ControlPage pageOf(ControlHomeScreen home) {
		return (ControlPage) field(home, "page");
	}

	private static String searchBoxValue(ClientGameTestContext context) {
		return context.computeOnClient(c -> editBoxValue(c.screen));
	}

	private static String editBoxValue(Screen screen) {
		EditBox box = editBox(screen);
		return box == null ? null : box.getValue();
	}

	private static EditBox editBox(Screen screen) {
		if (screen == null) {
			return null;
		}
		return findEditBox(screen.children(), 0);
	}

	private static EditBox findEditBox(List<? extends GuiEventListener> children, int depth) {
		if (children == null || depth > 4) {
			return null;
		}
		for (GuiEventListener child : children) {
			if (child instanceof EditBox box) {
				return box;
			}
			if (child instanceof ContainerEventHandler container) {
				EditBox found = findEditBox(container.children(), depth + 1);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private static String describeScreen(Screen s) {
		if (s == null) {
			return "null";
		}
		List<String> childClasses = new ArrayList<>();
		for (GuiEventListener child : s.children()) {
			childClasses.add(child.getClass().getName());
		}
		GuiEventListener focused = s.getFocused();
		return s.getClass().getName() + " children=" + childClasses + " focused="
				+ (focused == null ? "null" : focused.getClass().getName());
	}

	private static RecipeBookComponent<?> findRecipeBook(Screen screen) {
		return findRecipeBook(screen.children(), 0);
	}

	private static RecipeBookComponent<?> findRecipeBook(List<? extends GuiEventListener> children, int depth) {
		if (children == null || depth > 4) {
			return null;
		}
		for (GuiEventListener child : children) {
			if (child instanceof RecipeBookComponent<?> book) {
				return book;
			}
			if (child instanceof ContainerEventHandler container) {
				RecipeBookComponent<?> found = findRecipeBook(container.children(), depth + 1);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private static List<?> listField(Object target, String name) {
		Object value = field(target, name);
		if (!(value instanceof List<?> list)) {
			throw new AssertionError("Field " + name + " is not a list");
		}
		return list;
	}

	private static Object field(Object target, String name) {
		if (target == null) {
			throw new AssertionError("Cannot read field " + name + " from null");
		}
		try {
			Field field = target.getClass().getDeclaredField(name);
			field.setAccessible(true);
			return field.get(target);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Cannot read field " + name + " from " + target.getClass().getName(), e);
		}
	}

	private static String toolId(Object tool) {
		return (String) field(tool, "id");
	}

	private static String paletteTitle(Object result) {
		return (String) paletteAccessor(result, "title");
	}

	private static String paletteCategory(Object result) {
		return (String) paletteAccessor(result, "category");
	}

	private static Object paletteAccessor(Object result, String name) {
		try {
			Method method = result.getClass().getDeclaredMethod(name);
			method.setAccessible(true);
			return method.invoke(result);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Cannot read palette result " + name, e);
		}
	}

	private static boolean paletteContains(List<?> results, String title, String category) {
		for (Object result : results) {
			if (title.equals(paletteTitle(result)) && category.equals(paletteCategory(result))) {
				return true;
			}
		}
		return false;
	}

	private static boolean paletteContainsPrefix(List<?> results, String titlePrefix, String category) {
		for (Object result : results) {
			if (paletteTitle(result).startsWith(titlePrefix) && category.equals(paletteCategory(result))) {
				return true;
			}
		}
		return false;
	}

	private static int paletteIndexOf(List<?> results, String title, String category) {
		for (int i = 0; i < results.size(); i++) {
			Object result = results.get(i);
			if (title.equals(paletteTitle(result)) && category.equals(paletteCategory(result))) {
				return i;
			}
		}
		return 0;
	}

	private static String readTextFile(Path path) {
		try {
			return Files.readString(path, StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new AssertionError("Could not read " + path, e);
		}
	}

	private static void writeTextFile(Path path, String text) {
		try {
			Files.writeString(path, text, StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new AssertionError("Could not write " + path, e);
		}
	}

	private static void deleteQuietly(Path path) {
		try {
			Files.deleteIfExists(path);
		} catch (IOException ignored) {
			// Best-effort cleanup of synthetic test jars.
		}
	}

	private static void writeSyntheticModJar(Path path, String fabricJson, String... resourcePaths) {
		try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(path))) {
			out.putNextEntry(new ZipEntry("fabric.mod.json"));
			out.write(fabricJson.getBytes(StandardCharsets.UTF_8));
			out.closeEntry();
			for (String resourcePath : resourcePaths) {
				out.putNextEntry(new ZipEntry(resourcePath));
				out.write(new byte[] {1, 2, 3});
				out.closeEntry();
			}
		} catch (IOException e) {
			throw new AssertionError("Could not write synthetic mod jar " + path, e);
		}
	}

	private static void scrollHomeToBottom(ClientGameTestContext context, int steps) {
		context.runOnClient(c -> {
			if (c.screen != null) {
				for (int i = 0; i < steps; i++) {
					c.screen.mouseScrolled(5.0, 120.0, 0.0, -6.0);
				}
			}
		});
		context.waitTicks(2);
	}
}
