package com.gingewe.control.client;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Optional Mod Menu integration through its documented public API.
 * Uses a narrow reflective bridge so Control does not compile against a specific
 * Mod Menu or mapping version. Guard every call with available().
 *
 * Public API used (Mod Menu 1.21.11 branch):
 * - com.terraformersmc.modmenu.api.ModMenuApi#createModsScreen(Screen)
 * - com.terraformersmc.modmenu.ModMenu#hasConfigScreen(String)
 * - com.terraformersmc.modmenu.ModMenu#getConfigScreen(String, Screen)
 */
public final class ModMenuIntegration {
	public static final String MOD_MENU_ID = "modmenu";

	private static volatile boolean resolved;
	private static Method createModsScreen;
	private static Method hasConfigScreen;
	private static Method getConfigScreen;

	private ModMenuIntegration() {
	}

	public static boolean available() {
		return FabricLoader.getInstance().isModLoaded(MOD_MENU_ID);
	}

	private static synchronized boolean resolve() {
		if (resolved) {
			return createModsScreen != null && hasConfigScreen != null && getConfigScreen != null;
		}
		resolved = true;
		try {
			Class<?> api = Class.forName("com.terraformersmc.modmenu.api.ModMenuApi");
			createModsScreen = api.getMethod("createModsScreen", Screen.class);
			Class<?> modMenu = Class.forName("com.terraformersmc.modmenu.ModMenu");
			hasConfigScreen = modMenu.getMethod("hasConfigScreen", String.class);
			getConfigScreen = modMenu.getMethod("getConfigScreen", String.class, Screen.class);
		} catch (Throwable t) {
			createModsScreen = null;
			hasConfigScreen = null;
			getConfigScreen = null;
		}
		return createModsScreen != null && hasConfigScreen != null && getConfigScreen != null;
	}

	public static Screen createModsScreen(Screen parent) {
		if (!available() || !resolve()) {
			return null;
		}
		try {
			return (Screen) createModsScreen.invoke(null, parent);
		} catch (Throwable t) {
			return null;
		}
	}

	public static boolean hasConfigScreenSafe(String modId) {
		if (!available() || !resolve()) {
			return false;
		}
		try {
			return Boolean.TRUE.equals(hasConfigScreen.invoke(null, modId));
		} catch (Throwable t) {
			return false;
		}
	}

	public static Screen createConfigScreen(String modId, Screen parent) {
		if (!available() || !resolve() || !hasConfigScreenSafe(modId)) {
			return null;
		}
		try {
			return (Screen) getConfigScreen.invoke(null, modId, parent);
		} catch (Throwable t) {
			return null;
		}
	}

	public record ConfigurableMod(String id, String name, String version) {
	}

	private static volatile List<ConfigurableMod> cachedConfigurableMods;

	public static List<ConfigurableMod> configurableMods() {
		List<ConfigurableMod> cached = cachedConfigurableMods;
		if (cached != null) {
			return cached;
		}
		List<ConfigurableMod> result = new ArrayList<>();
		if (available() && resolve()) {
			for (ModContainer container : FabricLoader.getInstance().getAllMods()) {
				ModMetadata metadata = container.getMetadata();
				String id = metadata.getId();
				if (isBuiltin(id) || MOD_MENU_ID.equals(id)) {
					continue;
				}
				if (hasConfigScreenSafe(id)) {
					result.add(new ConfigurableMod(id, metadata.getName(), metadata.getVersion().getFriendlyString()));
				}
			}
		}
		result.sort(Comparator.comparing(ConfigurableMod::name, String.CASE_INSENSITIVE_ORDER));
		List<ConfigurableMod> immutable = List.copyOf(result);
		cachedConfigurableMods = immutable;
		return immutable;
	}

	static boolean isBuiltin(String id) {
		return "minecraft".equals(id) || "java".equals(id) || "fabricloader".equals(id);
	}
}
