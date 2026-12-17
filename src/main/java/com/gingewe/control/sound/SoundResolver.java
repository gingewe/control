package com.gingewe.control.sound;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Pure-Java reader for layered {@code sounds.json} resources. It mirrors the
 * relevant merge rules of Minecraft's SoundManager (later layers append
 * variants, {@code replace: true} starts a new definition, unqualified sound
 * names default to the minecraft namespace) without touching game classes.
 */
public final class SoundResolver {
	public static final int MAX_LAYERS = 16;
	public static final int MAX_VARIANTS = 24;
	public static final int MAX_NOTES = 32;

	private static final String NAMESPACE_CHARS = "abcdefghijklmnopqrstuvwxyz0123456789_.-";
	private static final String PATH_CHARS = "abcdefghijklmnopqrstuvwxyz0123456789/._-";

	/** One candidate {@code assets/<namespace>/sounds.json} resource, ordered low to high priority. */
	public record Layer(String packId, String packName, String soundsJson) {
	}

	public record Variant(String name, String resourcePath, String type, float volume, float pitch, int weight,
			boolean stream, boolean preload, int attenuationDistance, String packId, String packName) {
		public Variant {
			name = name == null ? "" : name;
			type = type == null ? "file" : type;
			packId = packId == null ? "" : packId;
			packName = packName == null ? "" : packName;
		}

		public boolean file() {
			return "file".equals(type);
		}

		public boolean eventReference() {
			return "event".equals(type);
		}
	}

	public record LayerInfo(String packId, String packName, boolean replace, int variantsAdded,
			boolean replacedEarlier, String subtitleKey) {
		public LayerInfo {
			packId = packId == null ? "" : packId;
			packName = packName == null ? "" : packName;
		}
	}

	public record Report(String eventId, boolean registered, boolean defined, String subtitleKey,
			List<LayerInfo> layers, List<Variant> variants, List<String> notes) {
		public Report {
			eventId = eventId == null ? "" : eventId;
			layers = layers == null ? List.of() : List.copyOf(layers);
			variants = variants == null ? List.of() : List.copyOf(variants);
			notes = notes == null ? List.of() : List.copyOf(notes);
		}

		public int fileVariantCount() {
			int count = 0;
			for (Variant variant : variants) {
				if (variant.file()) {
					count++;
				}
			}
			return count;
		}

		public int eventReferenceCount() {
			int count = 0;
			for (Variant variant : variants) {
				if (variant.eventReference()) {
					count++;
				}
			}
			return count;
		}
	}

	private static final class Accumulator {
		private final List<Variant> variants = new ArrayList<>();
		private final List<LayerInfo> layers = new ArrayList<>();
		private final List<String> notes = new ArrayList<>();
		private boolean notesTruncated;
		private String subtitleKey;
		private boolean defined;

		private void note(String text) {
			if (text == null || text.isBlank()) {
				return;
			}
			if (notes.size() >= MAX_NOTES) {
				if (!notesTruncated) {
					notes.add("Additional notes were omitted.");
					notesTruncated = true;
				}
				return;
			}
			notes.add(text);
		}
	}

	private SoundResolver() {
	}

	/**
	 * Resolves one qualified sound event id against the given {@code sounds.json} layers.
	 * Layers must be ordered from lowest to highest resource-pack priority.
	 */
	public static Report resolve(String eventId, boolean registered, List<Layer> layers) {
		Accumulator out = new Accumulator();
		String rawEventId = eventId == null ? "" : eventId;
		String normalizedEvent = qualify(eventId);
		if (normalizedEvent == null) {
			out.note("Invalid sound event id: " + (rawEventId.isBlank() ? "(none)" : rawEventId) + ".");
			return new Report(rawEventId, registered, false, null, List.of(), List.of(), out.notes);
		}
		String[] eventParts = split(normalizedEvent);
		String namespace = eventParts[0];
		String path = eventParts[1];
		List<Layer> effectiveLayers = layers == null ? List.of() : layers;
		int start = 0;
		if (effectiveLayers.size() > MAX_LAYERS) {
			start = effectiveLayers.size() - MAX_LAYERS;
			out.note("Only the top " + MAX_LAYERS + " sounds.json layers were inspected.");
		}
		for (int i = start; i < effectiveLayers.size(); i++) {
			Layer layer = effectiveLayers.get(i);
			String packName = layerName(layer);
			String packId = layer == null || layer.packId() == null ? "" : layer.packId();
			if (layer == null || layer.soundsJson() == null || layer.soundsJson().isBlank()) {
				out.note("Pack '" + packName + "': sounds.json could not be read.");
				continue;
			}
			JsonObject root = parseRoot(layer.soundsJson(), packName, out);
			if (root == null) {
				continue;
			}
			JsonElement entryElement = root.get(path);
			if (entryElement == null) {
				continue;
			}
			if (!entryElement.isJsonObject()) {
				out.note("Pack '" + packName + "': entry '" + path + "' is not a JSON object.");
				continue;
			}
			JsonObject entry = entryElement.getAsJsonObject();
			boolean replace = false;
			JsonElement replaceElement = entry.get("replace");
			if (replaceElement != null) {
				if (isBoolean(replaceElement)) {
					replace = replaceElement.getAsBoolean();
				} else {
					out.note("Pack '" + packName + "': replace is not a boolean; false assumed.");
				}
			}
			String layerSubtitle = stringValue(entry.get("subtitle"));
			boolean replacedEarlier = false;
			if (out.defined && replace) {
				replacedEarlier = true;
				out.variants.clear();
				out.subtitleKey = layerSubtitle;
				out.note("Pack '" + packName + "' replaces earlier definitions for " + normalizedEvent + ".");
			} else if (!out.defined) {
				out.subtitleKey = layerSubtitle;
			}
			out.defined = true;
			int added = appendSounds(entry, out, packId, packName);
			out.layers.add(new LayerInfo(packId, packName, replace, added, replacedEarlier, layerSubtitle));
		}
		if (!out.defined) {
			out.note("No sounds.json entry was found for " + normalizedEvent + ".");
		}
		if (!registered) {
			out.note("Not in the built-in sound-event registry; registry lookups and /playsound do not know this id.");
		} else if (out.defined && out.variants.isEmpty()) {
			out.note("No active sound variants remain for " + normalizedEvent + ".");
		}
		return new Report(normalizedEvent, registered, out.defined, out.subtitleKey, out.layers, out.variants, out.notes);
	}

