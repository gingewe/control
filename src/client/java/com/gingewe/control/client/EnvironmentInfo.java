package com.gingewe.control.client;

import com.gingewe.control.perf.EnvironmentCompatibility;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Safe, read-only environment reporting. Launcher and modpack identity are
 * not exposed by Fabric, so they are always reported as Unknown instead of guessed.
 */
public final class EnvironmentInfo {
	public record RendererInfo(String backend, String renderer, String vendor, String version, String implementation) {
		public RendererInfo {
			backend = display(backend);
			renderer = display(renderer);
			vendor = display(vendor);
			version = display(version);
			implementation = display(implementation);
		}
	}

	public record ComponentInfo(String id, String name, String version, boolean detected) {
	}

	private static final String[][] OPTIONAL_COMPONENTS = {
			{"sodium", "Sodium"},
			{"iris", "Iris"},
			{"immediatelyfast", "ImmediatelyFast"},
			{"modmenu", "Mod Menu"},
			{"hotwire", "Hotwire"},
			{"oneconfig", "OneConfig"},
			{"polydium", "Polydium"},
			{"vulkanmod", "VulkanMod"}
	};

	private static final String[][] OPTIMIZATION_MODS = {
			{"sodium", "Sodium"},
			{"sodium-extra", "Sodium Extra"},
			{"lithium", "Lithium"},
			{"immediatelyfast", "ImmediatelyFast"},
			{"ferritecore", "FerriteCore"},
			{"modernfix", "ModernFix"},
			{"c2me", "C2ME"},
			{"entityculling", "EntityCulling"},
			{"moreculling", "MoreCulling"},
			{"scalablelux", "ScalableLux"},
			{"noisium", "Noisium"},
			{"vmp-fabric", "Very Many Players"},
			{"krypton", "Krypton"},
			{"lazydfu", "LazyDFU"},
			{"memoryleakfix", "MemoryLeakFix"},
			{"debugify", "Debugify"}
	};

	private EnvironmentInfo() {
	}

	public static List<ComponentInfo> optionalComponents() {
		List<ComponentInfo> result = new ArrayList<>();
		for (String[] entry : OPTIONAL_COMPONENTS) {
			String version = versionOf(entry[0]);
			result.add(new ComponentInfo(entry[0], entry[1], version == null ? "" : version, version != null));
		}
		return List.copyOf(result);
	}

	public static RendererInfo rendererInfo() {
		try {
			GpuDevice device = RenderSystem.tryGetDevice();
			if (device != null) {
				return new RendererInfo(device.getBackendName(), device.getRenderer(), device.getVendor(),
						device.getVersion(), device.getImplementationInformation());
			}
		} catch (Throwable ignored) {
			// Fall through to Unknown; no renderer API is assumed.
		}
		return new RendererInfo("Unknown", "Unknown", "Unknown", "Unknown", "Unknown");
	}

	public static String rendererSummary() {
		return rendererSummary(rendererInfo());
	}

	/** Uses a renderer info value already cached by a screen; avoids a GPU query per frame. */
	public static String rendererSummary(RendererInfo info) {
		if (info == null || ("Unknown".equals(info.backend()) && "Unknown".equals(info.renderer()))) {
			return "Unknown";
		}
		return info.backend() + " - " + info.renderer();
	}

	public static List<String> compatibilityNotes() {
		Set<String> loaded = new HashSet<>();
		try {
			for (ModContainer container : FabricLoader.getInstance().getAllMods()) {
				loaded.add(container.getMetadata().getId());
			}
		} catch (RuntimeException ignored) {
			// Missing metadata only means fewer notes.
		}
		return EnvironmentCompatibility.notes(loaded);
	}

	public static List<String> optimizationMods() {
		List<String> found = new ArrayList<>();
		for (String[] entry : OPTIMIZATION_MODS) {
			String version = versionOf(entry[0]);
			if (version != null) {
				found.add(entry[1] + " " + version);
			}
		}
		return List.copyOf(found);
	}

	public static Map<String, String> environmentMap(Minecraft client) {
		RendererInfo renderer = rendererInfo();
		Map<String, String> env = new LinkedHashMap<>();
		env.put("rendererBackend", renderer.backend());
		env.put("renderer", renderer.renderer());
		env.put("rendererVendor", renderer.vendor());
		env.put("rendererVersion", renderer.version());
		env.put("graphicsImplementation", renderer.implementation());
		env.put("javaVersion", System.getProperty("java.version", "Unknown"));
		env.put("osName", System.getProperty("os.name", "Unknown"));
		env.put("osArch", System.getProperty("os.arch", "Unknown"));
		List<String> notes = compatibilityNotes();
		if (!notes.isEmpty()) {
			env.put("compatibilityNotes", String.join(" | ", notes));
		}
		if (client != null && client.getWindow() != null) {
			env.put("windowWidth", String.valueOf(client.getWindow().getScreenWidth()));
			env.put("windowHeight", String.valueOf(client.getWindow().getScreenHeight()));
			env.put("guiScaledWidth", String.valueOf(client.getWindow().getGuiScaledWidth()));
			env.put("guiScaledHeight", String.valueOf(client.getWindow().getGuiScaledHeight()));
			env.put("guiScale", client.options == null ? "Unknown" : String.valueOf(client.options.guiScale().get()));
			env.put("graphicsPreset", client.options == null ? "Unknown" : String.valueOf(client.options.graphicsPreset().get()));
		}
		return env;
	}

	public static String fabricApiVersion() {
		String version = versionOf("fabric-api");
		return version == null ? "Unknown" : version;
	}

	public static String launcherLabel() {
		return "Unknown (not exposed by Fabric)";
	}

	public static String modpackLabel() {
		return "Unknown (Fabric exposes no modpack metadata)";
	}

	public static String versionOf(String modId) {
		try {
			Optional<ModContainer> container = FabricLoader.getInstance().getModContainer(modId);
			return container.map(value -> value.getMetadata().getVersion().getFriendlyString()).orElse(null);
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static String display(String value) {
		if (value == null || value.isBlank()) {
			return "Unknown";
		}
		String cleaned = value.replaceAll("[\\p{Cntrl}]", " ").trim();
		return cleaned.length() > 160 ? cleaned.substring(0, 160) : cleaned;
	}
}
