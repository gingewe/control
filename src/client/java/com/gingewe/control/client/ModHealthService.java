package com.gingewe.control.client;

import com.gingewe.control.health.ModHealthReport;
import com.gingewe.control.health.ModHealthScanner;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

/** On-demand local mod folder health scan. Read-only; never loads or changes mods. */
public final class ModHealthService {
	private ModHealthService() {
	}

	public static ModHealthReport scanDefault() {
		return ModHealthScanner.scan(defaultModsDir());
	}

	public static Path defaultModsDir() {
		return FabricLoader.getInstance().getGameDir().resolve("mods");
	}
}
