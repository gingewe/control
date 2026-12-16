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
 * Bounded LRU cache of small texture previews. Textures are registered with the
 * vanilla TextureManager and released on eviction, resource reload and shutdown.
 * The 512 px dimension cap keeps 24 entries below about 25 MB of decoded pixels.
 */
public final class PackXrayTextureCache {
	private static final int MAX_ENTRIES = 24;
	private static final int MAX_FILE_BYTES = 4 * 1024 * 1024;
	private static final int MAX_PREVIEW_DIMENSION = 512;
	private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};

	public record Preview(Identifier textureId, int width, int height, String error) {
		public boolean ok() {
			return textureId != null && error == null;
		}
	}

	private static final Map<String, Preview> CACHE = new LinkedHashMap<>(16, 0.75F, true);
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
		if (loaded.ok()) {
			// Do not cache failures: they would evict usable previews and hide a
			// later fix until the next resource reload.
			put(client, key, loaded);
		}
		return loaded;
	}

	private static Preview load(Minecraft client, PackXrayService.ResourceCandidate candidate, String key) {
		NativeImage image = null;
		DynamicTexture texture = null;
		boolean registered = false;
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
			// Check PNG dimensions from the header before decoding so a small compressed
			// file cannot allocate a huge NativeImage first.
			long[] headerSize = pngDimensions(bytes);
			if (headerSize == null) {
				return error("Texture preview requires a PNG file.");
			}
			if (headerSize[0] <= 0 || headerSize[1] <= 0
					|| headerSize[0] > MAX_PREVIEW_DIMENSION || headerSize[1] > MAX_PREVIEW_DIMENSION) {
				return error("Texture is too large for preview (" + headerSize[0] + "x" + headerSize[1] + ").");
			}
			image = NativeImage.read(new ByteArrayInputStream(bytes));
			if (image == null) {
				return error("Texture could not be decoded.");
			}
			int width = image.getWidth();
			int height = image.getHeight();
			if (width <= 0 || height <= 0) {
				return error("Texture has an invalid size.");
			}
			if (width > MAX_PREVIEW_DIMENSION || height > MAX_PREVIEW_DIMENSION) {
				return error("Texture is too large for preview (" + width + "x" + height + ").");
			}
			Identifier textureId = Identifier.fromNamespaceAndPath(ControlClient.MOD_ID, "packxray/preview_" + (counter++));
			texture = new DynamicTexture(() -> "Control Pack X-Ray preview", image);
			client.getTextureManager().register(textureId, texture);
			registered = true;
			return new Preview(textureId, width, height, null);
		} catch (Throwable t) {
			return error("Could not decode texture preview.");
		} finally {
			if (!registered) {
				try {
					if (texture != null) {
						texture.close();
					} else if (image != null) {
						image.close();
					}
				} catch (Throwable ignored) {
					// Best effort cleanup after a failed decode or registration.
				}
			}
		}
	}

	/**
	 * Reads width/height from a PNG IHDR header. Returns null for non-PNG data or
	 * truncated headers so the normal decoder path can handle the error.
	 */
	static long[] pngDimensions(byte[] bytes) {
		if (bytes == null || bytes.length < 24) {
			return null;
		}
		for (int i = 0; i < PNG_SIGNATURE.length; i++) {
			if (bytes[i] != PNG_SIGNATURE[i]) {
				return null;
			}
		}
		if (bytes[12] != 'I' || bytes[13] != 'H' || bytes[14] != 'D' || bytes[15] != 'R') {
			return null;
		}
		long width = readUnsignedInt(bytes, 16);
		long height = readUnsignedInt(bytes, 20);
		return new long[]{width, height};
	}

	private static long readUnsignedInt(byte[] bytes, int offset) {
		return ((long) (bytes[offset] & 0xFF) << 24)
				| ((long) (bytes[offset + 1] & 0xFF) << 16)
				| ((long) (bytes[offset + 2] & 0xFF) << 8)
				| (long) (bytes[offset + 3] & 0xFF);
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
