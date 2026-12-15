package com.gingewe.control.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Experimental Pack X-Ray prototype for simple vanilla blocks.
 *
 * Uses only vanilla resource APIs: ResourceManager.getResource for the winning
 * resource, ResourceManager.getResourceStack for all candidates, and
 * Resource.sourcePackId() plus PackRepository for pack names. Reads model JSON
 * to find referenced block textures. No UI yet; this is a researched backend
 * prototype validated by the client game test. Not called on render hot paths.
 */
public final class PackXrayService {
	private static final int MAX_TEXTURES = 4;

	private PackXrayService() {
	}

	public record ResourceCandidate(String packId, String packName, String resourcePath, boolean winning, int stackIndex) {
	}

	public record BlockReport(Identifier blockId, boolean registered, String modelPath,
			List<ResourceCandidate> modelCandidates, Map<String, List<ResourceCandidate>> textureCandidates) {
	}

	/**
	 * Inspects a simple vanilla block by resource path convention:
	 * models/block/&lt;path&gt;.json and textures referenced by that model.
	 * Blocks that use other model paths or blockstate variants need the client
	 * model loader and are out of scope for this prototype.
	 */
	public static BlockReport inspectBlock(Minecraft client, Identifier blockId) {
		if (client == null || blockId == null) {
			return new BlockReport(blockId, false, "", List.of(), Map.of());
		}
		boolean registered = BuiltInRegistries.BLOCK.containsKey(blockId);
		Identifier modelId = Identifier.fromNamespaceAndPath(blockId.getNamespace(), "models/block/" + blockId.getPath() + ".json");
		List<ResourceCandidate> modelCandidates = inspectResource(client, modelId);
		Map<String, List<ResourceCandidate>> textures = new LinkedHashMap<>();
		if (registered && !modelCandidates.isEmpty()) {
			JsonObject texturesObject = readModelTextures(client, modelId);
			if (texturesObject != null) {
				for (Map.Entry<String, JsonElement> entry : texturesObject.entrySet()) {
					if (textures.size() >= MAX_TEXTURES) {
						break;
					}
					JsonElement value = entry.getValue();
					if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
						continue;
					}
					String reference = value.getAsString();
					if (reference.isBlank() || reference.startsWith("#")) {
						continue;
					}
					Identifier texture = textureId(blockId.getNamespace(), reference);
					if (texture == null) {
						continue;
					}
					Identifier textureResource = Identifier.fromNamespaceAndPath(texture.getNamespace(), "textures/" + texture.getPath() + ".png");
					textures.putIfAbsent(textureResource.toString(), inspectResource(client, textureResource));
				}
			}
		}
		return new BlockReport(blockId, registered, modelId.toString(), modelCandidates, Collections.unmodifiableMap(textures));
	}

	public static List<ResourceCandidate> inspectResource(Minecraft client, Identifier resourceId) {
		if (client == null || resourceId == null) {
			return List.of();
		}
		ResourceManager manager = client.getResourceManager();
		Optional<Resource> winner = manager.getResource(resourceId);
		String winningPackId = winner.map(Resource::sourcePackId).orElse(null);
		List<Resource> stack = manager.getResourceStack(resourceId);
		if (stack.isEmpty()) {
			return List.of();
		}
		PackRepository repository = client.getResourcePackRepository();
		Map<String, String> names = new LinkedHashMap<>();
		if (repository != null) {
			for (Pack pack : repository.getSelectedPacks()) {
				names.put(pack.getId(), pack.getTitle().getString());
			}
		}
		List<ResourceCandidate> candidates = new ArrayList<>(stack.size());
		for (int i = 0; i < stack.size(); i++) {
			String packId = stack.get(i).sourcePackId();
			String packName = names.getOrDefault(packId, packId);
			boolean isWinner = packId.equals(winningPackId);
			candidates.add(new ResourceCandidate(packId, packName, resourceId.toString(), isWinner, i));
		}
		return List.copyOf(candidates);
	}

	private static JsonObject readModelTextures(Minecraft client, Identifier modelId) {
		Optional<Resource> winning = client.getResourceManager().getResource(modelId);
		if (winning.isEmpty()) {
			return null;
		}
		try (BufferedReader reader = winning.get().openAsReader()) {
			JsonElement root = JsonParser.parseReader(reader);
			if (!root.isJsonObject()) {
				return null;
			}
			JsonElement textures = root.getAsJsonObject().get("textures");
			return textures != null && textures.isJsonObject() ? textures.getAsJsonObject() : null;
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	private static Identifier textureId(String defaultNamespace, String reference) {
		try {
			if (reference.contains(":")) {
				return Identifier.parse(reference);
			}
			return Identifier.fromNamespaceAndPath(defaultNamespace, reference);
		} catch (RuntimeException e) {
			return null;
		}
	}
}
