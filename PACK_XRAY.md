# Pack X-Ray — research and experimental prototype

Status: research complete for 1.21.11 resource APIs; small experimental backend prototype implemented and validated by the client game test. No user interface yet.

## Verified Minecraft 1.21.11 APIs (from Loom generated sources)

| API | Behavior confirmed in source |
| --- | --- |
| `ResourceManager.getResource(Identifier)` | Returns the winning `Resource` for a path, or empty. `MultiPackResourceManager` delegates by namespace; `FallbackResourceManager` scans pack entries from highest priority down and returns the first provider. |
| `ResourceManager.getResourceStack(Identifier)` | Returns every candidate `Resource` for the path (all packs that provide it). The prototype does not assume list ordering; it identifies the winner by matching the source pack id of `getResource`. |
| `Resource.sourcePackId()` / `Resource.source().packId()` | Pack id of the provider (for example `vanilla`). `Resource.open()` and `openAsReader()` read the winning resource. |
| `ResourceManager.listResourceStacks(String, Predicate)` / `listResources(...)` | Directory listing with all candidate stacks; not used by the prototype yet. |
| `PackRepository.getSelectedPacks()` and `Pack.getId()` / `getTitle()` / `getCompatibility()` / `getPackSource()` | Maps pack ids to display names and metadata. `Minecraft.getResourcePackRepository()` returns it. |
| `BuiltInRegistries.BLOCK.containsKey(Identifier)` | Checks that a block id is registered before reading model paths. |
| `PackResources.getResource(PackType, Identifier)` and pack filters | Pack filtering is applied by `FallbackResourceManager` when it builds stacks. |

## Prototype in Control

`src/client/java/com/gingewe/control/client/PackXrayService.java`

- `inspectResource(client, resourceId)` returns candidates with pack id, pack display name, resource path, winning flag and stack index.
- `inspectBlock(client, blockId)` handles simple vanilla blocks by path convention:
  - model: `models/block/<path>.json`
  - textures: reads the winning model JSON (`textures` object), ignores `#` variable references, resolves at most 4 textures to `textures/<path>.png`
- Returns a `BlockReport` with registration state, model path, model candidates and texture candidate stacks.
- Not called from render, tick or event hot paths. Reading resources is on-demand only.

Client game test checks (`ControlClientGameTest.checkPackXrayPrototype`, clean run):

- `minecraft:stone` resolves as a registered block.
- Stone model stack contains exactly one winning candidate: pack id `vanilla`, display name `Default`, path `minecraft:models/block/stone.json`.
- Stone texture `minecraft:textures/block/stone.png` resolves from the model JSON with one winning candidate from `vanilla`.
- Unknown block ids return an empty report without throwing.
- Missing resources return an empty candidate list.

## Limitations

- Path heuristic only covers blocks whose model is `block/<id>` (stone, dirt, planks and similar full blocks). Blocks with custom model names, blockstate variants, multipart models or parent-only texture definitions are not resolved correctly yet.
- Model parents and other referenced models are not inspected; only the winning model JSON's direct `textures` entries are read.
- Does not show final atlas stitching, animated `.mcmeta` frames, shader pack overrides (Iris) or the rendered output. It reports resource candidates only.
- Pack overlays and pack filters are handled inside vanilla resource loading for the returned stack, but the prototype does not label overlay origins or pack priority order.
- No caching and no UI. No eyedropper / looked-at block integration.

## Recommended next steps

1. Resolve the real model through the client block model system instead of path heuristics; verify the 1.21.11 blockstate/model loader APIs from generated sources first.
2. Add caching invalidated on `resourceManager` reload.
3. Add a small UI surface only after the override behavior is verified with a real resource pack in an isolated test instance.
4. Test with a resource pack that overrides `models/block/stone.json` and `textures/block/stone.png` to verify candidate ordering and pack names end to end.
