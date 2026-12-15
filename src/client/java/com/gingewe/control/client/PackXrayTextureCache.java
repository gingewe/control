package com.gingewe.control.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bounded cache of small texture previews. Textures are registered with the
 * vanilla TextureManager and released on eviction, resource reload and shutdown.
 */
public final class PackXrayTextureCache {
	private static final int MAX_ENTRIES = 24;
	private static final int MAX_FILE_BYTES = 4 * 1024 * 1024;
	private static final int MAX_PREVIEW_DIMENSION = 2048;

	public record Preview(Identifier textureId, int width, int height, String error) {
		public boolean ok() {
			return textureId != null && error == null;
		}
	}

	private static final Map<String, Preview> CACHE = new LinkedHashMap<>(16, 0.75F, false);
	private static long counter;

	private PackXrayTextureCache() {
	}

	public static Preview preview(Minecraft client, PackXrayService.ResourceCandidate candidate) {
		if (client == null || candidate == null) {
			return error("No resource candidate.");
		}
		String key = candidate.resourcePath() + "@" + candidate.stackIndex();
		Preview cached = CACHE.get(key);
		if (cached != null) {
			return cached;
		}
		Preview loaded = load(client, candidate, key);
		put(client, key, loaded);
		return loaded;
	}

	private static Preview load(Minecraft client, PackXrayService.ResourceCandidate candidate, String key) {
		try {
			Identifier resourceId = Identifier.parse(candidate.resourcePath());
			List<Resource> stack = client.getResourceManager().getResourceStack(resourceId);
			if (candidate.stackIndex() < 0 || candidate.stackIndex() >= stack.size()) {
				return error("Resource is no longer in the pack stack. Inspect again.");
			}
			byte[] bytes;
			try (InputStream in = stack.get(candidate.stackIndex()).open()) {
				bytes = in.readNBytes(MAX_FILE_BYTES + 1);
			}
			if (bytes.length > MAX_FILE_BYTES) {
				return error("Texture is too large for preview (> 4 MB).");
			}
			NativeImage image = NativeImage.read(new ByteArrayInputStream(bytes));
			if (image == null) {
				return error("Texture could not be decoded.");
			}
			int width = image.getWidth();
			int height = image.getHeight();
			if (width <= 0 || height <= 0) {
				image.close();
				return error("Texture has an invalid size.");
			}
			if (width > MAX_PREVIEW_DIMENSION || height > MAX_PREVIEW_DIMENSION) {
				image.close();
				return error("Texture is too large for preview (" + width + "x" + height + ").");
			}
			Identifier textureId = Identifier.fromNamespaceAndPath(ControlClient.MOD_ID, "packxray/preview_" + (counter++));
			DynamicTexture texture = new DynamicTexture(() -> "Control Pack X-Ray preview", image);
			client.getTextureManager().register(textureId, texture);
			return new Preview(textureId, width, height, null);
		} catch (Throwable t) {
			return error("Could not decode texture preview.");
		}
	}

	private static void put(Minecraft client, String key, Preview preview) {
		while (CACHE.size() >= MAX_ENTRIES) {
			Iterator<Map.Entry<String, Preview>> iterator = CACHE.entrySet().iterator();
			if (!iterator.hasNext()) {
				break;
			}
			Preview oldest = iterator.next().getValue();
			iterator.remove();
			release(client, oldest);
		}
		CACHE.put(key, preview);
	}

	private static Preview error(String message) {
		return new Preview(null, 0, 0, message);
	}

	private static void release(Minecraft client, Preview preview) {
		if (client != null && preview != null && preview.textureId() != null) {
			try {
				client.getTextureManager().release(preview.textureId());
			} catch (Throwable ignored) {
				// Best effort during reload/shutdown.
			}
		}
	}

	public static void clear(Minecraft client) {
		for (Preview preview : CACHE.values()) {
			release(client, preview);
		}
		CACHE.clear();
	}

	public static int size() {
		return CACHE.size();
	}
}
