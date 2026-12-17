package com.gingewe.control.client;

import com.gingewe.control.sound.SoundMixer;
import com.gingewe.control.sound.SoundResolver;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Read-only sound event inspection over the active resource-pack stack plus
 * local vanilla channel mixer calls. Never adds, removes or downloads sounds.
 */
public final class SoundInspectorService {
	private static final int MAX_JSON_CHARS = 1024 * 1024;
	private static final int MAX_CACHE = 64;
	private static ResourceManager cachedManager;
	private static List<String> cachedEvents;
	private static int cachedEventsGeneration = -1;
	private static final Map<String, InspectedEvent> CACHE = new HashMap<>();
	private static int cacheGeneration;

	private SoundInspectorService() {
	}

	public record VariantResources(SoundResolver.Variant variant, List<PackXrayService.ResourceCandidate> candidates) {
		public VariantResources {
			candidates = candidates == null ? List.of() : List.copyOf(candidates);
		}
	}

	public record InspectedEvent(Identifier eventId, SoundResolver.Report report,
			List<PackXrayService.ResourceCandidate> soundsJsonCandidates, List<VariantResources> variantResources,
			List<String> extraNotes) {
		public InspectedEvent {
			soundsJsonCandidates = soundsJsonCandidates == null ? List.of() : List.copyOf(soundsJsonCandidates);
			variantResources = variantResources == null ? List.of() : List.copyOf(variantResources);
			extraNotes = extraNotes == null ? List.of() : List.copyOf(extraNotes);
		}

		public List<String> allNotes() {
			if (extraNotes.isEmpty()) {
				return report.notes();
			}
			List<String> combined = new ArrayList<>(report.notes().size() + extraNotes.size());
			combined.addAll(report.notes());
			combined.addAll(extraNotes);
			return List.copyOf(combined);
		}

		public PackXrayService.ResourceCandidate winningSoundsJsonCandidate() {
			for (PackXrayService.ResourceCandidate candidate : soundsJsonCandidates) {
				if (candidate.winning()) {
					return candidate;
				}
			}
			return null;
		}
	}

	public record PreviewResult(boolean started, String message) {
	}

	/** Clears cached event lists and reports; called on resource reload. */
	public static void clearCache() {
		CACHE.clear();
		cachedManager = null;
		cachedEvents = null;
		cachedEventsGeneration = -1;
		cacheGeneration++;
	}

	public static int cacheGeneration() {
		return cacheGeneration;
	}

	/** Sorted union of loaded sound events and built-in sound event registry ids. */
	public static List<String> events(Minecraft client) {
		if (client == null) {
			return List.of();
		}
		ResourceManager manager = client.getResourceManager();
		if (manager != cachedManager || cachedEvents == null || cachedEventsGeneration != cacheGeneration) {
			cachedManager = manager;
			cachedEventsGeneration = cacheGeneration;
			TreeSet<String> ids = new TreeSet<>();
			if (client.getSoundManager() != null) {
				for (Identifier id : client.getSoundManager().getAvailableSounds()) {
					if (id != null) {
						ids.add(id.toString());
					}
				}
			}
			for (Identifier id : BuiltInRegistries.SOUND_EVENT.keySet()) {
				if (id != null) {
					ids.add(id.toString());
				}
			}
			cachedEvents = List.copyOf(ids);
		}
		return cachedEvents;
	}

	public static InspectedEvent inspect(Minecraft client, Identifier eventId) {
		if (client == null || eventId == null) {
			return emptyReport(eventId);
		}
		ResourceManager manager = client.getResourceManager();
		if (manager != cachedManager) {
			CACHE.clear();
			cachedManager = manager;
			cachedEvents = null;
			cachedEventsGeneration = -1;
		}
		String key = eventId.toString();
		InspectedEvent cached = CACHE.get(key);
		if (cached != null) {
			return cached;
		}
		InspectedEvent built = buildReport(client, eventId, key);
		if (CACHE.size() >= MAX_CACHE) {
			CACHE.clear();
		}
		CACHE.put(key, built);
		return built;
	}

	private static InspectedEvent emptyReport(Identifier eventId) {
		SoundResolver.Report report = new SoundResolver.Report(eventId == null ? "" : eventId.toString(), false, false,
				null, List.of(), List.of(), List.of("No sound event selected."));
		return new InspectedEvent(eventId, report, List.of(), List.of(), List.of());
	}

	private static InspectedEvent buildReport(Minecraft client, Identifier eventId, String key) {
		ResourceManager manager = client.getResourceManager();
		Map<String, String> labels = PackXrayService.packLabels(client);
		Identifier soundsJson = Identifier.fromNamespaceAndPath(eventId.getNamespace(), "sounds.json");
		List<Resource> stack = manager.getResourceStack(soundsJson);
		List<String> extraNotes = new ArrayList<>();
		List<SoundResolver.Layer> layers = new ArrayList<>();
		int start = Math.max(0, stack.size() - SoundResolver.MAX_LAYERS);
		if (start > 0) {
			extraNotes.add("Only the top " + SoundResolver.MAX_LAYERS + " sounds.json layers were inspected.");
		}
		for (int i = start; i < stack.size(); i++) {
			Resource resource = stack.get(i);
			String packId = resource.sourcePackId();
			String packName = labels.getOrDefault(packId, packId);
			layers.add(new SoundResolver.Layer(packId, packName, readText(resource)));
		}
		if (stack.isEmpty()) {
			extraNotes.add("No sounds.json resource was found for namespace '" + eventId.getNamespace() + "'.");
		}
		boolean registered = BuiltInRegistries.SOUND_EVENT.containsKey(eventId);
		SoundResolver.Report report = SoundResolver.resolve(key, registered, layers);
		List<PackXrayService.ResourceCandidate> soundsJsonCandidates = PackXrayService.inspectResource(client, soundsJson);
		List<VariantResources> resources = new ArrayList<>();
		for (SoundResolver.Variant variant : report.variants()) {
			if (!variant.file()) {
				resources.add(new VariantResources(variant, List.of()));
				continue;
			}
			Identifier path;
			try {
				path = Identifier.parse(variant.resourcePath());
			} catch (RuntimeException e) {
				extraNotes.add("Invalid sound file path: " + variant.resourcePath() + ".");
				resources.add(new VariantResources(variant, List.of()));
				continue;
			}
			List<PackXrayService.ResourceCandidate> candidates = PackXrayService.inspectResource(client, path);
			if (candidates.isEmpty()) {
				extraNotes.add("Missing sound file: " + variant.resourcePath() + ".");
			}
			resources.add(new VariantResources(variant, candidates));
		}
		return new InspectedEvent(eventId, report, soundsJsonCandidates, resources, extraNotes);
	}

