# Development

## Environment

Verified on 2026-12-15 (Windows 11, Git Bash):

- JDK: Eclipse Temurin 21.0.13.1 (the Gradle JVM must be Java 21)
- Gradle wrapper: 9.8.2 (committed wrapper; no system Gradle needed)
- Fabric Loom: 1.17.21 via plugin `net.fabricmc.fabric-loom-remap`
- Minecraft: 1.21.11 (obfuscated release)
- Mappings: official Mojang mappings (`loom.officialMojangMappings()`)
- Fabric Loader: 0.20.1
- Fabric API: 0.141.7+1.21.11
- Tests: JUnit Jupiter 6.1.3, platform launcher 6.1.3; Fabric Client GameTest API 4.3.5+bfe9fcf43e
- Gson: 2.13.2 (matches the version shipped with Minecraft 1.21.11; declared explicitly for tests)

Loom 1.18 and newer require a Java 25 Gradle JVM. Loom 1.17.21 is the newest stable line compatible with Java 21 and Gradle 9.8.2. Do not bump Loom to 1.18+ without a Java 25 Gradle runtime.

## Commands

Windows PowerShell or cmd:

```bat
gradlew.bat build
gradlew.bat test
gradlew.bat runClient
gradlew.bat runClientGameTest
gradlew.bat genSources
```

Git Bash on Windows:

```bash
./gradlew build
./gradlew test
./gradlew runClient
./gradlew runClientGameTest
./gradlew runClientGameTest -PcontrolCompatMods
./gradlew genSources
```

