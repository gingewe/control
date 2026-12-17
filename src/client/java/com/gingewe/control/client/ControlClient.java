package com.gingewe.control.client;

import com.gingewe.control.actions.ActionSpec;
import com.gingewe.control.actions.QuickActionRegistry;
import com.gingewe.control.config.ConfigStore;
import com.gingewe.control.config.ControlConfig;
import com.gingewe.control.config.HotkeyPreference;
import com.gingewe.control.config.KeyNames;
import com.gingewe.control.input.InputScopeService;
import com.gingewe.control.module.ControlModule;
import com.gingewe.control.module.ModuleRegistry;
import com.gingewe.control.theme.AccentPalette;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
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
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Function;

public final class ControlClient implements ClientModInitializer {
	public static final String MOD_ID = "control";
	private static final Logger LOGGER = LoggerFactory.getLogger("Control");
	private static ControlClient instance;

	private ControlConfig config;
	private String configNotice;
	private Path configPath;
	private boolean hotkeysApplied;

	private KeyMapping controlKeyMapping;
	private KeyMapping inputScopeKeyMapping;

	private final InputScopeService inputScope = new InputScopeService();
	private final QuickActionRegistry actions = new QuickActionRegistry();
	private final PerformanceLabService performanceLab = new PerformanceLabService();
	private final ChangeReceiptService changeReceipt = new ChangeReceiptService();
	private final ModHealthService modHealth = new ModHealthService();
	private ModuleRegistry modules;
	private ToggleableModule inputScopeModule;
	private ToggleableModule inspectorModule;
	private ToggleableModule quickActionsModule;
	private ToggleableModule packXrayModule;
	private ToggleableModule soundInspectorModule;
	private ToggleableModule performanceLabModule;
	private ToggleableModule changeReceiptModule;
	private final Set<Screen> observedScreens = Collections.newSetFromMap(new WeakHashMap<>());
	private boolean wasScreenOpen;
	private int syncTickCounter;

	private String feedbackMessage;
	private long feedbackUntilMillis;

	public static ControlClient getOrNull() {
		return instance;
	}

	public static ControlClient get() {
		if (instance == null) {
			throw new IllegalStateException("Control client is not initialized");
		}
		return instance;
	}

