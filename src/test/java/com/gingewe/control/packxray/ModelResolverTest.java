package com.gingewe.control.packxray;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ModelResolverTest {
	@Test
	void selectsDefaultVariantAndResolvesParentsAndTextureVariables() {
		JsonObject blockstate = JsonParser.parseString("""
				{"variants":{"normal":{"model":"block/oak_planks"},"axis=y":{"model":"block/oak_planks"}}}
				""").getAsJsonObject();
		ModelResolver.BlockModelPick pick = ModelResolver.pickBlockModel(blockstate);
		assertEquals("normal", pick.variantKey());
		assertEquals("block/oak_planks", pick.modelReference());
		assertFalse(pick.multipart());

		Map<String, JsonObject> models = Map.of(
				"minecraft:block/oak_planks", JsonParser.parseString("""
						{"parent":"minecraft:block/cube_all","textures":{"all":"minecraft:block/oak_planks"}}
						""").getAsJsonObject(),
				"minecraft:block/cube_all", JsonParser.parseString("""
						{"textures":{"particle":"#all"},"parent":"builtin/generated"}
						""").getAsJsonObject());
		ModelResolver.ModelChain chain = ModelResolver.resolve(models::get, "block/oak_planks", "minecraft");
		assertEquals("minecraft:block/oak_planks", chain.models().get(0));
		assertEquals("minecraft:block/oak_planks", chain.textures().get("all"));
		assertEquals("minecraft:block/oak_planks", chain.textures().get("particle"));
		assertTrue(chain.notes().stream().anyMatch(note -> note.contains("built-in parent")));
	}

	@Test
	void multipartUsesFirstUsablePartAndNotesIt() {
		JsonObject blockstate = JsonParser.parseString("""
				{"multipart":[{"when":{"north":"true"},"apply":{"model":"block/fence_side"}},
				{"apply":[{"model":"block/fence_post"}]}]}
				""").getAsJsonObject();
		ModelResolver.BlockModelPick pick = ModelResolver.pickBlockModel(blockstate);
		assertEquals("block/fence_side", pick.modelReference());
		assertTrue(pick.multipart());
		assertTrue(pick.notes().stream().anyMatch(note -> note.contains("Multipart")));
	}

	@Test
	void unsupportedAndMissingModelsAreReportedHonestly() {
		JsonObject empty = new JsonObject();
		ModelResolver.BlockModelPick pick = ModelResolver.pickBlockModel(empty);
		assertNull(pick.modelReference());
		assertFalse(pick.notes().isEmpty());
		ModelResolver.ModelChain chain = ModelResolver.resolve(id -> null, "block/missing", "minecraft");
		assertTrue(chain.models().isEmpty());
		assertTrue(chain.textures().isEmpty());
		assertTrue(chain.notes().stream().anyMatch(note -> note.contains("Missing model")));
	}

	@Test
	void childTexturesOverrideParentTextures() {
		Map<String, JsonObject> models = Map.of(
				"minecraft:block/custom", JsonParser.parseString("""
						{"parent":"minecraft:block/cube_all","textures":{"all":"minecraft:block/custom_side","particle":"#all"}}
						""").getAsJsonObject(),
				"minecraft:block/cube_all", JsonParser.parseString("""
						{"textures":{"all":"minecraft:block/stone","particle":"minecraft:block/stone"}}
						""").getAsJsonObject());
		ModelResolver.ModelChain chain = ModelResolver.resolve(models::get, "block/custom", "minecraft");
		assertEquals("minecraft:block/custom_side", chain.textures().get("all"), "child texture must win over parent texture");
		assertEquals("minecraft:block/custom_side", chain.textures().get("particle"), "parent variable must resolve against merged child texture");
		assertTrue(chain.notes().isEmpty());
	}

	@Test
	void multipartApplyArraysAndWeightedVariantsPickFirstUsableModelWithNotes() {
		JsonObject multipart = JsonParser.parseString("""
				{"multipart":[{"when":{"north":"true"},"apply":[]},
				{"apply":[{"model":"block/fence_side"},{"model":"block/fence_post"}]}]}
				""").getAsJsonObject();
		ModelResolver.BlockModelPick pick = ModelResolver.pickBlockModel(multipart);
		assertEquals("block/fence_side", pick.modelReference());
		assertEquals("multipart[1]", pick.variantKey());

		JsonObject weighted = JsonParser.parseString("""
				{"variants":{"":[{"model":"block/stone","weight":1},{"model":"block/granite","weight":5}],
				"axis=y":{"model":"block/stone"}}}
				""").getAsJsonObject();
		ModelResolver.BlockModelPick weightedPick = ModelResolver.pickBlockModel(weighted);
		assertEquals("block/stone", weightedPick.modelReference());
		assertTrue(weightedPick.notes().stream().anyMatch(note -> note.contains("2 variants")));
	}

	@Test
	void parentCyclesStopAtDepthLimit() {
		JsonObject self = JsonParser.parseString("{\"parent\":\"block/loop\",\"textures\":{\"all\":\"block/loop\"}}").getAsJsonObject();
		ModelResolver.ModelChain chain = ModelResolver.resolve(id -> self, "block/loop", "minecraft");
		assertEquals(1, chain.models().size());
		assertTrue(chain.notes().stream().anyMatch(note -> note.contains("cycle")));
	}

	@Test
	void relativeTexturesUseTheDeclaringModelNamespace() {
		Map<String, JsonObject> models = Map.of(
				"mymod:block/child", JsonParser.parseString("""
						{"parent":"block/base","textures":{"side":"block/child_side"}}
						""").getAsJsonObject(),
				"mymod:block/base", JsonParser.parseString("""
						{"parent":"minecraft:block/cube_all","textures":{"top":"block/base_top"}}
						""").getAsJsonObject(),
				"minecraft:block/cube_all", JsonParser.parseString("""
						{"textures":{"all":"block/stone"}}
						""").getAsJsonObject());
		ModelResolver.ModelChain chain = ModelResolver.resolve(models::get, "block/child", "mymod");
		assertEquals(java.util.List.of("mymod:block/child", "mymod:block/base", "minecraft:block/cube_all"),
				chain.models());
		assertEquals("mymod:block/child_side", chain.textures().get("side"));
		assertEquals("mymod:block/base_top", chain.textures().get("top"));
		assertEquals("minecraft:block/stone", chain.textures().get("all"));
	}

	@Test
	void parentCycleAtDepthBoundaryIsReportedAsCycleNotDepthLimit() {
		Map<String, JsonObject> models = new java.util.HashMap<>();
		for (int i = 0; i < 8; i++) {
			int next = (i + 1) % 8;
			models.put("minecraft:block/m" + i,
					JsonParser.parseString("{\"parent\":\"block/m" + next + "\"}").getAsJsonObject());
		}
		ModelResolver.ModelChain chain = ModelResolver.resolve(models::get, "block/m0", "minecraft");
		assertEquals(8, chain.models().size());
		assertTrue(chain.notes().stream().anyMatch(note -> note.contains("cycle")),
				() -> "expected a cycle note at the depth boundary, got " + chain.notes());
		assertFalse(chain.notes().stream().anyMatch(note -> note.contains("depth limit")),
				() -> "a boundary cycle is not a depth-limit truncation: " + chain.notes());
	}

	@Test
	void chainStopsHonestlyAtEightModels() {
		java.util.Map<String, JsonObject> models = new java.util.HashMap<>();
		for (int i = 0; i < 9; i++) {
			String parent = i < 8 ? "{\"parent\":\"block/m" + (i + 1) + "\"}" : "{}";
			models.put("minecraft:block/m" + i, JsonParser.parseString(parent).getAsJsonObject());
		}
		ModelResolver.ModelChain chain = ModelResolver.resolve(models::get, "block/m0", "minecraft");
		assertEquals(8, chain.models().size());
		assertTrue(chain.notes().stream().anyMatch(note -> note.contains("depth limit")));
	}
}
