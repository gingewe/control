package com.gingewe.control.client;

import com.gingewe.control.packxray.ModelResolver;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Resource-pack inspection for the block the player is looking at.
 * Reads only client resource-pack JSON and PNG files. Never reveals hidden world
 * information and is never called on render hot paths.
 */
public final class PackXrayService {
	private static final int MAX_TEXTURES = 4;
	private static final int MAX_CACHE = 64;
	private static final int MAX_JSON_CHARS = 1024 * 1024;
	private static ResourceManager cachedManager;
	private static final Map<Identifier, BlockReport> BLOCK_CACHE = new HashMap<>();
	private static int cacheGeneration;

	private PackXrayService() {
	}

	public record ResourceCandidate(String packId, String packName, String resourcePath, boolean winning, int stackIndex) {
	}

	public record BlockReport(Identifier blockId, boolean registered, String modelPath,
			List<ResourceCandidate> modelCandidates, Map<String, List<ResourceCandidate>> textureCandidates,
			boolean supported, String blockstatePath, String variantKey, List<ResourceCandidate> blockstateCandidates,
			List<String> modelChain, Map<String, String> textureRoles, List<String> notes) {
		public BlockReport {
			modelCandidates = modelCandidates == null ? List.of() : List.copyOf(modelCandidates);
			textureCandidates = textureCandidates == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(textureCandidates));
			blockstateCandidates = blockstateCandidates == null ? List.of() : List.copyOf(blockstateCandidates);
			modelChain = modelChain == null ? List.of() : List.copyOf(modelChain);
			textureRoles = textureRoles == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(textureRoles));
			notes = notes == null ? List.of() : List.copyOf(notes);
		}
	}

	/** Returns the block id under the crosshair, or null when nothing is targeted. */
	public static Identifier targetBlock(Minecraft client) {
		if (client == null || client.level == null || !(client.hitResult instanceof BlockHitResult hit)
				|| client.hitResult.getType() != HitResult.Type.BLOCK) {
			return null;
		}
		try {
			BlockPos pos = hit.getBlockPos();
			ClientLevel level = client.level;
			BlockState state = level.getBlockState(pos);
			return BuiltInRegistries.BLOCK.getKey(state.getBlock());
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** Clears cached reports; called on resource reload. */
	public static void clearCache() {
		BLOCK_CACHE.clear();
		cachedManager = null;
		cacheGeneration++;
	}

	public static int cacheGeneration() {
		return cacheGeneration;
	}

	public static BlockReport inspectBlock(Minecraft client, Identifier blockId) {
		if (client == null || blockId == null) {
			return emptyReport(blockId, false);
		}
		ResourceManager manager = client.getResourceManager();
		if (manager != cachedManager) {
			BLOCK_CACHE.clear();
			cachedManager = manager;
		}
		BlockReport cached = BLOCK_CACHE.get(blockId);
		if (cached != null) {
			return cached;
		}
		BlockReport report = buildReport(client, blockId);
		if (BLOCK_CACHE.size() >= MAX_CACHE) {
			BLOCK_CACHE.clear();
		}
		BLOCK_CACHE.put(blockId, report);
		return report;
	}

	private static BlockReport emptyReport(Identifier blockId, boolean registered) {
		return new BlockReport(blockId, registered, "", List.of(), Map.of(), false, "", "", List.of(),
				List.of(), Map.of(), List.of());
	}

	private static BlockReport buildReport(Minecraft client, Identifier blockId) {
		boolean registered = BuiltInRegistries.BLOCK.containsKey(blockId);
		List<String> notes = new ArrayList<>();
		if (!registered) {
			notes.add("This block id is not registered in this Minecraft version.");
		}
		String namespace = blockId.getNamespace();
		String path = blockId.getPath();
		Identifier blockstateId = Identifier.fromNamespaceAndPath(namespace, "blockstates/" + path + ".json");
		List<ResourceCandidate> blockstateCandidates = inspectResource(client, blockstateId);
		if (blockstateCandidates.isEmpty()) {
			notes.add("No blockstate resource found: " + blockstateId + ".");
			return new BlockReport(blockId, registered, "", List.of(), Map.of(), false, blockstateId.toString(), "",
					List.of(), List.of(), Map.of(), notes);
		}
		JsonObject blockstate = readJson(client, blockstateId);
		if (blockstate == null) {
			notes.add("Blockstate JSON could not be parsed.");
			return new BlockReport(blockId, registered, "", List.of(), Map.of(), false, blockstateId.toString(), "",
					blockstateCandidates, List.of(), Map.of(), notes);
		}
		ModelResolver.BlockModelPick pick = ModelResolver.pickBlockModel(blockstate);
		notes.addAll(pick.notes());
		if (pick.modelReference() == null) {
			notes.add("No model reference could be resolved for this block.");
			return new BlockReport(blockId, registered, "", List.of(), Map.of(), false, blockstateId.toString(),
					pick.variantKey(), blockstateCandidates, List.of(), Map.of(), notes);
		}
		String qualifiedModel = ModelResolver.qualify(namespace, pick.modelReference());
		Identifier modelId = resourceId(qualifiedModel, "models/");
		String modelPath = modelId == null ? qualifiedModel : modelId.toString();
		List<ResourceCandidate> modelCandidates = inspectResource(client, modelId);
		if (modelCandidates.isEmpty()) {
			notes.add("Model resource is missing: " + modelPath + ".");
		}
		ModelResolver.ModelChain chain = ModelResolver.resolve(ref -> readModelJson(client, ref),
				qualifiedModel, namespace);
		notes.addAll(chain.notes());
		Map<String, List<ResourceCandidate>> textures = new LinkedHashMap<>();
		Map<String, String> textureRoles = new LinkedHashMap<>();
		for (Map.Entry<String, String> entry : chain.textures().entrySet()) {
			if (textures.size() >= MAX_TEXTURES) {
				notes.add("Additional textures were omitted (limit " + MAX_TEXTURES + " per block).");
				break;
			}
			Identifier textureId;
			try {
				textureId = Identifier.parse(entry.getValue());
			} catch (RuntimeException e) {
				notes.add("Texture reference is not a valid identifier: " + entry.getValue() + ".");
				continue;
			}
			Identifier pngResource = Identifier.fromNamespaceAndPath(textureId.getNamespace(),
					"textures/" + textureId.getPath() + ".png");
			List<ResourceCandidate> candidates = inspectResource(client, pngResource);
			if (candidates.isEmpty()) {
				notes.add("Texture resource is missing: " + pngResource + ".");
				continue;
			}
			textures.putIfAbsent(pngResource.toString(), candidates);
			textureRoles.putIfAbsent(pngResource.toString(), entry.getKey());
		}
		if (textures.isEmpty()) {
			notes.add("No texture files were resolved for this model.");
		}
		boolean supported = !modelCandidates.isEmpty() && !textures.isEmpty();
		return new BlockReport(blockId, registered, modelPath, modelCandidates, textures, supported,
				blockstateId.toString(), pick.variantKey(), blockstateCandidates, chain.models(), textureRoles, notes);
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
		Map<String, String> names = packLabels(client);
		List<ResourceCandidate> candidates = new ArrayList<>(stack.size());
		for (int i = 0; i < stack.size(); i++) {
			String packId = stack.get(i).sourcePackId();
			String packName = names.getOrDefault(packId, packId);
			boolean isWinner = packId.equals(winningPackId);
			candidates.add(new ResourceCandidate(packId, packName, resourceId.toString(), isWinner, i));
		}
		return List.copyOf(candidates);
	}

	/** Selected resource-pack id to readable label map; shared with Sound Inspector. */
	static Map<String, String> packLabels(Minecraft client) {
		Map<String, String> names = new LinkedHashMap<>();
		if (client == null) {
			return names;
		}
		PackRepository repository = client.getResourcePackRepository();
		if (repository != null) {
			for (Pack pack : repository.getSelectedPacks()) {
				String label = pack.getTitle().getString();
				if (pack.getId().startsWith("file/")) {
					// Folder/zip resource packs use the directory name as title; the description is the readable label.
					String description = pack.getDescription().getString();
					if (description != null && !description.isBlank()) {
						label = description;
					}
				}
				names.put(pack.getId(), label);
			}
		}
		return names;
	}

	private static Identifier resourceId(String qualified, String directoryPrefix) {
		if (qualified == null || qualified.isBlank()) {
			return null;
		}
		try {
			Identifier parsed = Identifier.parse(qualified);
			return Identifier.fromNamespaceAndPath(parsed.getNamespace(), directoryPrefix + parsed.getPath() + ".json");
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static JsonObject readModelJson(Minecraft client, String qualifiedModel) {
		Identifier modelId = resourceId(qualifiedModel, "models/");
		return modelId == null ? null : readJson(client, modelId);
	}

	private static JsonObject readJson(Minecraft client, Identifier resourceId) {
		Optional<Resource> winning = client.getResourceManager().getResource(resourceId);
		if (winning.isEmpty()) {
			return null;
		}
		try (BufferedReader reader = winning.get().openAsReader()) {
			StringBuilder text = new StringBuilder();
			char[] buffer = new char[4096];
			int read;
			while ((read = reader.read(buffer)) != -1) {
				if (text.length() + read > MAX_JSON_CHARS) {
					return null;
				}
				text.append(buffer, 0, read);
			}
			JsonElement root = JsonParser.parseString(text.toString());
			return root != null && root.isJsonObject() ? root.getAsJsonObject() : null;
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}
}