	private static String readText(Resource resource) {
		try (BufferedReader reader = resource.openAsReader()) {
			StringBuilder text = new StringBuilder();
			char[] buffer = new char[4096];
			int read;
			while ((read = reader.read(buffer)) != -1) {
				if (text.length() + read > MAX_JSON_CHARS) {
					return null;
				}
				text.append(buffer, 0, read);
			}
			return text.toString();
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	/** Plays one short preview through the UI and Master channels (same route as vanilla sound previews). */
	public static PreviewResult preview(Minecraft client, Identifier eventId) {
		if (client == null || eventId == null || client.getSoundManager() == null) {
			return new PreviewResult(false, "Preview unavailable: sound engine is not ready.");
		}
		try {
			InspectedEvent inspected = inspect(client, eventId);
			if (!inspected.report().defined() || inspected.report().variants().isEmpty()) {
				return new PreviewResult(false, "Preview unavailable: no active sound variants for " + eventId + ".");
			}
			SoundEvent event = SoundEvent.createVariableRangeEvent(eventId);
			SoundEngine.PlayResult result = client.getSoundManager()
					.play(SimpleSoundInstance.forUI(event, 1.0F, 1.0F));
			if (result == SoundEngine.PlayResult.NOT_STARTED) {
				return new PreviewResult(false, "Preview did not start; the event has no usable file or the sound engine is unavailable.");
			}
			return new PreviewResult(true, "Preview requested through the UI and Master channels.");
		} catch (RuntimeException e) {
			return new PreviewResult(false, "Preview unavailable: sound engine error.");
		}
	}

	public static double sourceVolume(Minecraft client, SoundSource source) {
		if (client == null || client.options == null || source == null) {
			return 1.0;
		}
		try {
			return SoundMixer.clamp(client.options.getSoundSourceOptionInstance(source).get());
		} catch (RuntimeException e) {
			return 1.0;
		}
	}

	/** Sets one vanilla sound channel volume, saves options.txt and refreshes the category. */
	public static boolean setSourceVolume(Minecraft client, SoundSource source, double value) {
		if (client == null || client.options == null || source == null) {
			return false;
		}
		try {
			OptionInstance<Double> option = client.options.getSoundSourceOptionInstance(source);
			option.set(SoundMixer.clamp(value));
			client.options.save();
			if (client.getSoundManager() != null) {
				client.getSoundManager().refreshCategoryVolume(source);
			}
			return true;
		} catch (RuntimeException e) {
			return false;
		}
	}

	/** Translated vanilla channel label with an English fallback if a language key is missing. */
	public static String categoryLabel(SoundSource source) {
		if (source == null) {
			return "Unknown";
		}
		String key = switch (source) {
			case MASTER -> "soundCategory.master";
			case MUSIC -> "soundCategory.music";
			case RECORDS -> "soundCategory.record";
			case WEATHER -> "soundCategory.weather";
			case BLOCKS -> "soundCategory.block";
			case HOSTILE -> "soundCategory.hostile";
			case NEUTRAL -> "soundCategory.neutral";
			case PLAYERS -> "soundCategory.player";
			case AMBIENT -> "soundCategory.ambient";
			case VOICE -> "soundCategory.voice";
			case UI -> "soundCategory.ui";
		};
		String translated = Language.getInstance().getOrDefault(key);
		if (translated != null && !translated.isBlank() && !translated.equals(key)) {
			return translated;
		}
		return switch (source) {
			case MASTER -> "Master";
			case MUSIC -> "Music";
			case RECORDS -> "Records";
			case WEATHER -> "Weather";
			case BLOCKS -> "Blocks";
			case HOSTILE -> "Hostile";
			case NEUTRAL -> "Neutral";
			case PLAYERS -> "Players";
			case AMBIENT -> "Ambient";
			case VOICE -> "Voice";
			case UI -> "UI";
		};
	}

	/** Short English channel label for narrow mixer cells. */
	public static String shortCategoryLabel(SoundSource source) {
		if (source == null) {
			return "?";
		}
		return switch (source) {
			case MASTER -> "Master";
			case MUSIC -> "Music";
			case RECORDS -> "Jukebox";
			case WEATHER -> "Weather";
			case BLOCKS -> "Blocks";
			case HOSTILE -> "Hostile";
			case NEUTRAL -> "Friendly";
			case PLAYERS -> "Players";
			case AMBIENT -> "Ambient";
			case VOICE -> "Voice";
			case UI -> "UI";
		};
	}

	/** Translated subtitle text, or an empty string when the key has no translation. */
	public static String subtitleText(String key) {
		if (key == null || key.isBlank()) {
			return "";
		}
		String translated = Language.getInstance().getOrDefault(key);
		return translated == null || translated.isBlank() || translated.equals(key) ? "" : translated;
	}
}
