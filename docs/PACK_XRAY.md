# Pack X-Ray — implementation and limits

Status: implemented and verified in `0.3.3-alpha`, retained unchanged through `0.4.0-alpha` (0.3.4/0.3.5/0.3.6) (unchanged from 0.3.2; 0.3.0 preview fix and 0.3.1 hardening retained; 0.3.2 caps JSON reads at 1 MB). Targeted-block resource-pack inspection with model-chain resolution, candidates, cache invalidation, texture previews and a Control Home page. Not an ore or player X-ray: it reads resource-pack files only and never reveals hidden world information.

`0.3.0-alpha` fix: the preview was rendered as a solid color because `GuiGraphics.blit` takes `(u0, u1, v0, v1)` on 1.21.11, and the old call passed `0, 0, 1, 1` (zero-width U range). `UiDraw.preview` now passes `(0.0F, 1.0F, 0.0F, 1.0F)`; the fix is verified by rendered screenshot pixel checks, not only texture registration.

`0.3.1-alpha` hardening: `PackXrayTextureCache` requires a valid PNG signature/IHDR before decode (`Texture preview requires a PNG file.`) and caches only successful previews, so malformed non-PNG files cannot allocate before rejection and failed previews cannot evict usable ones. `0.3.2-alpha` caps `PackXrayService.readJson` at 1 MB.

## Verified Minecraft 1.21.11 APIs

| API | Behavior confirmed in source / runtime |
| --- | --- |
| `ResourceManager.getResource(Identifier)` | Returns the winning `Resource` for a path, or empty. `FallbackResourceManager` scans pack entries from highest priority down and returns the first provider. |
| `ResourceManager.getResourceStack(Identifier)` | Returns every candidate `Resource` for the path (lowest-priority pack first). Control identifies the winner by matching the source pack id of `getResource`, not by stack index. |
| `Resource.sourcePackId()` / `Resource.source().packId()` | Pack id of the provider (for example `vanilla`, `fabric`, `file/...`). |
| `PackRepository.getSelectedPacks()` and `Pack.getId()` / `getTitle()` / `getDescription()` | Maps pack ids to labels. Folder/zip packs use the directory name as title and the readable `pack.mcmeta` description as description; Control shows the description for `file/` packs. |
| `pack.mcmeta` format 75 | Requires `min_format` and `max_format` in addition to `pack_format` for packs targeting above format 64; omitting them logs a metadata error and the pack is not applied. |
| `BuiltInRegistries.BLOCK.containsKey(Identifier)` | Checks that a block id is registered before reading model paths. |
| `NativeImage.read(InputStream)` | Decodes PNG/JPEG bytes into an image; Control validates PNG IHDR dimensions before decode and closes on failure paths only. |
| `DynamicTexture(Supplier<String>, NativeImage)` | Uploads image in constructor; registered through `TextureManager.register(Identifier, AbstractTexture)`. |
| `TextureManager.release(Identifier)` | Releases dynamic preview textures on cache eviction, clear/reload and shutdown. |
| `ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(...)` | Clears Pack X-Ray report cache and previews on resource reload; increments `cacheGeneration()`. |
| `GuiGraphics.blit(Identifier, x1, y1, x2, y2, u0, u1, v0, v1)` | On 1.21.11 the four floats are `(u0, u1, v0, v1)` (unlike older versions); `UiDraw.preview` passes `(0, 1, 0, 1)` to draw the full texture. Passing `(0, 0, 1, 1)` produced a zero-width UV column and a solid-color preview. |

## Implementation

Pure Java (`src/main/java/com/gingewe/control/packxray/ModelResolver.java`, unit-tested):

- Picks a blockstate variant (default `""`, then `normal`, then first entry; `multipart` uses the first usable model part with an honest note).
- Handles weighted/array `apply` values conservatively.
- Resolves model parent chain (`parent` links), detects cycles/missing/built-in parents and depth limit, resolves `#variable` texture references, and records notes when resolution is incomplete/complex.
- Child model textures override parent texture variables (`putIfAbsent` after child-first traversal).

Client:

