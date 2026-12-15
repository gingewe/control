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
	void parentCyclesStopAtDepthLimit() {
		JsonObject self = JsonParser.parseString("{\"parent\":\"block/loop\",\"textures\":{\"all\":\"block/loop\"}}").getAsJsonObject();
		ModelResolver.ModelChain chain = ModelResolver.resolve(id -> self, "block/loop", "minecraft");
		assertEquals(1, chain.models().size());
		assertTrue(chain.notes().stream().anyMatch(note -> note.contains("cycle")));
	}
}
