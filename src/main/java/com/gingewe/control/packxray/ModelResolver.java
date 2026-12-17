package com.gingewe.control.packxray;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Pure-Java helpers for reading blockstate and block model JSON.
 * Only resolves model and texture references; it never touches world data.
 */
public final class ModelResolver {
	private static final int MAX_MODEL_DEPTH = 8;

	public record BlockModelPick(String modelReference, String variantKey, boolean multipart, List<String> notes) {
		public BlockModelPick {
			notes = notes == null ? List.of() : List.copyOf(notes);
		}
	}

	public record ModelChain(List<String> models, Map<String, String> textures, List<String> notes) {
		public ModelChain {
			models = models == null ? List.of() : List.copyOf(models);
			textures = textures == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(textures));
			notes = notes == null ? List.of() : List.copyOf(notes);
		}
	}

	private ModelResolver() {
	}

	/**
	 * Picks one representative model from a blockstate JSON. Variant selection prefers the
	 * default "" variant, then "normal", then the first entry. Multipart states use the first part.
	 */
	public static BlockModelPick pickBlockModel(JsonObject blockstate) {
		List<String> notes = new ArrayList<>();
		if (blockstate == null) {
			notes.add("Blockstate JSON is missing or invalid.");
			return new BlockModelPick(null, "", false, notes);
		}
		JsonElement variantsElement = blockstate.get("variants");
		if (variantsElement != null && variantsElement.isJsonObject()) {
			JsonObject variants = variantsElement.getAsJsonObject();
			String chosenKey = null;
			if (variants.has("")) {
				chosenKey = "";
			} else if (variants.has("normal")) {
				chosenKey = "normal";
			} else if (!variants.isEmpty()) {
				chosenKey = variants.keySet().iterator().next();
			}
			if (chosenKey == null) {
				notes.add("Blockstate has no variants.");
				return new BlockModelPick(null, "", false, notes);
			}
			if (variants.size() > 1) {
				notes.add("Blockstate has " + variants.size() + " variants; showing '" + chosenKey + "'.");
			}
			String model = extractModel(variants.get(chosenKey));
			if (model == null) {
				notes.add("Variant '" + chosenKey + "' has no usable model reference.");
				return new BlockModelPick(null, chosenKey, false, notes);
			}
			return new BlockModelPick(model, chosenKey, false, notes);
		}
		JsonElement multipartElement = blockstate.get("multipart");
		if (multipartElement != null && multipartElement.isJsonArray()) {
			JsonArray parts = multipartElement.getAsJsonArray();
			for (int i = 0; i < parts.size(); i++) {
				JsonElement part = parts.get(i);
				if (!part.isJsonObject()) {
					continue;
				}
				String model = extractModel(part.getAsJsonObject().get("apply"));
				if (model != null) {
					notes.add("Multipart blockstate; showing the first model part only.");
					return new BlockModelPick(model, "multipart[" + i + "]", true, notes);
				}
			}
			notes.add("Multipart blockstate has no applicable model.");
			return new BlockModelPick(null, "multipart", true, notes);
		}
		notes.add("Unsupported blockstate format (no variants or multipart).");
		return new BlockModelPick(null, "", false, notes);
	}

	private static String extractModel(JsonElement value) {
		if (value == null) {
			return null;
		}
		if (value.isJsonArray()) {
			JsonArray array = value.getAsJsonArray();
			for (JsonElement item : array) {
				String model = extractModel(item);
				if (model != null) {
					return model;
				}
			}
			return null;
		}
		if (!value.isJsonObject()) {
			return null;
		}
		JsonElement model = value.getAsJsonObject().get("model");
		if (model == null || !model.isJsonPrimitive() || !model.getAsJsonPrimitive().isString()) {
			return null;
		}
		String reference = model.getAsString().trim();
		return reference.isEmpty() ? null : reference;
	}

	private record TextureValue(String value, String namespace) {
	}

	/**
	 * Follows parent model links and merges texture variables (child overrides parent).
	 * Relative texture names use the namespace of the model that declares them.
	 * The loader receives a qualified model id such as "minecraft:block/stone" and returns its JSON.
	 */
	public static ModelChain resolve(Function<String, JsonObject> loader, String modelReference, String defaultNamespace) {
		List<String> models = new ArrayList<>();
		Map<String, TextureValue> textures = new LinkedHashMap<>();
		List<String> notes = new ArrayList<>();
		if (loader == null || modelReference == null || modelReference.isBlank()) {
			notes.add("No model reference available.");
			return new ModelChain(models, Map.of(), notes);
		}
		String namespace = safeNamespace(defaultNamespace);
		String current = qualify(namespace, modelReference.trim());
		HashSet<String> visited = new HashSet<>();
		boolean depthLimitReached = false;
		for (int depth = 0; depth < MAX_MODEL_DEPTH && current != null; depth++) {
			if (!visited.add(current)) {
				notes.add("Model parent cycle stopped at " + current + ".");
				current = null;
				break;
			}
			JsonObject model = loader.apply(current);
			if (model == null) {
				notes.add("Missing model resource: " + current + ".");
				current = null;
				break;
			}
			models.add(current);
			String modelNamespace = namespaceOf(current, namespace);
			JsonElement texturesElement = model.get("textures");
			if (texturesElement != null && texturesElement.isJsonObject()) {
				for (Map.Entry<String, JsonElement> entry : texturesElement.getAsJsonObject().entrySet()) {
					JsonElement value = entry.getValue();
					if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
						// Child models override parent texture variables, so keep the first value seen.
						textures.putIfAbsent(entry.getKey(), new TextureValue(value.getAsString(), modelNamespace));
					}
				}
			}
			JsonElement parentElement = model.get("parent");
			if (parentElement != null && parentElement.isJsonPrimitive() && parentElement.getAsJsonPrimitive().isString()) {
				String parent = parentElement.getAsString().trim();
				if (parent.startsWith("builtin/")) {
					notes.add("Model uses built-in parent '" + parent + "' with no texture file.");
					current = null;
					break;
				}
				if (parent.isEmpty()) {
					current = null;
					break;
				}
				current = qualify(modelNamespace, parent);
				if (depth + 1 >= MAX_MODEL_DEPTH) {
					depthLimitReached = true;
				}
			} else {
				current = null;
				break;
			}
		}
		if (current != null) {
			if (visited.contains(current)) {
				notes.add("Model parent cycle stopped at " + current + ".");
			} else if (depthLimitReached) {
				notes.add("Model parent chain stopped at the depth limit.");
			}
		}
		Map<String, String> resolvedTextures = new LinkedHashMap<>();
		for (Map.Entry<String, TextureValue> entry : textures.entrySet()) {
			TextureValue resolved = resolveVariable(entry.getValue(), textures, 0);
			if (resolved == null) {
				notes.add("Unresolved texture variable for '" + entry.getKey() + "'.");
				continue;
			}
			resolvedTextures.put(entry.getKey(), qualify(resolved.namespace(), resolved.value()));
		}
		return new ModelChain(models, resolvedTextures, notes);
	}

	private static TextureValue resolveVariable(TextureValue current, Map<String, TextureValue> textures, int depth) {
		if (current == null || current.value() == null || current.value().isBlank()) {
			return null;
		}
		if (!current.value().startsWith("#")) {
			return current;
		}
		if (depth >= MAX_MODEL_DEPTH) {
			return null;
		}
		TextureValue target = textures.get(current.value().substring(1));
		if (target == null) {
			return null;
		}
		return resolveVariable(target, textures, depth + 1);
	}

	public static String qualify(String defaultNamespace, String reference) {
		if (reference == null) {
			return "";
		}
		String trimmed = reference.trim();
		if (trimmed.contains(":")) {
			return trimmed;
		}
		return safeNamespace(defaultNamespace) + ":" + trimmed;
	}

	private static String namespaceOf(String qualified, String fallback) {
		int colon = qualified.indexOf(':');
		return colon > 0 ? qualified.substring(0, colon) : fallback;
	}

	private static String safeNamespace(String namespace) {
		if (namespace == null || namespace.isBlank()) {
			return "minecraft";
		}
		String trimmed = namespace.trim();
		int colon = trimmed.indexOf(':');
		return colon > 0 ? trimmed.substring(0, colon) : trimmed;
	}
}
