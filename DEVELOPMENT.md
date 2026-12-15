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

- `build` compiles main + client source sets, runs unit tests and remaps the production JAR to `build/libs/control-0.2.0-alpha.jar`. The build intentionally does not produce a sources JAR: a sources JAR containing `fabric.mod.json` and mixin configs without classes is loaded as a broken mod and crashes during Mixin `PREPARE`. `ProductionJarPackagingTest` (3 unit tests, with `test` depending on `remapJar`) checks the remapped JAR contains all declared mixin classes, has an expanded version and no `.java` entries, and that `build/libs` has no `-sources.jar` or `-dev.jar`. Only `build/libs/control-<version>.jar` is installable. Remove old local alpha JARs from `build/libs` so only the current JAR remains.
- `runClient` starts a disposable development client in `run/` (ignored by Git). Logs are written to `run/logs/latest.log`. Never automate inputs or touch the owner's personal Minecraft/OneClient instance.
- `runClientGameTest` runs the Fabric Client GameTest suite in an isolated flat test world under `build/run/clientGameTest` (EULA accepted for the isolated server, `clearRunDirectory = true`, test username `Player0`, stale test `config/control.json` deleted first by the `clearGameTestConfig` task). It writes 38 screenshots to `artifacts/phase4/screenshots/` and does not touch the normal `run/` client or personal worlds. Generated evidence under `artifacts/` is local and excluded via `.git/info/exclude`; do not commit screenshots or logs with local paths.
- `runClientGameTest -PcontrolCompatMods` enables the conditional compatibility dependency block in `build.gradle` (Sodium, Iris, ImmediatelyFast, Mod Menu, Text Placeholder API from Modrinth Maven; `net.lenni0451:Reflect:1.6.2` as a dev runtime library for ImmediatelyFast's nested jar) and writes 38 screenshots to `artifacts/phase4/compat-screenshots/`. Normal builds never download these mods.
- `genSources` decompiles the mapped 1.21.11 sources into Loom cache source JARs. Use them to verify signatures before editing mixins.

## Version-specific API notes (1.21.11, verified from generated sources)

- Input events are records: `KeyEvent(key, scancode, modifiers)` and `MouseButtonEvent(x, y, buttonInfo)`.
- `Screen.keyPressed(KeyEvent)`, `GuiEventListener.mouseClicked(MouseButtonEvent, boolean)`, `mouseScrolled(double, double, double, double)`.
- `KeyboardHandler.keyPress(long, int action, KeyEvent)` is private; the mixin targets `keyPress(JILnet/minecraft/client/input/KeyEvent;)V`.
- `KeyMapping.Category` is a registered record category with `id()` and `label()`; categories include `MISC`, `GAMEPLAY`, `DEBUG` (`minecraft:debug`) and `SPECTATOR` (`minecraft:spectator`). Debug keybinds require the F3 modifier; spectator bindings apply only in spectator mode. Both are context-only for Control's overlap classification; a context-only key sharing a normal key is reported as potential, not confirmed.
- `KeyMapping.setKey` updates only the instance key; call `KeyMapping.resetMapping()` after changing keys so `KeyMapping.set/click` dispatch uses the new key. `Options.save()` persists key mappings and options to `options.txt`.
- HUD rendering uses Fabric `HudElementRegistry.addLast(Identifier, HudElement)`; `Identifier` is `net.minecraft.resources.Identifier`. `GuiGraphics.blit(Identifier, x1, y1, x2, y2, u0, v0, u1, v1)` draws preview textures; scissor is `enableScissor/disableScissor`.
- `Util` is `net.minecraft.util.Util`; `RenderSystem.tryGetDevice()` returns a `GpuDevice` with backend/renderer/vendor/version/implementation info when available (wrap in try/catch and fall back to Unknown).
- `InputConstants.getKey(String)` parses key names such as `key.keyboard.f10`; `KeyEvent.hasControlDown()` exists.
- Button labels and widget messages are `Component`.
- Text entry shield covers `EditBox` and `AbstractTextAreaWidget` widgets, chat/sign/book screens, and focused `RecipeBookComponent` (inventory recipe-book search is nested and not a direct screen child widget).
- `EditBox` borderless text starts at `y` (no 4 px vertical padding); hints render only when unfocused. Control Home draws its own search placeholder only when the search box is empty and unfocused to avoid overlap with the vanilla caret.
- `ResourceManager.getResource(Identifier)` returns the winning `Resource`; `getResourceStack(Identifier)` returns all candidates; `Resource.sourcePackId()` identifies the pack; `PackRepository.getSelectedPacks()` and `Pack.getId()/getTitle()` map pack ids to names. `ResourceManager.listResourceStacks`/`FallbackResourceManager` apply pack filtering; `ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(...)` registers the reload listener that clears Pack X-Ray caches/previews.
- `NativeImage.read(InputStream)` decodes PNG/JPEG bytes; `DynamicTexture(Supplier<String>, NativeImage)` uploads in its constructor; `TextureManager.register(Identifier, AbstractTexture)` and `release(Identifier)` manage preview textures.
- Client commands: `ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> ...)` with `ClientCommandManager.literal`; `ClientCommandSource` can open screens via `Minecraft.getInstance().setScreen(...)`. Local command `/control` is client-side only.
- Fabric Client GameTest: `TestWorldBuilder.create()`, `context.runOnClient(c -> ...)` / `computeOnClient(c -> ...)` lambdas take the `Minecraft` instance; `TestInput.pressKey` goes through `KeyboardHandler.keyPress`; `context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withDestinationDir(dir))`.
- `Minecraft.getOverlay()` is non-null during resource reload/title loading; wait for `c.getOverlay() == null` before taking clean UI screenshots.
- `BuiltInRegistries.BLOCK.containsKey(Identifier)` checks block registration for Pack X-Ray; `client.hitResult` is a `BlockHitResult` when targeting a block.

## Repository layout

See `ARCHITECTURE.md`. Keep pure logic in `src/main/java` (no Minecraft imports) so it stays unit-testable. Client-only code stays in `src/client/java`. Automated in-game checks live in `src/gametest/java` (test mod `control-test`) and must only run against the isolated test world. Mixins stay in `src/client/java/com/gingewe/control/client/mixin` and must be narrow and non-canceling unless explicitly justified.

## Workflow

- Work on branch `dev`. Authorized remote: `https://github.com/gingewe/control.git` (push `dev` only; never publish or merge to `main` without approval, never force-push). Repository-local identity is `gingewe <298371868+gingewe@users.noreply.github.com>`; do not change global Git settings or GitHub privacy settings.
- Keep local agent memory and caches out of Git: `.agents/memory/`, `.serena/`, `.cloud-attachments/`, `.freebuff/` and `run/` are ignored. `artifacts/` holds local review screenshots/logs for the owner on disk only (excluded via `.git/info/exclude`); do not commit local-path logs.
- After meaningful work: run `./gradlew build`, `./gradlew runClientGameTest` (and `-PcontrolCompatMods` when compatibility, config, hotkeys, mixins or UI behavior changed), update `.agents/memory/MEMORY.md` (local), `HANDOFF.md`, and the relevant docs. Never report unperformed checks as passed.
- Do not commit generated JARs; they live in `build/libs/`.

## Milestone log

- 2026-12-15: Milestone A — Fabric 1.21.11 scaffold, Gradle wrapper 9.8.2, Loom 1.17.21, baseline build passed.
- 2026-12-15: Milestone B — Input Scope prototype implemented from verified 1.21.11 sources with non-canceling mixins, Fabric screen/HUD events, bounded trace logic and 14 unit tests.
- 2026-12-15: Milestone C — Control Home UI, Inspector, Quick Actions, config persistence, hotkey rebinding and unit tests completed.
- 2026-12-15: Milestone D — Production JAR built, dev client reached title screen without mixin errors, compatibility/docs updated.
- 2026-12-15: Phase 2 — Fabric Client GameTest suite added (218 clean checks, 221 compat checks), UI fixes from screenshots, Iris hotkey conflict resolved (O→H), context-only keybind exclusions, Input Scope privacy hardening, compatibility run with Sodium/Iris/ImmediatelyFast/ModMenu verified, Pack X-Ray prototype + research, Performance Lab design; 30 unit tests pass.
- 2026-12-15: 0.1.1-alpha startup packaging fix — confirmed old `-sources.jar` caused the reported `KeyboardHandlerMixin` `PREPARE` crash; disabled `withSourcesJar()`, added `ProductionJarPackagingTest` (33 unit tests total), verified `control-0.1.1-alpha.jar` starts in isolated production launches clean and with the full OneClient 1.21.11 mod set.
- 2026-12-15: 0.2.0-alpha — five milestones delivered: UI redesign/compatibility (9 pages, accent/reduced motion, F10 default + `/control`, About Unknown env), Inspector/keybind improvements (confirmed/potential/context, origin, rebind, free keys, routes), Pack X-Ray (ModelResolver, cache, preview cache + UI), Performance Lab (opt-in bounded sampler, sessions, comparison, diagnostics), Change Receipt (baseline, diff, sanitized report). 52 unit tests, 285 clean / 288 compat GameTest checks, isolated production startup clean (49 mods) and full OneClient set (408 mods, incl. Hotwire/OneConfig) passed; screenshots in local `artifacts/phase4/`.