	@Override
	public void onInitializeClient() {
		instance = this;
		configPath = FabricLoader.getInstance().getConfigDir().resolve("control.json");
		ConfigStore.LoadResult result = ConfigStore.load(configPath, ConfigStore.GSON);
		config = result.config();
		configNotice = result.message();
		if (result.message() != null) {
			LOGGER.warn("Control config: {}", result.message());
		}
		performanceLab.init(FabricLoader.getInstance().getConfigDir());
		changeReceipt.init(FabricLoader.getInstance().getConfigDir());
		modHealth.init(FabricLoader.getInstance().getGameDir());

		inputScopeModule = new ToggleableModule("input_scope", "Input Scope",
				"Experimental input tracer. Arm, then press Space, E, F or Q; auto-disarms after 5 s; ignores text entry.",
				true, config.inputScopeEnabled, inputScope::setActive);
		inspectorModule = new ToggleableModule("inspector", "Inspector",
				"Inspects screens, keybind origins and conflicts, and can rebind one key at a time without touching others.",
				false, config.inspectorEnabled, null);
		quickActionsModule = new ToggleableModule("quick_actions", "Quick Actions",
				"Searchable palette for Control pages, vanilla settings screens, keybinds, installed mod metadata and local actions.",
				false, config.quickActionsEnabled, null);
		packXrayModule = new ToggleableModule("pack_xray", "Pack X-Ray",
				"Resource-pack models and textures for the targeted block: winning pack, overridden candidates and previews. Never reads hidden world data.",
				true, config.packXrayEnabled, null);
		performanceLabModule = new ToggleableModule("performance_lab", "Performance Lab",
				"Opt-in local FPS, frame-time, tick and memory measurements with manual benchmark sessions and before/after comparison.",
				false, config.performanceLabEnabled, null);
		soundInspectorModule = new ToggleableModule("sound_inspector", "Sound Inspector",
				"Inspects sound event definitions, sound files and pack layers, previews events, and adjusts vanilla channel volumes.",
				false, config.soundInspectorEnabled, null);
		changeReceiptModule = new ToggleableModule("change_receipt", "Change Receipt",
				"Saves a local baseline of installed mod versions and supported Minecraft settings, explains what differs later, and scans local mod folder metadata read-only.",
				false, config.changeReceiptEnabled, null);

		modules = new ModuleRegistry();
		modules.register(inputScopeModule);
		modules.register(inspectorModule);
		modules.register(quickActionsModule);
		modules.register(packXrayModule);
		modules.register(soundInspectorModule);
		modules.register(performanceLabModule);
		modules.register(changeReceiptModule);
		inputScope.setActive(config.inputScopeEnabled);
		performanceLab.setActive(config.performanceLabEnabled);

		controlKeyMapping = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.control.open_menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F10, KeyMapping.Category.MISC));
		inputScopeKeyMapping = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.control.arm_input_scope", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, KeyMapping.Category.MISC));

		registerActions();
		registerCommands();
		registerResourceReloadListener();

		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "input_scope_overlay"), (guiGraphics, tickCounter) -> {
			Minecraft client = Minecraft.getInstance();
			if (client.screen != null || client.player == null || client.level == null) {
				return;
			}
			if (!inputScopeModule.isEnabled() || !inputScope.isVisible()) {
				return;
			}
			InputScopeOverlayRenderer.render(guiGraphics, inputScope, Util.getMillis());
		});
		ScreenEvents.AFTER_INIT.register(this::onScreenInit);
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (!performanceLab.isActive()) {
				return;
			}
			if (isGameplay(client)) {
				performanceLab.onTickStart(Util.getNanos());
			} else {
				performanceLab.onTickSkipped();
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(this::onEndTick);
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			performanceLab.onClientStopping();
			modHealth.shutdown();
			PackXrayTextureCache.clear(client);
			saveConfig();
		});
	}

	private void registerResourceReloadListener() {
		ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(
				new SimpleSynchronousResourceReloadListener() {
					@Override
					public Identifier getFabricId() {
						return Identifier.fromNamespaceAndPath(MOD_ID, "pack_xray_cache");
					}

					@Override
					public void onResourceManagerReload(ResourceManager manager) {
						PackXrayService.clearCache();
						PackXrayTextureCache.clear(Minecraft.getInstance());
						SoundInspectorService.clearCache();
						KeybindOriginResolver.clearCache();
					}
				});
	}

	private void registerCommands() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> {
			var root = ClientCommandManager.literal("control")
					.executes(context -> {
						openFromCommand(ControlPage.OVERVIEW);
						return 1;
					});
			var open = ClientCommandManager.literal("open")
					.executes(context -> {
						openFromCommand(ControlPage.OVERVIEW);
						return 1;
					});
			for (ControlPage candidate : ControlPage.values()) {
				String key = candidate.name().toLowerCase(Locale.ROOT);
				final ControlPage page = candidate;
				open.then(ClientCommandManager.literal(key).executes(context -> {
					openFromCommand(page);
					return 1;
				}));
			}
			open.then(ClientCommandManager.literal("actions").executes(context -> {
				openFromCommand(ControlPage.QUICK_ACTIONS);
				return 1;
			}));
			open.then(ClientCommandManager.literal("xray").executes(context -> {
				openFromCommand(ControlPage.PACK_XRAY);
				return 1;
			}));
			open.then(ClientCommandManager.literal("packxray").executes(context -> {
				openFromCommand(ControlPage.PACK_XRAY);
				return 1;
			}));
			open.then(ClientCommandManager.literal("perf").executes(context -> {
				openFromCommand(ControlPage.PERFORMANCE);
				return 1;
			}));
			open.then(ClientCommandManager.literal("sounds").executes(context -> {
				openFromCommand(ControlPage.SOUND);
				return 1;
			}));
			open.then(ClientCommandManager.literal("mixer").executes(context -> {
				openFromCommand(ControlPage.SOUND);
				return 1;
			}));
			open.then(ClientCommandManager.literal("diagnostics").executes(context -> {
				openFromCommand(ControlPage.RECEIPT);
				return 1;
			}));
			open.then(ClientCommandManager.literal("health").executes(context -> {
				openFromCommand(ControlPage.RECEIPT);
				return 1;
			}));
			open.then(ClientCommandManager.literal("mod_health").executes(context -> {
				openFromCommand(ControlPage.RECEIPT);
				return 1;
			}));
			open.then(ClientCommandManager.literal("change_receipt").executes(context -> {
				openFromCommand(ControlPage.RECEIPT);
				return 1;
			}));
			root.then(open);
			dispatcher.register(root);
		});
	}

	private void openFromCommand(ControlPage page) {
		Minecraft client = Minecraft.getInstance();
		client.setScreen(new ControlHomeScreen(null, page));
		setFeedback("Opened Control: " + page.title() + ".");
	}

	private static boolean isGameplay(Minecraft client) {
		return client != null && client.screen == null && client.player != null && client.level != null;
	}

	/**
	 * Called at the start of every rendered frame by GameRendererMixin. Runs once
	 * per frame even when another mod throttles or caches HUD callbacks.
	 */
	public void onRenderFrame() {
		if (!performanceLab.isActive()) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (isGameplay(client)) {
			performanceLab.onFrame(Util.getNanos());
		} else {
			performanceLab.onFrameSkipped();
		}
	}

	private void onEndTick(Minecraft client) {
		if (performanceLab.isActive()) {
			if (isGameplay(client)) {
				performanceLab.onTickEnd(Util.getNanos());
			} else {
				performanceLab.onTickSkipped();
				performanceLab.onFrameSkipped();
			}
		}
		if (!hotkeysApplied && client.options != null) {
			applyConfigHotkeys();
		}
		if (!hotkeysApplied) {
			return;
		}
		long now = Util.getMillis();
		if (inputScope.isActive()) {
			inputScope.tick(now);
			if (client.player == null || client.level == null) {
				// Leaving a world or returning to a menu drops armed state and any pending or last trace.
				inputScope.clear();
			} else if (inputScope.isVisible() && client.screen != null && TextEntryGuard.isTextEntry(client.screen)) {
				// A focus change can turn an ordinary screen into a text-entry screen without reopening it.
				inputScope.clear();
			}
		}
		boolean screenOpen = client.screen != null;
		if ((wasScreenOpen && !screenOpen) || (syncTickCounter++ % 20 == 0)) {
			syncHotkeysFromMappings();
		}
		wasScreenOpen = screenOpen;
		if (client.screen == null && client.level != null && client.player != null) {
			while (controlKeyMapping.consumeClick()) {
				openHomePage(ControlPage.OVERVIEW);
				return;
			}
			while (inputScopeKeyMapping.consumeClick()) {
				if (inputScopeModule.isEnabled()) {
					armInputScope(now);
				}
			}
		} else {
			drain(controlKeyMapping);
			drain(inputScopeKeyMapping);
		}
	}

	private static void drain(KeyMapping mapping) {
		while (mapping.consumeClick()) {
			// discard queued clicks while a screen is open
		}
	}

	public void syncHotkeysFromMappings() {
		boolean changed = false;
		String controlKey = controlKeyMapping.saveString();
		if (!controlKey.equals(config.controlHotkey) && !"key.keyboard.unknown".equals(controlKey)) {
			config.controlHotkey = controlKey;
			changed = true;
		}
		String scopeKey = inputScopeKeyMapping.saveString();
		if (!scopeKey.equals(config.inputScopeHotkey) && !"key.keyboard.unknown".equals(scopeKey)) {
			config.inputScopeHotkey = scopeKey;
			changed = true;
		}
		if (changed) {
			saveConfig();
		}
	}

	private void applyConfigHotkeys() {
		// options.txt is authoritative for custom bindings changed in vanilla Key Binds;
		// otherwise keep the saved Control binding (including legacy H/O bindings).
		String chosenControl = HotkeyPreference.choose(controlKeyMapping.saveString(), config.controlHotkey,
				ControlConfig.DEFAULT_CONTROL_HOTKEY);
		String chosenScope = HotkeyPreference.choose(inputScopeKeyMapping.saveString(), config.inputScopeHotkey,
				ControlConfig.DEFAULT_INPUT_SCOPE_HOTKEY);
		InputConstants.Key controlKey = parseKey(chosenControl, ControlConfig.DEFAULT_CONTROL_HOTKEY);
		InputConstants.Key scopeKey = parseKey(chosenScope, ControlConfig.DEFAULT_INPUT_SCOPE_HOTKEY);
		boolean changed = !controlKey.getName().equals(config.controlHotkey)
				|| !scopeKey.getName().equals(config.inputScopeHotkey);
		controlKeyMapping.setKey(controlKey);
		inputScopeKeyMapping.setKey(scopeKey);
		KeyMapping.resetMapping();
		config.controlHotkey = controlKey.getName();
		config.inputScopeHotkey = scopeKey.getName();
		hotkeysApplied = true;
		if (changed) {
			saveConfig();
		}
	}

	private static InputConstants.Key parseKey(String name, String fallback) {
		try {
			InputConstants.Key key = InputConstants.getKey(KeyNames.sanitize(name, fallback));
			if (key.equals(InputConstants.UNKNOWN)) {
				return InputConstants.getKey(fallback);
			}
			return key;
		} catch (RuntimeException e) {
			return InputConstants.getKey(fallback);
		}
	}

	private void onScreenInit(Minecraft client, Screen screen, int scaledWidth, int scaledHeight) {
		if (screen instanceof ControlHomeScreen) {
			inputScope.disarm();
			return;
		}
		if (client.player == null || client.level == null) {
			// Title screen, world selection, options and other menus outside a world never trace.
			return;
		}
		if (!observedScreens.add(screen)) {
			return;
		}
		long now = Util.getMillis();
		boolean textEntry = TextEntryGuard.isTextEntry(screen);
		inputScope.onScreenOpened(now, screen.getClass().getSimpleName(), screen instanceof InventoryScreen, textEntry);
		ScreenKeyboardEvents.beforeKeyPress(screen).register((currentScreen, keyEvent) -> {
			if (!inputScopeModule.isEnabled()) {
				return;
			}
			if (TextEntryGuard.isTextEntry(currentScreen)) {
				inputScope.clear();
				return;
			}
			InputConstants.Key scopeKey = parseKey(inputScopeKeyMapping.saveString(), "key.keyboard.unknown");
			if (scopeKey.getType() == InputConstants.Type.KEYSYM && keyEvent.key() == scopeKey.getValue()) {
				armInputScope(Util.getMillis());
			}
			inputScope.onScreenKeyPressed(Util.getMillis(), keyEvent.key(), currentScreen.getClass().getSimpleName());
		});
		ScreenEvents.afterRender(screen).register((currentScreen, guiGraphics, mouseX, mouseY, tickDelta) -> {
			if (!inputScopeModule.isEnabled() || !inputScope.isVisible()) {
				return;
			}
			if (TextEntryGuard.isTextEntry(currentScreen)) {
				inputScope.clear();
				return;
			}
			InputScopeOverlayRenderer.render(guiGraphics, inputScope, Util.getMillis());
		});
	}

	public void onKeyboardHandlerPress(int keyCode, Screen currentScreen) {
		if (!inputScopeModule.isEnabled() || !inputScope.isArmed()) {
			return;
		}
		if (currentScreen instanceof ControlHomeScreen) {
			return;
		}
		boolean textEntry = currentScreen != null && TextEntryGuard.isTextEntry(currentScreen);
		String label = currentScreen == null ? null : currentScreen.getClass().getSimpleName();
		inputScope.onKeyPress(Util.getMillis(), keyCode, label, textEntry);
	}

	public void onGameplayKeymap(int keyCode) {
		if (!inputScopeModule.isEnabled() || !inputScope.isArmed()) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (client.screen != null) {
			return;
		}
		inputScope.onGameplayKeymap(Util.getMillis(), keyCode);
	}

	public void onKeyboardInputTick() {
		if (!inputScopeModule.isEnabled() || !inputScope.isArmed()) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (client.screen != null || client.player == null || client.level == null) {
			return;
		}
		if (client.options.keyJump.isDown()) {
			inputScope.onJumpInput(Util.getMillis());
		}
	}

	public void armInputScope(long now) {
		if (!inputScopeModule.isEnabled()) {
			setFeedback("Input Scope is disabled. Enable it in Control modules.");
			return;
		}
		if (inputScope.arm(now)) {
			setFeedback("Input Scope armed for 5 s. Press Space, E, F or Q.");
		}
	}

	public void setHotkey(HotkeyKind kind, InputConstants.Key key) {
		if (key == null || key.equals(InputConstants.UNKNOWN)) {
			return;
		}
		KeyMapping mapping = kind == HotkeyKind.CONTROL_HOME ? controlKeyMapping : inputScopeKeyMapping;
		mapping.setKey(key);
		KeyMapping.resetMapping();
		Minecraft client = Minecraft.getInstance();
		if (client != null && client.options != null) {
			client.options.save();
		}
		if (kind == HotkeyKind.CONTROL_HOME) {
			config.controlHotkey = key.getName();
		} else {
			config.inputScopeHotkey = key.getName();
		}
		saveConfig();
		setFeedback("Hotkey saved: " + key.getDisplayName().getString());
	}

	public void setAccentColor(String key) {
		config.accentColor = AccentPalette.sanitize(key);
		saveConfig();
	}

	public void cycleAccentColor() {
		AccentPalette next = AccentPalette.fromKey(config.accentColor).next();
		config.accentColor = next.key();
		saveConfig();
		setFeedback("Accent color: " + next.label());
	}

	public void setReducedMotion(boolean reduced) {
		config.reducedMotion = reduced;
		saveConfig();
	}

	public boolean isToolFavorite(String toolId) {
		return toolId != null && config.favoriteTools.contains(toolId);
	}

	public void toggleToolFavorite(String toolId) {
		if (toolId == null || !ControlConfig.KNOWN_TOOLS.contains(toolId)) {
			return;
		}
		if (!config.favoriteTools.remove(toolId)) {
			if (config.favoriteTools.size() < ControlConfig.MAX_FAVORITE_TOOLS) {
				config.favoriteTools.add(toolId);
			}
		}
		saveConfig();
	}

	public boolean isSidebarShortcut(String toolId) {
		return toolId != null && config.sidebarShortcuts.contains(toolId);
	}

	public void toggleSidebarShortcut(String toolId) {
		if (toolId == null || !ControlConfig.KNOWN_TOOLS.contains(toolId)) {
			return;
		}
		if (!config.sidebarShortcuts.remove(toolId)) {
			if (config.sidebarShortcuts.size() < ControlConfig.MAX_SIDEBAR_SHORTCUTS) {
				config.sidebarShortcuts.add(toolId);
			}
		}
		saveConfig();
	}

	public void openHomePage(ControlPage page) {
		Minecraft client = Minecraft.getInstance();
		Screen current = client.screen;
		Screen previous = current instanceof ControlHomeScreen home ? home.previousScreen() : current;
		clearFeedback();
		client.setScreen(new ControlHomeScreen(previous, page));
	}

	public boolean openModConfig(String modId, Screen parent) {
		if (!ModMenuIntegration.available()) {
			setFeedback("Mod Menu is not installed.");
			return false;
		}
		try {
			Screen screen = ModMenuIntegration.createConfigScreen(modId, parent);
			if (screen != null) {
				Minecraft.getInstance().setScreen(screen);
				return true;
			}
		} catch (Throwable t) {
			LOGGER.warn("Mod config screen for {} could not be opened", modId, t);
		}
		setFeedback("No config screen is available for " + modId + ".");
		return false;
	}

	public void toggleModule(ControlModule module) {
		setModuleEnabled(module, !module.isEnabled());
	}

	public void setModuleEnabled(ControlModule module, boolean enabled) {
		module.setEnabled(enabled);
		if (module == inputScopeModule) {
			config.inputScopeEnabled = enabled;
		} else if (module == inspectorModule) {
			config.inspectorEnabled = enabled;
		} else if (module == quickActionsModule) {
			config.quickActionsEnabled = enabled;
		} else if (module == packXrayModule) {
			config.packXrayEnabled = enabled;
		} else if (module == soundInspectorModule) {
			config.soundInspectorEnabled = enabled;
		} else if (module == performanceLabModule) {
			config.performanceLabEnabled = enabled;
			performanceLab.setActive(enabled);
		} else if (module == changeReceiptModule) {
			config.changeReceiptEnabled = enabled;
		}
		saveConfig();
	}

	public boolean saveConfig() {
		boolean saved = ConfigStore.save(configPath, config, ConfigStore.GSON);
		if (!saved) {
			LOGGER.warn("Could not save Control config to {}", configPath);
		}
		return saved;
	}

	public void setFeedback(String message) {
		this.feedbackMessage = message;
		this.feedbackUntilMillis = Util.getMillis() + 3000L;
	}

	public void clearFeedback() {
		this.feedbackMessage = null;
		this.feedbackUntilMillis = 0L;
	}

	public String currentFeedback() {
		if (feedbackMessage == null || Util.getMillis() > feedbackUntilMillis) {
			return null;
		}
		return feedbackMessage;
	}

	public ControlConfig config() {
		return config;
	}

	public String configNotice() {
		return configNotice;
	}

	public Path configPath() {
		return configPath;
	}

	public ModuleRegistry modules() {
		return modules;
	}

	public ToggleableModule inputScopeModule() {
		return inputScopeModule;
	}

	public ToggleableModule inspectorModule() {
		return inspectorModule;
	}

	public ToggleableModule quickActionsModule() {
		return quickActionsModule;
	}

	public ToggleableModule packXrayModule() {
		return packXrayModule;
	}

	public ToggleableModule soundInspectorModule() {
		return soundInspectorModule;
	}

	public ToggleableModule performanceLabModule() {
		return performanceLabModule;
	}

	public ToggleableModule changeReceiptModule() {
		return changeReceiptModule;
	}

	public InputScopeService inputScope() {
		return inputScope;
	}

	public PerformanceLabService performanceLab() {
		return performanceLab;
	}

	public ChangeReceiptService changeReceipt() {
		return changeReceipt;
	}

	public ModHealthService modHealth() {
		return modHealth;
	}

	public QuickActionRegistry actions() {
		return actions;
	}

	public KeyMapping controlKeyMapping() {
		return controlKeyMapping;
	}

	public KeyMapping inputScopeKeyMapping() {
		return inputScopeKeyMapping;
	}

	public String modVersion() {
		return FabricLoader.getInstance().getModContainer(MOD_ID)
				.map(container -> container.getMetadata().getVersion().getFriendlyString())
				.orElse("dev");
	}

	public String minecraftVersion() {
		return FabricLoader.getInstance().getRawGameVersion();
	}

	public String loaderVersion() {
		return FabricLoader.getInstance().getModContainer("fabricloader")
				.map(container -> container.getMetadata().getVersion().getFriendlyString())
				.orElse("unknown");
	}

	public String buildVersionSummary() {
		return "Control " + modVersion() + " | Minecraft " + minecraftVersion() + " | Fabric Loader " + loaderVersion();
	}

	private void registerActions() {
		actions.register(new ActionSpec("control.open_overview", "Open Control Overview", "Control",
				"Open the Control overview dashboard."), () -> openHomeForAction(ControlPage.OVERVIEW));
		actions.register(new ActionSpec("control.open_tools", "Open Control Tools", "Control",
				"Open the central Tools page with searchable tool cards, favorites and sidebar shortcuts."),
				() -> openHomeForAction(ControlPage.TOOLS));
		actions.register(new ActionSpec("control.open_diagnostics", "Open Control Diagnostics", "Control",
				"Open Diagnostics with Change Receipt and Mod Health."),
				() -> openHomeForAction(ControlPage.RECEIPT));
		actions.register(new ActionSpec("control.open_modules", "Open Control modules", "Control",
				"Switch to the Control modules page."), () -> openHomeForAction(ControlPage.MODULES));
		actions.register(new ActionSpec("control.open_inspector", "Open Control Inspector", "Control",
				"Inspect screens, keybind conflicts, origins and input routes."), () -> openHomeForAction(ControlPage.INSPECTOR));
		actions.register(new ActionSpec("control.open_quick_actions", "Open Quick Actions", "Control",
				"Open the searchable action palette."), () -> openHomeForAction(ControlPage.QUICK_ACTIONS));
		actions.register(new ActionSpec("control.open_pack_xray", "Open Pack X-Ray", "Control",
				"Inspect resource-pack models and textures for the targeted block."), () -> openHomeForAction(ControlPage.PACK_XRAY));
		actions.register(new ActionSpec("control.open_sound", "Open Sound Inspector", "Control",
				"Inspect sound events, sound files and pack layers, preview sounds and mix vanilla channels."), () -> openHomeForAction(ControlPage.SOUND));
		actions.register(new ActionSpec("control.open_performance", "Open Performance Lab", "Control",
				"View local frame, tick and memory measurements and benchmark sessions."), () -> openHomeForAction(ControlPage.PERFORMANCE));
		actions.register(new ActionSpec("control.open_receipt", "Open Change Receipt", "Control",
				"Compare installed mods and settings with a saved baseline and scan mod folder health."), () -> openHomeForAction(ControlPage.RECEIPT));
		actions.register(new ActionSpec("control.open_settings", "Open Control Settings", "Control",
				"Change hotkeys, accent color and reduced motion."), () -> openHomeForAction(ControlPage.SETTINGS));
		actions.register(new ActionSpec("control.open_about", "Open Control About", "Control",
				"Show version, renderer and optional component information."), () -> openHomeForAction(ControlPage.ABOUT));

		registerScreenAction("vanilla.options", "Open Minecraft Options", "Opens the vanilla Options screen.",
				parent -> new OptionsScreen(parent, Minecraft.getInstance().options));
		registerScreenAction("vanilla.video", "Open Video Settings", "Opens vanilla Video Settings.",
				parent -> new VideoSettingsScreen(parent, Minecraft.getInstance(), Minecraft.getInstance().options));
		registerScreenAction("vanilla.sound", "Open Sound Settings", "Opens vanilla Sound Settings.",
				parent -> new SoundOptionsScreen(parent, Minecraft.getInstance().options));
		registerScreenAction("vanilla.controls", "Open Controls", "Opens vanilla Controls.",
				parent -> new ControlsScreen(parent, Minecraft.getInstance().options));
		registerScreenAction("vanilla.keybinds", "Open Key Binds", "Opens vanilla Key Binds.",
				parent -> new KeyBindsScreen(parent, Minecraft.getInstance().options));
		registerScreenAction("vanilla.mouse", "Open Mouse Settings", "Opens vanilla Mouse Settings.",
				parent -> new MouseSettingsScreen(parent, Minecraft.getInstance().options));
		registerScreenAction("vanilla.accessibility", "Open Accessibility Settings", "Opens vanilla Accessibility Settings.",
				parent -> new AccessibilityOptionsScreen(parent, Minecraft.getInstance().options));
		registerScreenAction("vanilla.chat", "Open Chat Settings", "Opens vanilla Chat Settings.",
				parent -> new ChatOptionsScreen(parent, Minecraft.getInstance().options));
		registerScreenAction("vanilla.skin", "Open Skin Customization", "Opens vanilla Skin Customization.",
				parent -> new SkinCustomizationScreen(parent, Minecraft.getInstance().options));

		if (ModMenuIntegration.available()) {
			actions.register(new ActionSpec("integration.modmenu.open", "Open Mod Menu list", "Mod config",
					"Opens Mod Menu's mod list through its documented API."), () -> {
				Minecraft client = Minecraft.getInstance();
				Screen parent = client.screen instanceof ControlHomeScreen ? client.screen : null;
				try {
					Screen target = ModMenuIntegration.createModsScreen(parent);
					if (target != null) {
						client.setScreen(target);
					}
				} catch (Throwable t) {
					setFeedback("Mod Menu screen could not be opened.");
				}
			});
		}

		actions.register(new ActionSpec("control.copy_version", "Copy Control version info", "Local utility",
				"Copies Control, Minecraft and Fabric Loader versions to the clipboard."), () -> {
			Minecraft.getInstance().keyboardHandler.setClipboard(buildVersionSummary());
			setFeedback("Copied version info to clipboard.");
		});
		actions.register(new ActionSpec("control.clear_trace", "Clear Input Scope trace", "Local utility",
				"Disarms Input Scope and clears the last trace from memory."), () -> {
			inputScope.clear();
			setFeedback("Input Scope trace cleared.");
		});
		actions.register(new ActionSpec("control.copy_perf_diagnostics", "Copy Performance Lab diagnostics", "Local utility",
				"Copies local-only aggregate performance diagnostics without player, server, chat or token data."), () -> {
			Minecraft.getInstance().keyboardHandler.setClipboard(performanceLab.diagnosticsJson());
			setFeedback("Copied privacy-reviewed diagnostics to clipboard.");
		});
		actions.register(new ActionSpec("control.save_baseline", "Save Change Receipt baseline", "Local utility",
				"Saves the current mod IDs, versions and supported Minecraft settings locally."), () -> {
			changeReceipt.saveBaseline(Minecraft.getInstance());
			setFeedback(changeReceipt.notice() == null ? "Baseline updated." : changeReceipt.notice());
		});
		actions.register(new ActionSpec("control.copy_support_report", "Copy Change Receipt report", "Local utility",
				"Copies the sanitized support report with observed changes and no causal claims."), () -> {
			Minecraft.getInstance().keyboardHandler.setClipboard(changeReceipt.supportReport(Minecraft.getInstance()));
			setFeedback(changeReceipt.hasBaseline()
					? "Copied sanitized support report to clipboard."
					: "No baseline saved; copied a report explaining that.");
		});
	}

	private void openHomeForAction(ControlPage page) {
		openHomePage(page);
	}

	private void registerScreenAction(String id, String title, String description, Function<Screen, Screen> factory) {
		actions.register(new ActionSpec(id, title, "Vanilla settings", description), () -> {
			Minecraft client = Minecraft.getInstance();
			Screen parent = client.screen instanceof ControlHomeScreen ? client.screen : null;
			Screen target = factory.apply(parent);
			if (target != null) {
				client.setScreen(target);
			}
		});
	}
}
