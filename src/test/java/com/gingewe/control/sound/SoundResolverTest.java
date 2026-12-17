package com.gingewe.control.sound;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SoundResolverTest {
	private static SoundResolver.Layer layer(String id, String name, String json) {
		return new SoundResolver.Layer(id, name, json);
	}

	@Test
	void resolvesFileVariantsAndDefaults() {
		String json = """
				{"block.stone.break":{"subtitle":"subtitles.block.generic.break","sounds":[
					"dig/stone1",
					{"name":"minecraft:dig/stone2","volume":0.6,"pitch":1.2,"weight":3,"stream":true,"preload":true,"attenuation_distance":8}
				]}}""";
		SoundResolver.Report report = SoundResolver.resolve("minecraft:block.stone.break", true,
				List.of(layer("vanilla", "Vanilla", json)));
		assertTrue(report.defined());
		assertTrue(report.registered());
		assertEquals("minecraft:block.stone.break", report.eventId());
		assertEquals("subtitles.block.generic.break", report.subtitleKey());
		assertEquals(2, report.variants().size());
		assertEquals(2, report.fileVariantCount());
		assertEquals(0, report.eventReferenceCount());
		assertEquals(1, report.layers().size());
		assertEquals("vanilla", report.layers().get(0).packId());
		assertEquals(2, report.layers().get(0).variantsAdded());

		SoundResolver.Variant first = report.variants().get(0);
		assertEquals("minecraft:dig/stone1", first.name());
		assertEquals("minecraft:sounds/dig/stone1.ogg", first.resourcePath());
		assertEquals("file", first.type());
		assertEquals(1.0F, first.volume());
		assertEquals(1.0F, first.pitch());
		assertEquals(1, first.weight());
		assertFalse(first.stream());
		assertFalse(first.preload());
		assertEquals(16, first.attenuationDistance());
		assertEquals("Vanilla", first.packName());

		SoundResolver.Variant second = report.variants().get(1);
		assertEquals("minecraft:sounds/dig/stone2.ogg", second.resourcePath());
		assertEquals(0.6F, second.volume());
		assertEquals(1.2F, second.pitch());
		assertEquals(3, second.weight());
		assertTrue(second.stream());
		assertTrue(second.preload());
		assertEquals(8, second.attenuationDistance());
		assertTrue(report.notes().isEmpty());
	}

	@Test
	void unqualifiedNamesDefaultToMinecraftWhileExplicitNamespaceIsKept() {
		String json = """
				{"test.sound":{"sounds":["local/sound","mymod:custom/sound"]}}""";
		SoundResolver.Report report = SoundResolver.resolve("mymod:test.sound", false,
				List.of(layer("mymod", "My Mod", json)));
		assertTrue(report.defined());
		assertEquals(2, report.variants().size());
		assertEquals("minecraft:sounds/local/sound.ogg", report.variants().get(0).resourcePath());
		assertEquals("mymod:sounds/custom/sound.ogg", report.variants().get(1).resourcePath());
		assertFalse(report.registered());
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("Not in the built-in sound-event registry")));
	}

	@Test
	void laterLayerAppendsVariantsAndKeepsOriginalSubtitle() {
		List<SoundResolver.Layer> layers = List.of(
				layer("vanilla", "Vanilla", "{\"block.stone.break\":{\"subtitle\":\"subtitles.original\",\"sounds\":[\"dig/stone1\"]}}"),
				layer("file/pack", "Extra Pack", "{\"block.stone.break\":{\"subtitle\":\"subtitles.ignored\",\"sounds\":[\"dig/stone2\"]}}"));
		SoundResolver.Report report = SoundResolver.resolve("minecraft:block.stone.break", true, layers);
		assertEquals("subtitles.original", report.subtitleKey());
		assertEquals(2, report.variants().size());
		assertEquals(2, report.layers().size());
		assertEquals("Extra Pack", report.layers().get(1).packName());
		assertEquals(1, report.layers().get(1).variantsAdded());
		assertFalse(report.layers().get(1).replace());
		assertFalse(report.layers().get(1).replacedEarlier());
		assertTrue(report.notes().isEmpty());
	}

	@Test
	void replaceLayerClearsEarlierVariantsAndUpdatesSubtitle() {
		List<SoundResolver.Layer> layers = List.of(
				layer("vanilla", "Vanilla", "{\"block.stone.break\":{\"subtitle\":\"subtitles.old\",\"sounds\":[\"dig/stone1\",\"dig/stone2\"]}}"),
				layer("file/override", "Override", "{\"block.stone.break\":{\"replace\":true,\"subtitle\":\"subtitles.new\",\"sounds\":[\"override:custom/stone\"]}}"));
		SoundResolver.Report report = SoundResolver.resolve("minecraft:block.stone.break", true, layers);
		assertTrue(report.defined());
		assertEquals("subtitles.new", report.subtitleKey());
		assertEquals(1, report.variants().size());
		assertEquals("override:sounds/custom/stone.ogg", report.variants().get(0).resourcePath());
		assertEquals("file/override", report.variants().get(0).packId());
		assertEquals(2, report.layers().size());
		assertTrue(report.layers().get(1).replace());
		assertTrue(report.layers().get(1).replacedEarlier());
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("replaces earlier definitions")));
	}

	@Test
	void eventReferenceVariantsAreReportedHonestly() {
		String json = """
				{"alias":{"sounds":[{"name":"block.stone.break","type":"event","volume":0.5,"pitch":1.5}]}}""";
		SoundResolver.Report report = SoundResolver.resolve("minecraft:alias", true,
				List.of(layer("vanilla", "Vanilla", json)));
		assertEquals(1, report.variants().size());
		SoundResolver.Variant variant = report.variants().get(0);
		assertTrue(variant.eventReference());
		assertFalse(variant.file());
		assertEquals("minecraft:block.stone.break", variant.name());
		assertNull(variant.resourcePath());
		assertEquals(0.5F, variant.volume());
		assertEquals(1.5F, variant.pitch());
		assertEquals(0, report.fileVariantCount());
		assertEquals(1, report.eventReferenceCount());
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("references sound event minecraft:block.stone.break")));
	}

	@Test
	void malformedEntriesAndLayersAreSkippedWithNotes() {
		String json = """
				{"mix":{"sounds":[
					42,
					"dig/good",
					{"name":"dig/stone1","volume":0},
					{"name":"dig/stone2","pitch":-1},
					{"name":"dig/stone3","weight":0},
					{"name":"dig/stone4","type":"bogus"},
					{"name":"Bad Name"}
				]}}""";
		List<SoundResolver.Layer> layers = List.of(
				layer("vanilla", "Vanilla", json),
				layer("broken", "Broken Pack", "{ not json"),
				layer("scalar", "Scalar Pack", "{\"mix\":\"not an object\"}"));
		SoundResolver.Report report = SoundResolver.resolve("minecraft:mix", true, layers);
		assertEquals(1, report.variants().size());
		assertEquals("minecraft:sounds/dig/good.ogg", report.variants().get(0).resourcePath());
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("not a string or object")));
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("volume must be a number greater than 0")));
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("pitch must be a number greater than 0")));
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("weight must be an integer greater than 0")));
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("unknown type 'bogus'")));
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("invalid sound name 'Bad Name'")));
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("could not be parsed")));
		assertTrue(report.notes().stream().anyMatch(note -> note.contains("is not a JSON object")));
	}

	@Test
	void missingEventEmptySoundsAndUnreadableLayerAreLabelled() {
		SoundResolver.Report missing = SoundResolver.resolve("example:missing", false,
				List.of(layer("vanilla", "Vanilla", "{}")));
		assertFalse(missing.defined());
		assertFalse(missing.registered());
		assertTrue(missing.variants().isEmpty());
		assertTrue(missing.notes().stream().anyMatch(note -> note.contains("No sounds.json entry was found")));
		assertTrue(missing.notes().stream().anyMatch(note -> note.contains("Not in the built-in sound-event registry")));

		SoundResolver.Report empty = SoundResolver.resolve("minecraft:empty", true,
				List.of(layer("vanilla", "Vanilla", "{\"empty\":{\"sounds\":[]}}")));
		assertTrue(empty.defined());
		assertTrue(empty.variants().isEmpty());
		assertTrue(empty.notes().stream().anyMatch(note -> note.contains("no sound variants")));
		assertTrue(empty.notes().stream().anyMatch(note -> note.contains("No active sound variants remain")));

		SoundResolver.Report unreadable = SoundResolver.resolve("minecraft:block.stone.break", true,
				List.of(layer("pack", "Pack", null)));
		assertFalse(unreadable.defined());
		assertTrue(unreadable.notes().stream().anyMatch(note -> note.contains("could not be read")));
	}

	@Test
	void variantAndLayerLimitsAreBounded() {
		StringBuilder sounds = new StringBuilder();
		for (int i = 0; i < 30; i++) {
			if (i > 0) {
				sounds.append(',');
			}
			sounds.append("\"dig/sound").append(i).append("\"");
		}
		String json = "{\"limit\":{\"sounds\":[" + sounds + "]}}";
		SoundResolver.Report many = SoundResolver.resolve("minecraft:limit", true,
				List.of(layer("vanilla", "Vanilla", json)));
		assertEquals(SoundResolver.MAX_VARIANTS, many.variants().size());
		assertTrue(many.notes().stream().anyMatch(note -> note.contains("truncated at " + SoundResolver.MAX_VARIANTS)));

		List<SoundResolver.Layer> layers = new ArrayList<>();
		layers.add(layer("old", "Old", "{\"limit\":{\"sounds\":[\"dig/old\"]}}"));
		for (int i = 0; i < 17; i++) {
			layers.add(layer("empty" + i, "Empty " + i, "{}"));
		}
		SoundResolver.Report limited = SoundResolver.resolve("minecraft:limit", true, layers);
		assertFalse(limited.defined());
		assertTrue(limited.notes().stream().anyMatch(note -> note.contains("Only the top " + SoundResolver.MAX_LAYERS)));
	}

	@Test
	void filterMatchesTokensCaseInsensitively() {
		List<String> ids = List.of("minecraft:block.stone.break", "minecraft:ui.button.click", "mod:custom.sound");
		assertEquals(ids, SoundResolver.filter(ids, ""));
		assertEquals(ids, SoundResolver.filter(ids, null));
		assertEquals(List.of("minecraft:block.stone.break"), SoundResolver.filter(ids, "STONE"));
		assertEquals(List.of("minecraft:block.stone.break"), SoundResolver.filter(ids, "block break"));
		assertEquals(List.of("mod:custom.sound"), SoundResolver.filter(ids, "mod"));
		assertTrue(SoundResolver.filter(ids, "zzz").isEmpty());
		assertTrue(SoundResolver.filter(List.of(), "stone").isEmpty());
		assertTrue(SoundResolver.filter(null, "stone").isEmpty());
	}

	@Test
	void qualifyAndInvalidEventIds() {
		assertEquals("minecraft:dig/stone1", SoundResolver.qualify("dig/stone1"));
		assertEquals("mymod:path/name", SoundResolver.qualify("mymod:path/name"));
		assertNull(SoundResolver.qualify("Upper"));
		assertNull(SoundResolver.qualify("a:b:c"));
		assertNull(SoundResolver.qualify("missing:"));
		assertNull(SoundResolver.qualify(":path"));
		assertNull(SoundResolver.qualify(""));
		assertNull(SoundResolver.qualify(null));

		SoundResolver.Report invalid = SoundResolver.resolve("Bad Event", true, List.of());
		assertFalse(invalid.defined());
		assertTrue(invalid.variants().isEmpty());
		assertTrue(invalid.notes().stream().anyMatch(note -> note.contains("Invalid sound event id")));
	}
}
