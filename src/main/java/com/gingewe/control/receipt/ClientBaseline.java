package com.gingewe.control.receipt;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Local snapshot of installed mod IDs/versions and supported Minecraft settings.
 * Contains no player, world, server, chat or token data.
 */
public final class ClientBaseline {
	public static final int CURRENT_SCHEMA = 1;

	public int schemaVersion = CURRENT_SCHEMA;
	public long createdAtMillis;
	public String controlVersion = "";
	public String minecraftVersion = "";
	public String loaderVersion = "";
	public List<ModEntry> mods = new ArrayList<>();
	public Map<String, String> settings = new LinkedHashMap<>();

	public boolean sanitize() {
		boolean changed = false;
		if (schemaVersion <= 0 || schemaVersion > CURRENT_SCHEMA) {
			schemaVersion = CURRENT_SCHEMA;
			changed = true;
		}
		if (createdAtMillis < 0) {
			createdAtMillis = 0;
			changed = true;
		}
		String control = clean(controlVersion, 48);
		if (!control.equals(controlVersion)) {
			controlVersion = control;
			changed = true;
		}
		String minecraft = clean(minecraftVersion, 48);
		if (!minecraft.equals(minecraftVersion)) {
			minecraftVersion = minecraft;
			changed = true;
		}
		String loader = clean(loaderVersion, 48);
		if (!loader.equals(loaderVersion)) {
			loaderVersion = loader;
			changed = true;
		}
		if (mods == null) {
			mods = new ArrayList<>();
			changed = true;
		} else {
			List<ModEntry> cleanMods = new ArrayList<>();
			for (ModEntry mod : mods) {
				if (mod == null || mod.id().isBlank()) {
					changed = true;
					continue;
				}
				ModEntry cleaned = new ModEntry(mod.id(), mod.name(), mod.version());
				if (!cleaned.equals(mod)) {
					changed = true;
				}
				cleanMods.add(cleaned);
				if (cleanMods.size() >= 2048) {
					changed = true;
					break;
				}
			}
			if (!cleanMods.equals(mods)) {
				mods = cleanMods;
				changed = true;
			}
		}
		if (settings == null) {
			settings = new LinkedHashMap<>();
			changed = true;
		} else {
			Map<String, String> cleanSettings = new LinkedHashMap<>();
			for (Map.Entry<String, String> entry : settings.entrySet()) {
				if (entry.getKey() == null || entry.getKey().isBlank()) {
					changed = true;
					continue;
				}
				String key = clean(entry.getKey(), 64);
				String value = clean(entry.getValue(), 128);
				cleanSettings.put(key, value);
				if (!key.equals(entry.getKey()) || !value.equals(entry.getValue())) {
					changed = true;
				}
				if (cleanSettings.size() >= 128) {
					changed = true;
					break;
				}
			}
			if (!cleanSettings.equals(settings)) {
				settings = cleanSettings;
				changed = true;
			}
		}
		return changed;
	}

	private static String clean(String value, int max) {
		if (value == null) {
			return "";
		}
		String cleaned = value.replaceAll("[\\p{Cntrl}]", " ").trim();
		return cleaned.length() > max ? cleaned.substring(0, max) : cleaned;
	}
}
