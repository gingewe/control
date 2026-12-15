package com.gingewe.control.client;

import com.gingewe.control.actions.ActionSpec;
import com.gingewe.control.actions.QuickActionRegistry;
import com.gingewe.control.config.ConfigStore;
import com.gingewe.control.config.ControlConfig;
import com.gingewe.control.config.KeyNames;
import com.gingewe.control.input.InputScopeService;
import com.gingewe.control.module.ControlModule;
import com.gingewe.control.module.ModuleRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Util;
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
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.Collections;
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
	private InputConstants.Key controlBoundKey = InputConstants.UNKNOWN;
	private InputConstants.Key inputScopeBoundKey = InputConstants.UNKNOWN;

	private final InputScopeService inputScope = new InputScopeService();
	private final QuickActionRegistry actions = new QuickActionRegistry();
	private ModuleRegistry modules;
	private ToggleableModule inputScopeModule;
	private ToggleableModule inspectorModule;
	private ToggleableModule quickActionsModule;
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
		if (result.recovered()) {
			LOGGER.warn("Control config: {}", result.message());
		} else if (result.message() != null) {
			LOGGER.warn("Control config: {}", result.message());
		}

		inputScopeModule = new ToggleableModule("input_scope", "Input Scope",
				"Experimental input tracer. Arm, then press Space or E; auto-disarms after 5 s; ignores text entry.",
				true, config.inputScopeEnabled, inputScope::setActive);
		inspectorModule = new ToggleableModule("inspector", "Inspector",
				"Inspects the previous screen, its widgets and source mod, and lists registered keybinds with overlaps.",
				false, config.inspectorEnabled, null);
		quickActionsModule = new ToggleableModule("quick_actions", "Quick Actions",
				"Searchable palette for Control pages, vanilla settings screens, keybinds, installed mod metadata and registered local actions.",
				false, config.quickActionsEnabled, null);

		modules = new ModuleRegistry();
		modules.register(inputScopeModule);
		modules.register(inspectorModule);
		modules.register(quickActionsModule);
		inputScope.setActive(config.inputScopeEnabled);

		controlKeyMapping = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.control.open_menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, KeyMapping.Category.MISC));
		inputScopeKeyMapping = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.control.arm_input_scope", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, KeyMapping.Category.MISC));

		registerActions();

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
		ClientTickEvents.END_CLIENT_TICK.register(this::onEndTick);
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> saveConfig());
	}

	private void onEndTick(Minecraft client) {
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
			}
		}
		boolean screenOpen = client.screen != null;
		if ((wasScreenOpen && !screenOpen) || (syncTickCounter++ % 20 == 0)) {
			syncExternalHotkeyChanges();
		}
		wasScreenOpen = screenOpen;
		if (client.screen == null && client.level != null && client.player != null) {
			while (controlKeyMapping.consumeClick()) {
				openHomePage(ControlPage.MODULES);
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

	private void syncExternalHotkeyChanges() {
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
		InputConstants.Key controlKey = parseKey(config.controlHotkey, ControlConfig.DEFAULT_CONTROL_HOTKEY);
		InputConstants.Key scopeKey = parseKey(config.inputScopeHotkey, ControlConfig.DEFAULT_INPUT_SCOPE_HOTKEY);
		controlBoundKey = controlKey;
		inputScopeBoundKey = scopeKey;
		controlKeyMapping.setKey(controlKey);
		inputScopeKeyMapping.setKey(scopeKey);
		KeyMapping.resetMapping();
		config.controlHotkey = controlKey.getName();
		config.inputScopeHotkey = scopeKey.getName();
		hotkeysApplied = true;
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
				return;
			}
			if (inputScopeBoundKey.getType() == InputConstants.Type.KEYSYM && keyEvent.key() == inputScopeBoundKey.getValue()) {
				armInputScope(Util.getMillis());
			}
			inputScope.onScreenKeyPressed(Util.getMillis(), keyEvent.key(), currentScreen.getClass().getSimpleName());
		});
		ScreenEvents.afterRender(screen).register((currentScreen, guiGraphics, mouseX, mouseY, tickDelta) -> {
			if (!inputScopeModule.isEnabled() || !inputScope.isVisible()) {
				return;
			}
			if (TextEntryGuard.isTextEntry(currentScreen)) {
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
			setFeedback("Input Scope armed for 5 s. Press Space or E.");
		}
	}

	public void setHotkey(HotkeyKind kind, InputConstants.Key key) {
		if (key == null || key.equals(InputConstants.UNKNOWN)) {
			return;
		}
		KeyMapping mapping = kind == HotkeyKind.CONTROL_HOME ? controlKeyMapping : inputScopeKeyMapping;
		if (kind == HotkeyKind.CONTROL_HOME) {
			controlBoundKey = key;
		} else {
			inputScopeBoundKey = key;
		}
		mapping.setKey(key);
		KeyMapping.resetMapping();
		if (kind == HotkeyKind.CONTROL_HOME) {
			config.controlHotkey = key.getName();
		} else {
			config.inputScopeHotkey = key.getName();
		}
		saveConfig();
		setFeedback("Hotkey saved: " + key.getDisplayName().getString());
	}

	public void openHomePage(ControlPage page) {
		Minecraft client = Minecraft.getInstance();
		Screen current = client.screen;
		Screen previous = current instanceof ControlHomeScreen home ? home.previousScreen() : current;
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

	public InputScopeService inputScope() {
		return inputScope;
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
		actions.register(new ActionSpec("control.open_modules", "Open Control modules", "Control",
				"Switch to the Control modules page."), () -> openHomeForAction(ControlPage.MODULES));
		actions.register(new ActionSpec("control.open_inspector", "Open Control Inspector", "Control",
				"Inspect the previous screen, widgets and registered keybinds."), () -> openHomeForAction(ControlPage.INSPECTOR));
		actions.register(new ActionSpec("control.open_settings", "Open Control Settings", "Control",
				"Change the Control Home and Input Scope hotkeys."), () -> openHomeForAction(ControlPage.SETTINGS));
		actions.register(new ActionSpec("control.open_about", "Open Control About", "Control",
				"Show version and compatibility information."), () -> openHomeForAction(ControlPage.ABOUT));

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
