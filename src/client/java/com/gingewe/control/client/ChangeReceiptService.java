package com.gingewe.control.client;

import com.gingewe.control.receipt.BaselineStore;
import com.gingewe.control.receipt.ClientBaseline;
import com.gingewe.control.receipt.ModEntry;
import com.gingewe.control.receipt.ReceiptDiff;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.OptionInstance;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Local baseline snapshot and comparison service. It never installs, removes or
 * rolls back mods and never claims that a difference caused a crash.
 */
public final class ChangeReceiptService {
	private Path baselinePath;
	private ClientBaseline baseline;
	private String notice;
	private String recoveryNotice;

	public void init(Path configDir) {
		baselinePath = configDir == null ? null : configDir.resolve("control-baseline.json");
		BaselineStore.LoadResult result = BaselineStore.loadResult(baselinePath);
		baseline = result.baseline().orElse(null);
		notice = result.notice();
		recoveryNotice = result.notice();
	}

	public Optional<ClientBaseline> baseline() {
		return Optional.ofNullable(baseline);
	}

	public boolean hasBaseline() {
		return baseline != null;
	}

	public String notice() {
		return notice;
	}

	public String recoveryNotice() {
		return recoveryNotice;
	}

	public boolean saveBaseline(Minecraft client) {
		ClientBaseline snapshot = captureCurrent(client);
		ClientBaseline previous = baseline;
		baseline = snapshot;
		boolean saved = BaselineStore.save(baselinePath, snapshot);
		if (saved) {
			notice = "Baseline saved locally.";
			recoveryNotice = null;
		} else {
			baseline = previous;
			notice = "Could not save baseline (check config folder permissions).";
		}
		return saved;
	}

	public ClientBaseline captureCurrent(Minecraft client) {
		ControlClient control = ControlClient.getOrNull();
		ClientBaseline snapshot = new ClientBaseline();
		snapshot.createdAtMillis = System.currentTimeMillis();
		snapshot.controlVersion = control == null ? "unknown" : control.modVersion();
		snapshot.minecraftVersion = control == null ? "unknown" : control.minecraftVersion();
		snapshot.loaderVersion = control == null ? "unknown" : control.loaderVersion();
		snapshot.mods = currentMods();
		snapshot.settings = captureSettings(client);
		snapshot.sanitize();
		return snapshot;
	}

	public ReceiptDiff.Diff diff(Minecraft client) {
		if (baseline == null) {
			return ReceiptDiff.empty();
		}
		return ReceiptDiff.compare(baseline, captureCurrent(client));
	}

	public String supportReport(Minecraft client) {
		ClientBaseline current = captureCurrent(client);
		ReceiptDiff.Diff changes = ReceiptDiff.compare(baseline, current);
		ControlClient control = ControlClient.getOrNull();
		return ReceiptDiff.supportReport(baseline, current, changes,
				control == null ? current.controlVersion : control.modVersion());
	}

	private static List<ModEntry> currentMods() {
		List<ModEntry> mods = new ArrayList<>();
		try {
			for (ModContainer container : FabricLoader.getInstance().getAllMods()) {
				String id = container.getMetadata().getId();
				if ("minecraft".equals(id) || "java".equals(id) || "fabricloader".equals(id)) {
					continue;
				}
				mods.add(new ModEntry(id, container.getMetadata().getName(),
						container.getMetadata().getVersion().getFriendlyString()));
			}
		} catch (RuntimeException ignored) {
			// Partial mod list is still a valid local baseline.
		}
		mods.sort(Comparator.comparing(ModEntry::id));
		return mods;
	}

	private static Map<String, String> captureSettings(Minecraft client) {
		Map<String, String> settings = new LinkedHashMap<>();
		Options options = client == null ? null : client.options;
		if (options == null) {
			return settings;
		}
		settings.put("graphicsPreset", read(options.graphicsPreset()));
		settings.put("renderDistance", read(options.renderDistance()));
		settings.put("simulationDistance", read(options.simulationDistance()));
		settings.put("framerateLimit", read(options.framerateLimit()));
		settings.put("enableVsync", read(options.enableVsync()));
		settings.put("cloudStatus", read(options.cloudStatus()));
		settings.put("entityShadows", read(options.entityShadows()));
		settings.put("bobView", read(options.bobView()));
		settings.put("particles", read(options.particles()));
		settings.put("guiScale", read(options.guiScale()));
		settings.put("fullscreen", read(options.fullscreen()));
		return settings;
	}

	private static String read(OptionInstance<?> option) {
		if (option == null) {
			return "Unknown";
		}
		try {
			Object value = option.get();
			return value == null ? "Unknown" : String.valueOf(value);
		} catch (RuntimeException e) {
			return "Unknown";
		}
	}
}