- `PackXrayService.targetBlock(client)` reads the current `BlockHitResult` and returns the block id under the crosshair (null when nothing is targeted).
- `PackXrayService.inspectBlock(client, blockId)` reads the blockstate JSON, resolves models through `ModelResolver` using the client `ResourceManager`, builds candidates for blockstate/model/texture stacks with pack id/name, winning flag and stack index, and caches reports keyed to the current resource manager (max 64). `clearCache()` increments `cacheGeneration()`.
- `BlockReport` fields: blockId, registered, modelPath, modelCandidates, textureCandidates, supported, blockstatePath, variantKey, blockstateCandidates, modelChain, textureRoles, notes.
- `PackXrayTextureCache` loads bytes from the candidate stack resource with limits (4 MB file / 512 px display max), requires a valid PNG signature/IHDR before decoding, registers a `DynamicTexture`, caches only successful previews in a bounded 24-entry access-order LRU, and releases textures on eviction, clear and resource reload/shutdown. Failed decode/registration closes its own image/texture and is not cached; registered textures are released only through cache removal.
- Control Home → Pack X-Ray page (graphite redesign in 0.3.0): toolbar with target + `Inspect target` primary button, summary/status, reload notice, Notes card (reserved space for the "more lines" row), Model and resource packs card (dynamic height, block, blockstate variant, blockstate pack candidates, model path, model pack candidates, model chain), Textures and preview card (texture tabs by role, larger preview box drawn via `UiDraw.preview`, selected texture/pack/PNG size, candidate list with WIN/OVERRIDDEN labels and selected marker). The page records the rendered preview bounds (`xrayPreviewBoxX/Y/W/H`) for pixel verification. Derived wrapped note/chain lines are cached per report/width and reset on inspect. Page scrolls; all inspection is on demand (no render/tick hot path). When the module is disabled, the page shows a direct `Enable Pack X-Ray` control; when resources reload, cached report/preview are cleared and the user is prompted to inspect again.

## Verified behavior

- Unit tests (`ModelResolverTest`, 9 tests): variant/multipart selection, multipart apply arrays/weighted, child texture override, declaring-namespace relative textures, model parent chain and texture variable resolution, missing parent/cycle/depth-limit notes, cycle at the depth boundary reported as cycle, unsupported/missing model notes.
- GameTest backend clean run: `minecraft:stone` registered/supported, blockstate/model/texture records present, no notes, one winning vanilla model/texture candidate; unknown and missing blocks return empty reports.
- Complex vanilla blocks: `minecraft:oak_fence` multipart note and `minecraft:oak_log` multi-variant note; texture roles bounded to 4 per block.
- **Real custom resource pack override (GameTest)**: writes `resourcepacks/control-test-override` with format 75 metadata (`min_format`/`max_format`), `stone`/`grass_block` blockstates and models, and a generated 16×16 four-color PNG (red / green / blue / yellow quadrants) as `control_override.png`; reloads packs and enables it. Verifies:
  - `stone` blockstate stack has vanilla non-winning and override winning with description label `Control GameTest override pack`.
  - `stone` model candidates have override winning and vanilla shadowed.
  - `stone` texture candidates include winning `minecraft:textures/block/control_override.png` from the override pack, and the report is supported.
  - UI aimed at the flat-world grass block shows the override pack winning every texture, with preview loaded and decoded dimensions 16×16 in the `control` namespace.
  - **Rendered pixel regression (0.3.0)**: after scrolling to the preview card, the test captures `05c-home-pack-xray-override-details.png`, maps the recorded preview bounds from GUI coordinates to screenshot pixels, samples the four quadrant centers and asserts red, green, blue and yellow pixel values plus four distinct quantized colors. This verifies actual multi-colored rendered output, not just successful texture registration.
  - After removing the pack and reloading, vanilla wins again and the override texture is no longer a winning texture.
- Resource reload in GameTest increments `PackXrayService.cacheGeneration()` and keeps the client stable.
- 0.3.1 PNG precheck/no-error-cache change is covered by the existing four-color PNG override GameTest (preview still renders) and by the 0.3.4 non-PNG fixture GameTest (`control_test:bad_fixture`: rejected with `Texture preview requires a PNG file.` before decode, cache size unchanged, repeated error without eviction).
- Screenshots reviewed: `05b-home-pack-xray-target`, `05c-home-pack-xray-override-details`.

## Limitations

- Resource-pack inspection only; never hidden world information, ore/player locating, chunk data or server data.
- Does not show final atlas stitching, animated `.mcmeta` frames, shader pack overrides (Iris), GPU model rendering, or the rendered output after mods. It reports resource candidates only.
- Multipart/weighted blockstates show one representative part/model with notes instead of rendering or enumerating all combinations.
- Pack overlays and pack filters are handled inside vanilla resource loading for returned stacks; Control labels pack ids and folder descriptions from `PackRepository`.
- Previews are limited to 4 MB / 512 px; non-PNG, unreadable or oversized textures show an explanatory error instead of a preview, and failed previews are not cached.

## Recommended next steps

1. Add optional displayed enumeration of all blockstate variants/parts when parsing can stay honest and bounded.
2. Add more complex fixtures (weighted variants, transparent layers, missing texture variables) and narrow-window screenshots.
3. Consider explicit "hidden mod pack" descriptions where Fabric exposes pack metadata without guessing.