- `build` compiles main + client source sets, runs unit tests and remaps the production JAR to `build/libs/control-0.4.0-alpha.jar`. The build intentionally does not produce a sources JAR: a sources JAR containing `fabric.mod.json` and mixin configs without classes is loaded as a broken mod and crashes during Mixin `PREPARE`. `ProductionJarPackagingTest` (4 unit tests, with `test` depending on `remapJar`) checks the remapped JAR contains all declared mixin classes, has an expanded version, contains the icon entry and no `.java` entries, and that `build/libs` contains exactly one production JAR (no `-sources.jar` or `-dev.jar`). Only `build/libs/control-<version>.jar` is installable. Remove old local alpha JARs from `build/libs` so only the current JAR remains (0.2.0/0.2.1/0.3.0 archived under ignored `artifacts/phase4-0.2.0/`, `artifacts/phase4-0.2.1/`, `artifacts/phase4-0.3.0/`; 0.3.1 under `artifacts/phase5-0.3.1/`; 0.3.2 under `artifacts/phase5-0.3.2/`; 0.3.3 under `artifacts/phase5-0.3.3/`; 0.3.4 under `artifacts/phase5-0.3.4/` and 0.3.5 under `artifacts/phase5-0.3.5/` as copies rebuilt from commits `9b65da3`/`b1dc1f2`; verified 0.3.6 archived at `artifacts/phase5-0.3.6/control-0.3.6-alpha.jar`).
- `runClient` starts a disposable development client in `run/` (ignored by Git). Logs are written to `run/logs/latest.log`. Never automate inputs or touch the owner's personal Minecraft/OneClient instance.
- `runClientGameTest` runs the Fabric Client GameTest suite in an isolated flat test world under `build/run/clientGameTest` (EULA accepted for the isolated server, `clearRunDirectory = true`, test username `Player0`, stale test `config/control.json` deleted first by the `clearGameTestConfig` task). It writes 72 screenshots to `artifacts/phase4/screenshots/` and does not touch the normal `run/` client or personal worlds. Generated evidence under `artifacts/` is local and excluded via `.git/info/exclude`; do not commit screenshots or logs with local paths.
- `runClientGameTest -PcontrolCompatMods` enables the conditional compatibility dependency block in `build.gradle` (Sodium, Iris, ImmediatelyFast, Mod Menu, Text Placeholder API from Modrinth Maven; `net.lenni0451:Reflect:1.6.2` as a dev runtime library for ImmediatelyFast's nested jar) and writes 74 screenshots to `artifacts/phase4/compat-screenshots/`. Normal builds never download these mods. Hotwire is not in this block: its nested `hotwire-core.jar` language adapter `hotwire_part` (`dev.moon.hotwire.fabric.EarlyPart`) is not exposed on the Loom dev classpath and the nested jar is intermediary-mapped. Hotwire is verified in the isolated production OneClient startup (`build/tmp/prodtest/run-client.mjs oneclient-full`), not in the dev GameTest.
- `genSources` decompiles the mapped 1.21.11 sources into Loom cache source JARs. Use them to verify signatures before editing mixins.

## Version-specific API notes (1.21.11, verified from generated sources/runtime)

- Input events are records: `KeyEvent(key, scancode, modifiers)` and `MouseButtonEvent(x, y, buttonInfo)`.
- `Screen.keyPressed(KeyEvent)`, `GuiEventListener.mouseClicked(MouseButtonEvent, boolean)`, `mouseScrolled(double, double, double, double)`.
- `KeyboardHandler.keyPress(long, int action, KeyEvent)` is private; the mixin targets `keyPress(JILnet/minecraft/client/input/KeyEvent;)V`.
- `KeyMapping.Category` is a registered record category with `id()` and `label()`; categories include `MISC`, `GAMEPLAY`, `DEBUG` (`minecraft:debug`) and `SPECTATOR` (`minecraft:spectator`). Debug keybinds require the F3 modifier; spectator bindings apply only in spectator mode. Both are context-only for Control's overlap classification; a context-only key sharing a normal key is reported as potential, not confirmed.
- `KeyMapping.setKey` updates only the instance key; call `KeyMapping.resetMapping()` after changing keys so `KeyMapping.set/click` dispatch uses the new key. `Options.save()` persists key mappings and options to `options.txt`. `InputConstants.Type.MOUSE.getOrCreate(button)` creates mouse key bindings.
- HUD rendering uses Fabric `HudElementRegistry.addLast(Identifier, HudElement)`; `Identifier` is `net.minecraft.resources.Identifier`. On 1.21.11 `GuiGraphics.blit(Identifier, x1, y1, x2, y2, u0, u1, v0, v1)` takes the four floats as `(u0, u1, v0, v1)` — `UiDraw.preview` passes `(0.0F, 1.0F, 0.0F, 1.0F)` for the full texture; older-style `(0, 0, 1, 1)` gives a zero-width U range and a solid-color preview. Scissor is `enableScissor/disableScissor`.
- `GameRenderer.render(DeltaTracker, boolean)` at HEAD is the per-frame Performance Lab hook (`GameRendererMixin` → `ControlClient.onRenderFrame()`). Fabric HUD callbacks can be throttled by client mods/overlays, so they are not used for frame timing.
- `Util` is `net.minecraft.util.Util`; `RenderSystem.tryGetDevice()` returns a `GpuDevice` with backend/renderer/vendor/version/implementation info when available (wrap in try/catch and fall back to Unknown). Cache renderer summary per screen rather than per frame.
- `InputConstants.getKey(String)` parses key names such as `key.keyboard.f10`; `KeyEvent.hasControlDown()` exists.
- Button labels and widget messages are `Component`.
- Text entry shield covers `EditBox` and `AbstractTextAreaWidget` widgets, chat/sign/book screens, and focused `RecipeBookComponent` (inventory recipe-book search is nested and not a direct screen child widget).
- `EditBox` borderless text starts at `y` (no 4 px vertical padding); hints render only when unfocused. Control Home draws its own search placeholder whenever the search box is empty and styles it muted when focused.
- Sound APIs (1.21.11): `ResourceManager.getResourceStack(<ns>:sounds.json)` returns `sounds.json` layers lowest-priority first; `SoundManager.getAvailableSounds()` lists loaded sound events; `SoundManager.getSoundEvent(Identifier)` returns a loaded event; `SoundManager.play(SoundInstance)` returns `SoundEngine.PlayResult.STARTED/STARTED_SILENTLY/NOT_STARTED`; `SoundEvent.createVariableRangeEvent(Identifier)` and `SimpleSoundInstance.forUI(SoundEvent, 1.0F, 1.0F)` build a UI-channel preview; `SoundSource` has 11 channels (`MASTER`, `MUSIC`, `RECORDS`, `WEATHER`, `BLOCKS`, `HOSTILE`, `NEUTRAL`, `PLAYERS`, `AMBIENT`, `VOICE`, `UI`); `Options.getSoundSourceOptionInstance(source)` returns `OptionInstance<Double>` whose `.set(value)` refreshes category volume, and `Options.save()` writes `soundCategory_<name>:<value>` to `options.txt`; `SoundManager.refreshCategoryVolume(source)` refreshes playback; `Language.getInstance().getOrDefault("soundCategory.<name>")` gives translated channel labels. `sounds.json` unqualified names parse in the `minecraft` namespace to `<ns>:sounds/<path>.ogg`; playback category is chosen by gameplay code or `/playsound`, not by `sounds.json`.
- `ResourceManager.getResource(Identifier)` returns the winning `Resource`; `getResourceStack(Identifier)` returns all candidates lowest-priority first. `Resource.sourcePackId()` identifies the pack; `PackRepository.getSelectedPacks()` and `Pack.getId()/getTitle()/getDescription()` map pack ids to labels. Folder/zip packs use the directory name as title and `pack.mcmeta` description as description; Control shows the description for `file/` packs. `PackRepository.reload()/addPack()/removePack()` and `Options.updateResourcePacks(PackRepository)` work for isolated custom-pack tests. 1.21.11 `pack.mcmeta` for format 75 needs `min_format` and `max_format` in addition to `pack_format`. `ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(...)` registers the reload listener that clears Pack X-Ray caches/previews.
- `NativeImage.read(InputStream)` decodes PNG/JPEG bytes; `DynamicTexture(Supplier<String>, NativeImage)` uploads in its constructor; `TextureManager.register(Identifier, AbstractTexture)` and `release(Identifier)` manage preview textures. Inspect PNG IHDR dimensions before decode to enforce the 512 px preview cap; close only on failed registration/decode or through cache eviction/release.
- Client commands: `ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> ...)` with `ClientCommandManager.literal`; `ClientCommandSource` can open screens via `Minecraft.getInstance().setScreen(...)`. Local command `/control` is client-side only.
- Fabric Client GameTest: `TestWorldBuilder.create()`, `context.runOnClient(c -> ...)` / `computeOnClient(c -> ...)` lambdas take the `Minecraft` instance; `TestInput.pressKey` goes through `KeyboardHandler.keyPress`; `context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withDestinationDir(dir))`.
- `Minecraft.getOverlay()` is non-null during resource reload/title loading; wait for `c.getOverlay() == null` (and `PackXrayService.cacheGeneration()` advance) before taking clean UI screenshots.
- `BuiltInRegistries.BLOCK.containsKey(Identifier)` checks block registration for Pack X-Ray; `client.hitResult` is a `BlockHitResult` when targeting a block.
- `Mod Menu` 17.0.1: `ModMenuIntegration` reflectively calls `ModMenuApi.createModsScreen(Screen)`, `ModMenu.hasConfigScreen(String)`, `ModMenu.getConfigScreen(String, Screen)`; real `ModsScreen` and Iris `ShaderPackScreen` open/return verified in compat GameTest.

## Repository layout

See `ARCHITECTURE.md`. Public documentation is indexed in `docs/README.md`; the root `README.md` is user-facing. Local-only state (`artifacts/`, `build/`, `run/`, `.agents/memory/`) is ignored.

### Continuous integration

`.github/workflows/build.yml` runs on pull requests and pushes with Java 21 (Temurin) on Ubuntu 24.04:

1. Checks out with `actions/checkout` pinned to a full commit SHA and `persist-credentials: false`, validates the Gradle wrapper with `gradle/actions/wrapper-validation` pinned to a full commit SHA (the distribution SHA-256 is pinned in `gradle/wrapper/gradle-wrapper.properties`), sets up Java 21 with `actions/setup-java` pinned to a full commit SHA, and runs `./gradlew build --console=plain` (compile, 127 unit tests including `ProductionJarPackagingTest`, remapped production JAR).
2. Verifies packaging in `build/libs`: exactly one JAR, not a `-sources.jar` or `-dev.jar`, required entries (`fabric.mod.json`, `control.client.mixins.json`, `LICENSE_control`, `assets/control/icon.png`, `com/gingewe/control/client/ControlClient.class`), no `.java` files, and prints the SHA-256 checksum.
3. Scans tracked files for local user paths and credential patterns (repository hygiene).
4. Uploads the single production JAR as the `control-production-jar` workflow artifact with `actions/upload-artifact` pinned to a full commit SHA, `if-no-files-found: error` and a 14-day retention.

`.github/dependabot.yml` requests weekly updates for GitHub Actions and Gradle. The workflow has read-only `contents` permission and never publishes a release or Modrinth version. Client GameTest suites need a display/GPU and are not run in GitHub Actions; run them locally in isolated instances as described above. Tooling and local capability notes are in `TOOLING.md`; branding assets are in `docs/branding/` (local generator evidence under ignored `artifacts/phase5/branding/`).

Keep pure logic in `src/main/java` (no Minecraft imports) so it stays unit-testable. Client-only code stays in `src/client/java`. Automated in-game checks live in `src/gametest/java` (test mod `control-test`) and must only run against the isolated test world. Mixins stay in `src/client/java/com/gingewe/control/client/mixin` and must be narrow and non-canceling unless explicitly justified.

## Workflow

- Work on branch `dev`. Authorized remote: `https://github.com/gingewe/control.git` (push `dev` only; never publish or merge to `main` without approval, never force-push). Repository-local identity is `gingewe <298371868+gingewe@users.noreply.github.com>`; do not change global Git settings or GitHub privacy settings.
- Keep local agent memory and caches out of Git: `.agents/memory/`, `.serena/`, `.cloud-attachments/`, `.freebuff/` and `run/` are ignored. `artifacts/` holds local review screenshots/logs for the owner on disk only (excluded via `.git/info/exclude`); do not commit local-path logs.
- After meaningful work: run `./gradlew build`, `./gradlew runClientGameTest` (and `-PcontrolCompatMods` when compatibility, config, hotkeys, mixins or UI behavior changed), update `.agents/memory/MEMORY.md` (local), `docs/HANDOFF.md`, and the relevant docs. Never report unperformed checks as passed.
- Do not commit generated JARs; they live in `build/libs/`.

## Milestone log

- 2026-12-18: 0.4.0-alpha repository readiness — concise owner testing checklist for OneClient, Polydium/Vulkan and normal Fabric in `docs/TESTING.md`; Gradle 9.8.2 distribution SHA-256 pinned; stale CI test count, research candidate and local hostname text fixed; 63 relative Markdown links across 30 docs checked; archived JAR hashes rechecked; owner's unstaged `.gitignore` and `tools/` left unchanged. No code or JAR hash change.
- 2026-12-17: 0.3.6-alpha candidate — navigation reorganization: minimal six-entry primary sidebar (Overview, Tools, Diagnostics, Performance Lab, Settings, About); central Tools page with six searchable cards, `All`/`Favorites N` chips, star favorites (max 8) and optional pinned sidebar shortcuts (max 4); Diagnostics groups Change Receipt and Mod Health; all existing pages, deep links, Quick Actions, hotkeys and module settings preserved; config version 3 adds `favoriteTools`/`sidebarShortcuts` with v1/v2 migration; code-drawn `TOOLS`/`DIAGNOSTICS`/`STAR`/`PIN` icons; 122 unit tests, 524 clean / 536 compat checks; `docs/NAVIGATION.md`; candidate SHA-256 `30f1baf6b1a50d14ea7020e89f30d9e3309f4e7cbccab2c01fedaee3a3f716bf`.
- 2026-12-17: 0.3.5-alpha candidate — next-capability research (`docs/research/2026-12-17-next-capabilities.md`); Sound Inspector and vanilla channel mixer (`SoundResolver`/`SoundMixer`, `SoundInspectorService`, 7th module `sound_inspector`, 10th `SOUND` page, config v2 migration, preview via UI + Master, 11-channel 5% mixer saved to `options.txt`, override-pack sound fixture GameTest, resource-reload cache invalidation, SOUND layout captures); 120 unit tests, 479 clean / 491 compat checks; `control-0.3.5-alpha.jar` SHA-256 `47d821498908abdd952d0e6b74ed9c0ab9fa4b756e1941dc46f3836811abbd49`.
- 2026-12-15: Milestone A — Fabric 1.21.11 scaffold, Gradle wrapper 9.8.2, Loom 1.17.21, baseline build passed.
- 2026-12-15: Milestone B — Input Scope prototype implemented from verified 1.21.11 sources with non-canceling mixins, Fabric screen/HUD events, bounded trace logic and unit tests.
- 2026-12-15: Milestone C — Control Home UI, Inspector, Quick Actions, config persistence, hotkey rebinding and unit tests completed.
- 2026-12-15: Milestone D — Production JAR built, dev client reached title screen without mixin errors, compatibility/docs updated.
- 2026-12-15: Phase 2 — Fabric Client GameTest suite added (218 clean, 221 compat), UI fixes from screenshots, Iris hotkey conflict resolved (O→H), context-only keybind exclusions, Input Scope privacy hardening, compatibility run verified, Pack X-Ray prototype + research, Performance Lab design; 30 unit tests pass.
- 2026-12-15: 0.1.1-alpha startup packaging fix — confirmed old `-sources.jar` caused the reported `KeyboardHandlerMixin` `PREPARE` crash; disabled `withSourcesJar()`, added `ProductionJarPackagingTest` (33 unit tests), verified `control-0.1.1-alpha.jar` starts isolated clean and with the full OneClient set.
- 2026-12-15: 0.2.0-alpha — UI redesign, Inspector/keybind improvements, Pack X-Ray, Performance Lab, Change Receipt; 52 unit tests, 285 clean / 288 compat checks; isolated production startup clean/full OneClient passed.
- 2026-12-15: 0.2.1-alpha — audit/correctness/performance/UI fixes; verified custom resource-pack override, complex Pack X-Ray blocks, Mod Menu/Iris real navigation, synthetic Hotwire conflicts, Change Receipt recovery/mod diffs and Input Scope nested-focus clearing; 71 unit tests, 333 clean / 345 compat checks, production startup with `control-0.2.1-alpha.jar`; research docs for competitors, Lens and Swift.
- 2026-12-16: 0.3.0-alpha — owner feedback fixes and graphite redesign: Pack X-Ray `blit` UV fix with rendered four-color pixel check; Performance Lab `GameRendererMixin` frame hook and bounded full-session `SampleAccumulator` with pause/elapsed/frame count UI; search focus/spacing fixes; graphite theme, direct enable controls, removed shortcut strip/sidebar footer/page counters; updated GameTests, packaging check and production JAR.
- 2026-12-17: 0.3.4-alpha candidate and refinements — time-based 10 s / 8192-sample live FPS window (`TimedSampleWindow`) replacing fixed 600-frame ring, five cards with separate `MINECRAFT NOW` (`1 s counter`) / average FPS and honest measurement-window labels from actual `windowSeconds()` (`last X s`/`no samples yet`, `p99`/`p95 in window`), ms graph axis, responsive four-column/stacked comparison and verified scrollbar bounds/clamping, Polydium diagnostics entry (`OptimizationModCatalog`), expandable Mod Health findings with scanner/truncation notes, isolated Polydium `1.4.43` lite Vulkan A/B/A overhead measurements (no measurable overhead beyond noise); module-audit fixes for comparison display rounding, explicit no-baseline Receipt, Input Scope live keybind inside open screens, Mod Health atomic `ReportSnapshot`, `ModelResolver` declaring-namespace relative textures and depth-boundary cycles, `SessionStore` newest-12 load, Overview live refresh and dynamic note/card heights; test follow-ups (Pack X-Ray non-PNG fixture GameTest with rejection/no-error-caching checks; pure-Java `SessionGuard` and `SessionGuardTest` for duplicate benchmark start); owner manual pass on `0.3.3-alpha` (145 JARs / 405 mods / 0 errors / 0 warnings / 3 overlaps); 104 unit tests, 429 clean / 441 compat checks; `0.3.3-alpha` JAR preserved; candidate SHA-256 `0f101f985e41e2bfdadb0255babcf2c2a8b4cddc34d4b794da5cadeb4a7873e9`.
- 2026-12-17: 0.3.3-alpha candidate — Mod Health false-positive fixes (Fabric Loader resolved snapshot, installed vs active counts, breaks ERROR vs conflicts INFO, mutual dedup, resource overlaps INFO, async scan with preserved result); real isolated OneClient health probe 149 JARs / 407 mods / 0 errors / 0 warnings; Performance Lab bounded time-based `FrameHistory` 15 s graph, FPS parity GameTest at 30/260 and isolated Polydium `1.4.43` Vulkan measurements; comparison/health/A-B UI polish; 89 unit tests, 384 clean / 396 compat checks; 0.3.2 JAR preserved.
- 2026-12-16: 0.3.2-alpha candidate — read-only mod folder health card inside Change Receipt (`com.gingewe.control.health`, bounded `ZipFile` metadata scan, sanitized report, synthetic-JAR GameTest and screenshot); final audit fixes (`BaselineStore` 1 MB backup cap, `PackXrayService` 1 MB JSON read cap, gear ring mask, incremental `wrapParagraph`, `ControlPage.fromKey` cleanup, `ControlHomeScreen` cleanup); 83 unit tests, 377 clean / 389 compat checks, production startup verified for clean/VulkanMod/full OneClient; 0.3.1 JAR preserved.
- 2026-12-16: 0.3.1-alpha candidate — original Core Cube branding (three concepts, mod icon, in-game brand mark); focused audit fixes (Pack X-Ray PNG precheck/no error-preview caching, ConfigStore 1 MB backup cap, Performance Lab duplicate start guard, Control Home render allocations, corrected VulkanMod/Polydium notes); SHA-pinned CI actions, Dependabot, hygiene scan, icon packaging check; VulkanMod `0.6.8+1.21.11` isolated startup verified; VulkanMod + Polydium conflict documented; 76 unit tests, 368 clean / 380 compat checks; docs/BRANDING, AUDIT, TOOLING and research follow-up added.