	private static JsonObject parseRoot(String text, String packName, Accumulator out) {
		try {
			JsonElement parsed = JsonParser.parseString(text);
			if (parsed == null || !parsed.isJsonObject()) {
				out.note("Pack '" + packName + "': sounds.json is not a JSON object.");
				return null;
			}
			return parsed.getAsJsonObject();
		} catch (RuntimeException e) {
			out.note("Pack '" + packName + "': sounds.json could not be parsed.");
			return null;
		}
	}

	private static int appendSounds(JsonObject entry, Accumulator out, String packId, String packName) {
		JsonElement soundsElement = entry.get("sounds");
		if (soundsElement == null) {
			out.note("Pack '" + packName + "': entry has no sounds array.");
			return 0;
		}
		if (!soundsElement.isJsonArray()) {
			out.note("Pack '" + packName + "': sounds is not an array.");
			return 0;
		}
		JsonArray array = soundsElement.getAsJsonArray();
		if (array.isEmpty()) {
			out.note("Pack '" + packName + "': entry has no sound variants.");
			return 0;
		}
		int added = 0;
		for (int i = 0; i < array.size(); i++) {
			if (out.variants.size() >= MAX_VARIANTS) {
				out.note("Sound variant list truncated at " + MAX_VARIANTS + " entries.");
				break;
			}
			Variant variant = parseVariant(array.get(i), packId, packName, i, out);
			if (variant == null) {
				continue;
			}
			if (variant.eventReference()) {
				out.note("Pack '" + packName + "': variant " + (i + 1) + " references sound event " + variant.name() + ".");
			}
			out.variants.add(variant);
			added++;
		}
		return added;
	}

