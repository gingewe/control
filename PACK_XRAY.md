# Pack X-Ray — implementation and limits

Status: implemented in 0.2.0-alpha. Targeted-block resource-pack inspection with model-chain resolution, candidates, cache invalidation, texture previews and a Control Home page. Not an ore or player X-ray: it reads resource-pack files only and never reveals hidden world information.

## Verified Minecraft 1.21.11 APIs

| API | Behavior confirmed in source / runtime |
| --- | --- |
| `ResourceManager.getResource(Identifier)` | Returns the winning `Resource` for a path, or empty. `FallbackResourceManager` scans pack entries from highest priority down and returns the first provider. |
| `ResourceManager.getResourceStack(Identifier)` | Returns every candidate `Resource` for the path (all packs that provide it). Control identifies the winner by matching the source pack id of `getResource`. |
| `Resource.sourcePackId()` / `Resource.source().packId()` | Pack id of the provider (for example `vanilla`, `fabric`, resource pack id). |
| `PackRepository.getSelectedPacks()` and `Pack.getId()` / `getTitle()` | Maps pack ids to display names and metadata. `Minecraft.getResourcePackRepository()` returns it. |
| `BuiltInRegistries.BLOCK.containsKey(Identifier)` | Checks that a block id is registered before reading model paths. |
| `NativeImage.read(InputStream)` | Decodes PNG/JPEG bytes into an image; closed on error/rejection paths. |
| `DynamicTexture(Supplier<String>, NativeImage)` | Uploads image in constructor; registered through `TextureManager.register(Identifier, AbstractTexture)`. |
| `TextureManager.release(Identifier)` | Releases dynamic preview textures on cache eviction, clear/reload and shutdown. |
| `ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(...)` | Clears Pack X-Ray report cache and previews on resource reload; increments `cacheGeneration()`. |
| `GuiGraphics.blit(Identifier, x1, y1, x2, y2, u0, v0, u1, v1)` | Draws texture preview box in the page. |

## Implementation

Pure Java (`src/main/java/com/gingewe/control/packxray/ModelResolver.java`, unit-tested):

- Picks a blockstate variant (simple `variants` first entry; conservative `multipart` handling with notes) and returns the variant key.
- Resolves model parent chain (`parent` links), detects cycles/missing parents, resolves `#variable` texture references, and records notes when resolution is incomplete/complex.
- Stops at built-in parents (`builtin/*`) honestly instead of guessing.

Client:

- `PackXrayService.targetBlock(client)` reads the current `BlockHitResult` and returns the block id under the crosshair (null when nothing is targeted).
- `PackXrayService.inspectBlock(client, blockId)` reads the blockstate JSON, resolves models through `ModelResolver` using the client `ResourceManager`, builds candidates for blockstate/model/texture stacks with pack id/name, winning flag and stack index, and caches reports keyed to the current resource manager (max 64). `clearCache()` increments `cacheGeneration()`.
- `BlockReport` fields: blockId, registered, modelPath, modelCandidates, textureCandidates, supported, blockstatePath, variantKey, blockstateCandidates, modelChain, textureRoles, notes.
- `PackXrayTextureCache` loads PNG bytes from the candidate stack resource with limits (4 MB file / 2048 px dimension), decodes and registers a `DynamicTexture`, keeps a bounded 24-entry cache, and releases textures on eviction, clear and resource reload/shutdown.
- Control Home → Pack X-Ray page: toolbar with target + `Inspect target` button, summary/status, reload notice, Notes card, Model and resource packs card (block, blockstate variant, blockstate pack candidates, model path, model pack candidates, model chain), Textures and preview card (texture tabs by role, preview box, selected path/pack/PNG size, candidate list with WIN/OVERRIDDEN labels). Page scrolls; all inspection is on demand (no render/tick hot path). When the module is disabled, the page shows an explanatory card; when resources reload, cached report/preview are cleared and the user is prompted to inspect again.

## Verified behavior

- Unit tests (`ModelResolverTest`, 4 tests): variant/multipart selection, model parent chain and texture variable resolution, missing parent/cycle notes, unsupported/missing model notes.
- GameTest backend clean run: `minecraft:stone` registered/supported, blockstate/model/texture records present, no notes, one winning vanilla model/texture candidate; unknown and missing blocks return empty reports.
- GameTest UI clean and compat runs: aiming down targets `minecraft:grass_block` in the isolated flat world; Pack X-Ray page resolves supported report (4 textures, 2 models), selects default texture tab, loads a texture preview, screenshot `05b-home-pack-xray-target`.
- Resource reload in GameTest increments `PackXrayService.cacheGeneration()` and keeps the client stable.

## Limitations

- Resource-pack inspection only; never hidden world information, ore/player locating, chunk data or server data.
- Does not show final atlas stitching, animated `.mcmeta` frames, shader pack overrides (Iris), GPU model rendering, or the rendered output after mods. It reports resource candidates only.
- Complex/weighted/multipart blockstate selection is conservative; unsupported or incomplete cases show Notes instead of inventing a model.
- No real custom resource-pack override test with a user-installed pack in this milestone; candidates are validated against the vanilla pack stack.
- Pack overlays and pack filters are handled inside vanilla resource loading for returned stacks; Control labels pack ids/names/titles from `PackRepository`.
- Previews are limited to 4 MB / 2048 px PNGs; unreadable/oversized textures show an explanatory error instead of a preview.

## Recommended next steps

1. Test with an isolated resource pack that overrides `models/block/stone.json` and `textures/block/stone.png` to verify candidate ordering and pack names end to end.
2. Improve multipart/weighted variant selection where vanilla APIs or safe parsing can support it honestly.
3. Add more complex block fixtures and screenshot review for texture tabs/candidate lists.
