# Changelog

## 0.2.0-alpha — UI, Inspector, Pack X-Ray, Performance Lab and Change Receipt (2026-12-15)

### Added

- **UI redesign**: nine-page dashboard (Overview, Modules, Inspector, Quick Actions, Pack X-Ray, Performance Lab, Change Receipt, Settings, About), icon sidebar, rounded panels, modern compact typography, scroll indicators, responsive two/one-column layouts, dark theme with five accent palettes and reduced-motion setting. No heavy blur/framebuffer passes or continuous allocations; original code-drawn icons.
- **Global search and command palette**: Overview search across modules, actions and keybinds; `Ctrl+K` palette with matching actions; keyboard navigation, mouse clicks, wheel scrolling and scroll-to-selection.
- **Default hotkey and fallback**: new/default Control Home hotkey is `F10`; existing saved bindings are preserved; client command `/control` opens Control Home as a reliable fallback (with optional page argument). Owner feedback showed `H` conflicted with Hotwire and `F10` worked after rebind.
- **Inspector improvements**: confirmed vs potential vs context-separated keybind classification (`ConflictKind`, `ConflictReport`), mod origin resolution from reliable metadata (`KeybindOriginResolver`), search by origin, filter cycle All / Conflicts / Potential / Context, direct rebind of one selected binding, free-key suggestions that never change other bindings, clearer Input Scope route summary.
- **Pack X-Ray**: blockstate variant/multipart selection, model parent chain resolution, texture variable resolution (`ModelResolver`), cache with reload invalidation and `cacheGeneration()`, bounded texture preview cache with cleanup on eviction/reload/shutdown (`PackXrayTextureCache`), targeted-block UI with pack candidates, texture tabs/previews and honest notes. Resource-pack inspection only; never hidden world data.
- **Performance Lab** (opt-in, disabled by default): bounded frame/tick ring buffers, average FPS, 1% low (p99 frame time), 5% low (p95 frame time), median/spike threshold, JVM memory, frame-time graph, manual benchmark sessions, local session store (`config/control-benchmarks.json`), A/B comparison, renderer/hardware info, detected optimization mods, sanitized local diagnostic copy. No automatic graphics changes and no optimizer inside Control.
- **Change Receipt**: local atomic baseline (`config/control-baseline.json`), mod ID/version comparison, supported Minecraft option changes, added/removed/updated display, previewable and copyable sanitized support report with explicit non-causal wording. No automatic mod install/delete/rollback.
- **Environment reporting**: launcher and modpack are shown as Unknown (no unreliable assumed `oneclient` mod ID); optional components (Sodium, Iris, ImmediatelyFast, Mod Menu, Hotwire, OneConfig, Polydium) are detected individually and safely; Fabric API is reported as the required dependency; renderer info comes from `RenderSystem.tryGetDevice()` with safe fallback.
- **Config**: accent color, reduced motion, Pack X-Ray enabled, Performance Lab enabled (default false), Change Receipt enabled; sanitized accent key; F10 default for new configs with legacy hotkeys preserved.
- **Tests**: new unit tests for conflict classification, model resolution, performance statistics and receipt diff; updated config/input tests (52 unit tests total). GameTest now covers new pages/modules, global search, Inspector classification/rebind/origin/suggestions, Pack X-Ray UI target + preview + cache invalidation, Performance Lab sessions/diagnostics/privacy, Change Receipt baseline/diff/report, `/control` opening via F10/old H behavior, accent/reduced motion, About renderer/components and updated on-disk config. Clean run 285 checks; compatibility run 288 checks.

### Changed

- Control Home rewritten around the new page set and responsive layout; preserved reflection-visible fields used by existing tests.
- `findOverlaps` now returns only confirmed gameplay overlaps; `analyze()` returns confirmed, potential and context-separated groups.
- Keybind entries include translation key and origin; Collector supports rebinding one mapping safely and saving options.
- Input Scope stages add `GAMEPLAY_ACTION` unobserved route step for F/Q; Space/E behavior unchanged.
- Pack X-Ray service extended from path heuristic to blockstate/model chain/texture role resolution, caching and target-block lookup.
- Docs, roadmap, compatibility, testing, handoff and agent memory updated for 0.2.0-alpha.

### Fixed

- Pack X-Ray texture resolution built an invalid `.json` texture path and produced no stone textures; fixed by resolving texture identifiers directly and `.png` resources.
- Vanilla stone/grass Pack X-Ray resolution now reports supported textures instead of missing resources.
- Narrow-layout clipping and truncation found in 0.2.0-alpha screenshot review: visible scroll indicators on scrollable pages and lists, dynamic card heights on About/Receipt/Performance, compact module rows showing all six modules, readable Inspector routes/previous-screen split, shortened labels/buttons, about card overflow fixes.
- Overview no longer labels potential context-shared bindings as active confirmed conflicts.
- About no longer counts Fabric API as an optional component or guesses OneClient installation.

### Verified

- `./gradlew build --console=plain`: success; **52 unit tests, 0 failures, 0 errors, 0 skipped**.
- Clean Fabric Client GameTest: **285 checks passed**, exit 0, 38 screenshots in local `artifacts/phase4/screenshots/`.
- Compatibility Client GameTest (Sodium `0.8.15+mc1.21.11`, Iris `1.10.8+mc1.21.11`, ImmediatelyFast `1.14.4+1.21.11`, Mod Menu `17.0.1`): **288 checks passed**, exit 0, 38 screenshots in local `artifacts/phase4/compat-screenshots/`.
- Isolated production JAR startup with `control-0.2.0-alpha.jar`:
  - Clean Fabric API: 49 loaded mods, reached `Sound engine started`, STARTUP_OK.
  - Full OneClient `v2.0.682` 1.21.11 mod set: 408 loaded mods including `control 0.2.0-alpha`, Hotwire `0.9.8.1-beta.2`, OneConfig `1.12.0`, Polydium `1.4.43`, AsyncLogger `2.2.3`, Sodium `0.8.15`, Iris `1.10.8`; reached `Sound engine started`, STARTUP_OK, no Control mixin errors.
