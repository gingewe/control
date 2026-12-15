package com.gingewe.control.client;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.ModOrigin;

import java.net.URI;
import java.net.URL;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * Resolves which installed mod provides a class by matching the class file
 * location against mod origins. Never guesses ownership from package names.
 */
public final class ModSourceResolver {
	private ModSourceResolver() {
	}

	public static String resolveSource(Class<?> type) {
		try {
			String resourcePath = "/" + type.getName().replace('.', '/') + ".class";
			URL url = type.getResource(resourcePath);
			if (url == null) {
				return "Unknown source";
			}
			Path location = toPath(url);
			if (location == null) {
				return "Unknown source";
			}
			for (ModContainer container : FabricLoader.getInstance().getAllMods()) {
				List<Path> roots;
				try {
					ModOrigin origin = container.getOrigin();
					roots = origin.getPaths();
				} catch (RuntimeException e) {
					continue;
				}
				for (Path root : roots) {
					if (pathsMatch(root, location)) {
						ModMetadata metadata = container.getMetadata();
						return metadata.getName() + " (" + metadata.getId() + " " + metadata.getVersion().getFriendlyString() + ")";
					}
				}
			}
			return "Not matched to an installed mod";
		} catch (Exception e) {
			return "Unknown source";
		}
	}

	private static Path toPath(URL url) throws Exception {
		String protocol = url.getProtocol();
		if ("jar".equals(protocol)) {
			String spec = url.getPath();
			int separator = spec.indexOf("!/");
			String filePart = separator >= 0 ? spec.substring(0, separator) : spec;
			if (filePart.startsWith("file:")) {
				return Paths.get(URI.create(filePart));
			}
			return null;
		}
		if ("file".equals(protocol)) {
			return Paths.get(url.toURI());
		}
		return null;
	}

	private static boolean pathsMatch(Path root, Path location) {
		try {
			Path normalizedRoot = root.toAbsolutePath().normalize();
			Path normalizedLocation = location.toAbsolutePath().normalize();
			return normalizedLocation.equals(normalizedRoot) || normalizedLocation.startsWith(normalizedRoot);
		} catch (RuntimeException e) {
			return false;
		}
	}
}