	private static Variant parseVariant(JsonElement element, String packId, String packName, int index, Accumulator out) {
		String label = "Pack '" + packName + "' variant " + (index + 1);
		String rawName;
		boolean file = true;
		float volume = 1.0F;
		float pitch = 1.0F;
		int weight = 1;
		boolean stream = false;
		boolean preload = false;
		int attenuation = 16;
		if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
			rawName = element.getAsString();
		} else if (element != null && element.isJsonObject()) {
			JsonObject object = element.getAsJsonObject();
			if (stringValue(object.get("name")) == null) {
				out.note(label + ": missing name; skipped.");
				return null;
			}
			rawName = stringValue(object.get("name"));
			String type = "file";
			JsonElement typeElement = object.get("type");
			if (typeElement != null) {
				if (!typeElement.isJsonPrimitive() || !typeElement.getAsJsonPrimitive().isString()) {
					out.note(label + ": invalid type; skipped.");
					return null;
				}
				type = typeElement.getAsString();
				if (!"file".equals(type) && !"event".equals(type)) {
					out.note(label + ": unknown type '" + type + "'; skipped.");
					return null;
				}
			}
			file = "file".equals(type);
			Float parsedVolume = optionalFloat(object, "volume", 1.0F);
			if (parsedVolume == null || !(parsedVolume > 0.0F)) {
				out.note(label + ": volume must be a number greater than 0; skipped.");
				return null;
			}
			volume = parsedVolume;
			Float parsedPitch = optionalFloat(object, "pitch", 1.0F);
			if (parsedPitch == null || !(parsedPitch > 0.0F)) {
				out.note(label + ": pitch must be a number greater than 0; skipped.");
				return null;
			}
			pitch = parsedPitch;
			Integer parsedWeight = optionalInt(object, "weight", 1);
			if (parsedWeight == null || parsedWeight <= 0) {
				out.note(label + ": weight must be an integer greater than 0; skipped.");
				return null;
			}
			weight = parsedWeight;
			Boolean parsedStream = optionalBoolean(object, "stream");
			if (parsedStream == null && object.has("stream")) {
				out.note(label + ": stream is not a boolean; false assumed.");
			}
			stream = Boolean.TRUE.equals(parsedStream);
			Boolean parsedPreload = optionalBoolean(object, "preload");
			if (parsedPreload == null && object.has("preload")) {
				out.note(label + ": preload is not a boolean; false assumed.");
			}
			preload = Boolean.TRUE.equals(parsedPreload);
			Integer parsedAttenuation = optionalInt(object, "attenuation_distance", 16);
			if (parsedAttenuation == null) {
				out.note(label + ": attenuation_distance is not a number; 16 assumed.");
				parsedAttenuation = 16;
			}
			attenuation = parsedAttenuation;
		} else {
			out.note(label + ": entry is not a string or object; skipped.");
			return null;
		}
		String qualified = qualify(rawName);
		if (qualified == null) {
			out.note(label + ": invalid sound name '" + rawName + "'; skipped.");
			return null;
		}
		if (!file) {
			return new Variant(qualified, null, "event", volume, pitch, weight, stream, preload, attenuation,
					packId, packName);
		}
		String[] parts = split(qualified);
		String resourcePath = parts[0] + ":sounds/" + parts[1] + ".ogg";
		return new Variant(qualified, resourcePath, "file", volume, pitch, weight, stream, preload, attenuation,
				packId, packName);
	}

	private static Float optionalFloat(JsonObject object, String key, float fallback) {
		JsonElement element = object.get(key);
		if (element == null) {
			return fallback;
		}
		if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
			return null;
		}
		try {
			float value = element.getAsFloat();
			return Float.isFinite(value) ? value : null;
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static Integer optionalInt(JsonObject object, String key, int fallback) {
		JsonElement element = object.get(key);
		if (element == null) {
			return fallback;
		}
		if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
			return null;
		}
		try {
			return element.getAsInt();
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static Boolean optionalBoolean(JsonObject object, String key) {
		JsonElement element = object.get(key);
		if (element == null) {
			return Boolean.FALSE;
		}
		if (!isBoolean(element)) {
			return null;
		}
		return element.getAsBoolean();
	}

	private static boolean isBoolean(JsonElement element) {
		return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean();
	}

	private static String stringValue(JsonElement element) {
		if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
			return element.getAsString();
		}
		return null;
	}

	private static String layerName(Layer layer) {
		if (layer == null || layer.packName() == null || layer.packName().isBlank()) {
			return "Unknown pack";
		}
		return layer.packName();
	}

	/**
	 * Filters sorted sound event ids with case-insensitive tokens; every
	 * whitespace-separated token must occur in the id. A blank query keeps all ids.
	 */
	public static List<String> filter(List<String> ids, String query) {
		if (ids == null || ids.isEmpty()) {
			return List.of();
		}
		if (query == null || query.isBlank()) {
			return List.copyOf(ids);
		}
		String[] tokens = query.trim().toLowerCase(Locale.ROOT).split("\\s+");
		List<String> result = new ArrayList<>();
		for (String id : ids) {
			if (id == null) {
				continue;
			}
			String lower = id.toLowerCase(Locale.ROOT);
			boolean matches = true;
			for (String token : tokens) {
				if (!token.isEmpty() && !lower.contains(token)) {
					matches = false;
					break;
				}
			}
			if (matches) {
				result.add(id);
			}
		}
		return List.copyOf(result);
	}

	/**
	 * Qualifies a resource location the same way unqualified names in
	 * {@code sounds.json} resolve: the missing namespace defaults to minecraft.
	 * Returns null for names that are not valid resource locations.
	 */
	public static String qualify(String name) {
		if (name == null) {
			return null;
		}
		String trimmed = name.trim();
		if (trimmed.isEmpty()) {
			return null;
		}
		String namespace = "minecraft";
		String path;
		int colon = trimmed.indexOf(':');
		if (colon >= 0) {
			if (colon == 0 || colon == trimmed.length() - 1 || trimmed.indexOf(':', colon + 1) >= 0) {
				return null;
			}
			namespace = trimmed.substring(0, colon);
			path = trimmed.substring(colon + 1);
		} else {
			path = trimmed;
		}
		if (!validPart(namespace, NAMESPACE_CHARS) || !validPart(path, PATH_CHARS)) {
			return null;
		}
		if (namespace.length() > 128 || path.length() > 512) {
			return null;
		}
		return namespace + ":" + path;
	}

	private static boolean validPart(String value, String allowed) {
		if (value.isEmpty()) {
			return false;
		}
		for (int i = 0; i < value.length(); i++) {
			if (allowed.indexOf(value.charAt(i)) < 0) {
				return false;
			}
		}
		return true;
	}

	private static String[] split(String qualified) {
		int colon = qualified.indexOf(':');
		return new String[] {qualified.substring(0, colon), qualified.substring(colon + 1)};
	}
}