- `build/libs` contains only `control-0.2.0-alpha.jar` (removed stale `control-0.1.1-alpha.jar` from local build output).

### Not yet verified / known limitations

- Owner's personal OneClient installation, interactive OneClient gameplay, and actual resource-pack override with a custom pack were not tested.
- Vulkan environment not available; no Vulkan compatibility claim.
- Performance Lab was functionally verified in an isolated test world; no real benchmark performance claims are made.
- Pack X-Ray reports resource-pack files only; it does not show atlas stitching, animated `.mcmeta` frames, shader overrides or complex rendered models.
- Human visual/interactive pass in a normal client with mouse and voice overlay overlap remains manual.

---

## 0.1.1-alpha — Startup packaging fix (2026-12-15)

### Fixed

- Reported startup crash `InvalidMixinException: com.gingewe.control.client.mixin.KeyboardHandlerMixin was not found during PREPARE` when `control-0.1.0-alpha-sources.jar` was installed instead of the production JAR. The sources JAR contained `fabric.mod.json`, `control.client.mixins.json` and `.java` sources, but no compiled `.class` files. Reproduced in an isolated Fabric Loader 0.20.1 production launch; `control-0.1.0-alpha.jar` started normally.
- Removed `java.withSourcesJar()` from `build.gradle` so `build/libs` contains only the installable remapped production JAR. Added a comment explaining why.

### Added

- `ProductionJarPackagingTest` (3 unit tests) inspecting the real remapped production JAR: expanded version/client entrypoint, all declared mixin classes present, no `.java` entries, no `-sources.jar` or `-dev.jar` in `build/libs`. The Gradle `test` task depends on `remapJar`.
- Isolated production-launch verification: `control-0.1.1-alpha.jar` started clean (49 mods) and with the full OneClient `v2.0.682` 1.21.11 mod set (408 loaded mods).

### Verified

- `./gradlew build`: 33 unit tests pass. Phase 2 GameTest results (218 clean / 221 compat) were not rerun for 0.1.1-alpha because no client/gameplay code changed.

### Not yet verified

- The user's personal OneClient installation and interactive gameplay were not tested.

---

## 0.1.0-alpha — Phase 2 (2026-12-15)

### Added

- Fabric Client GameTest suite (`src/gametest`, test mod `control-test`, `./gradlew runClientGameTest`): isolated flat test world, 218 automated client checks in clean Fabric 1.21.11 and 221 checks with optional compatibility mods, 28 screenshots per run under local `artifacts/phase2/`.
- Optional compatibility run `./gradlew runClientGameTest -PcontrolCompatMods` using verified Modrinth artifacts (Sodium `0.8.15+mc1.21.11`, Iris `1.10.8+mc1.21.11`, ImmediatelyFast `1.14.4+1.21.11`, Mod Menu `17.0.1`, Text Placeholder API `2.8.2+1.21.10`; Reflect `1.6.2` added to the dev runtime classpath only for ImmediatelyFast's nested jar).
- Experimental Pack X-Ray backend prototype (`PackXrayService`) for simple vanilla blocks using `ResourceManager.getResource/getResourceStack`, `Resource.sourcePackId()` and `PackRepository` pack names; validated by game-test checks; no UI yet.
- Performance Lab design and benchmarking research notes (`PERFORMANCE_LAB.md`); no module implemented yet.

### Changed

- Control Home default hotkey changed from `O` to `H` to remove the conflict with Iris's default "Shaderpack Selection Screen" (`O`); Input Scope arm default remains `I`. Existing config files keep their stored hotkey. (Later superseded by F10 in 0.2.0-alpha after OneClient Hotwire feedback.)
- Control Home UI polish from screenshot review; context-only keybind exclusions; Input Scope privacy/lifecycle hardening; optional Mod Menu bridge guards; Gradle GameTest setup.

### Verified

- Unit tests: 30 tests, 0 failures; clean GameTest 218 checks; compat GameTest 221 checks; `./gradlew build` passes; JAR `build/libs/control-0.1.0-alpha.jar`.

---

## 0.1.0-alpha — Initial checkpoint (2026-12-15)

First local alpha checkpoint for Minecraft 1.21.11 (Fabric, Java 21, official Mojang mappings).

### Added

- Fabric project scaffold with Gradle wrapper 9.8.2 and Loom 1.17.21, Loader 0.20.1, Fabric API 0.141.7+1.21.11.
- Pure-Java module system (`ControlModule`, `ModuleRegistry`) with toggle lifecycle callbacks.
- Local config persistence (`ConfigStore`, `ControlConfig`): versioning, defaults, repair, `.corrupt` backup recovery, atomic saves.
- Input Scope technical prototype: armed 5-second tracing for Space/E, bounded last-test memory, gameplay vs screen route correlation, text-entry disarm, bounded overlay renderer, three non-canceling client mixins plus Fabric screen/HUD events. Disabled by default and marked experimental.
- Control Home native UI: dark gradient layout, sidebar pages, searchable modules, module details, hotkey rebinding, config status.
- Inspector: previous-screen title/class/source/widgets, keybind list with overlap detection and filter, Mod Menu optional integration.
- Quick Actions palette: Control pages, vanilla settings screens, keybind/mod metadata search, local utility actions.
- Unit tests and documentation set.
