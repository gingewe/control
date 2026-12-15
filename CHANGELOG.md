# Changelog

## 0.1.1-alpha — Startup packaging fix (2026-12-15)

### Fixed

- Reported startup crash `InvalidMixinException: com.gingewe.control.client.mixin.KeyboardHandlerMixin was not found during PREPARE` when `control-0.1.0-alpha-sources.jar` was installed instead of the production JAR. The sources JAR contained `fabric.mod.json`, `control.client.mixins.json` and `.java` sources, but no compiled `.class` files. Fabric Loader registered it as mod `control` (with literal `${version}`), and Mixin failed during `PREPARE` before Minecraft started. Reproduced exactly in an isolated Fabric Loader 0.20.1 production launch; `control-0.1.0-alpha.jar` started normally in the same environment.
- Removed `java.withSourcesJar()` from `build.gradle` so `build/libs` contains only the installable remapped production JAR (`control-0.1.1-alpha.jar`) and normal builds cannot produce the loadable-looking sources JAR. Added a comment explaining why.

### Added

- `ProductionJarPackagingTest` (3 unit tests, run by `./gradlew test` / `build`) inspecting the real remapped production JAR: expanded `fabric.mod.json` version and client entrypoint class, all declared mixin classes present (`KeyboardHandlerMixin`, `KeyboardInputMixin`, `KeyMappingMixin`), no `.java` entries, and no `-sources.jar` or `-dev.jar` in `build/libs`. The Gradle `test` task depends on `remapJar` so tests always inspect the production artifact.
- Isolated production-launch verification recorded in `TESTING.md` and `COMPATIBILITY.md`: `control-0.1.1-alpha.jar` with Fabric API reached `Sound engine started` (49 mods loaded); the same JAR with the full OneClient `v2.0.682` 1.21.11 mod set reached `Sound engine started` (147 downloaded mods, 408 loaded mods including nested Fabric API modules, Polydium 1.4.43, AsyncLogger 2.2.3, Sodium 0.8.15, Iris 1.10.8, OneConfig 1.12.0, fabric-language-kotlin 1.14.4), with no Control mixin errors. The old `control-0.1.0-alpha-sources.jar` reproduced the exact `KeyboardHandlerMixin` `PREPARE` crash in both clean and full OneClient setups.

### Changed

- Version bumped from `0.1.0-alpha` to `0.1.1-alpha` (`gradle.properties`; `fabric.mod.json` expands to `0.1.1-alpha`).
- No Control gameplay/client code changed; Phase 2 functionality and Input Scope default (disabled) are unchanged.

### Verified

- `./gradlew build --console=plain`: exit 0; unit tests **33 tests, 0 failures, 0 errors, 0 skipped** (`ProductionJarPackagingTest` adds 3).
- `build/libs` contains only `control-0.1.1-alpha.jar`; `jar tf` shows all three mixin classes and `control.client.mixins.json`; manifest has `Fabric-Jar-Type: classes`, `Fabric-Mapping-Namespace: intermediary` and `Fabric-Loader-Version: 0.20.1`.
- Phase 2 Client GameTest results (218 clean / 221 compat checks) were not rerun for 0.1.1-alpha because no client/gameplay code changed.

### Not yet verified

- The user's personal OneClient installation, OneClient launcher/account features, and interactive gameplay in OneClient are not tested. Install `build/libs/control-0.1.1-alpha.jar` and remove any `control-*-sources.jar` from the `mods` folder.
- The reported secondary errors (AsyncLogger, Sodium, LWJGL MemoryStack/WindowsLibrary, Polydium `EarlyVulkanPreLaunch`) did not appear in the isolated production runs; Polydium and AsyncLogger loaded and configured normally there. If those errors persist on the user's machine after replacing the JAR, investigate them separately with that machine's log.

---

## 0.1.0-alpha — Phase 2 (2026-12-15)

### Added

- Fabric Client GameTest suite (`src/gametest`, test mod `control-test`, `./gradlew runClientGameTest`): isolated flat test world, 218 automated client checks in clean Fabric 1.21.11 and 221 checks with optional compatibility mods, 28 screenshots per run saved under the local untracked `artifacts/phase2/` directory.
- Optional compatibility run `./gradlew runClientGameTest -PcontrolCompatMods` using verified Modrinth artifacts (Sodium `0.8.15+mc1.21.11`, Iris `1.10.8+mc1.21.11`, ImmediatelyFast `1.14.4+1.21.11`, Mod Menu `17.0.1`, Text Placeholder API `2.8.2+1.21.10`; Reflect `1.6.2` added to the dev runtime classpath only for ImmediatelyFast's nested jar).
- Experimental Pack X-Ray backend prototype (`PackXrayService`) for simple vanilla blocks using `ResourceManager.getResource/getResourceStack`, `Resource.sourcePackId()` and `PackRepository` pack names; reads direct model textures; validated by game-test checks; no UI yet. Research in `PACK_XRAY.md`.
- Performance Lab design and benchmarking research notes (`PERFORMANCE_LAB.md`); no module implemented yet.
- Local `artifacts/phase2/` evidence folder with screenshots (clean and compatibility), logs and an index README (generated during test runs; not tracked in Git).

### Changed

- Control Home default hotkey changed from `O` to `H` to remove the conflict with Iris's default "Shaderpack Selection Screen" (`O`); Input Scope arm default remains `I`. Existing config files keep their stored hotkey.
- Control Home UI polish from screenshot review: search placeholder hidden while focused and aligned to EditBox text; Modules two-column threshold lowered and list width tuned for 427x240; detail controls laid out bottom-up, badge can move to its own line, list badge hidden on narrow rows; shorter Input Scope description; compact Settings and About layouts that fit default GUI scale; dynamic compact footer hint; shorter sidebar text and page subtitles; conflicts computed from the filtered visible keybind list; ellipsized conflict/detail text.
- Keybind overlap detection now excludes vanilla context-only categories (`minecraft:debug` requiring F3, `minecraft:spectator`) and supports a category id on `KeybindEntry`; unit tests updated/added.
- Input Scope privacy and lifecycle hardening: text-entry screens always disarm and clear the pending trace even after the armed window ends; leaving a world clears armed/trace/overlay state; tracing and overlay are skipped outside a world; recipe-book nested focus counts as text entry; external hotkey sync throttled.
- Optional Mod Menu bridge now guards resolution and caches configurable mods.
- Control Client initial KeyMapping defaults match config defaults; isolated game test deletes stale `config/control.json` before each run via `clearGameTestConfig` Gradle task.
- Build: `build.gradle` adds Fabric Client GameTest configuration and the conditional compat mods block. No new required runtime dependencies.

### Fixed

- Duplicate/overlapping search placeholder text in Control Home.
- Modules detail panel overflow and missing status/button/Rebind controls at 427x240 (default 854x480 at GUI scale 2 and 1280x720 at automatic scale 3).
- Truncated Settings/About content, sidebar labels and footer hint at narrow logical resolutions.
- False-positive keybind overlaps from vanilla debug (F3) and spectator bindings, and stale overlap counts when the Inspector filter is active.
- Default hotkey conflict with Iris `O`.
- `InputScopeService` retaining a trace after the armed window closed if a text-entry screen opened afterwards.

### Verified

- Unit tests: 30 tests, 0 failures, 0 errors, 0 skipped.
- Clean Fabric Client GameTest: exit 0, 218 checks passed (28 screenshots).
- Compatibility Client GameTest (Sodium, Iris, ImmediatelyFast, Mod Menu): exit 0, 221 checks passed (28 screenshots); default keybind overlaps with installed mods = 0; Mod Menu bridge calls verified at runtime.
- `./gradlew build` passes; JAR at `build/libs/control-0.1.0-alpha.jar`.

### Not yet verified (manual follow-up)

- Human visual/interactive pass in a normal client; opening Mod Menu's Mods screen and an actual mod config screen from Quick Actions; OneClient compatibility (not installed; mod id unverified); malformed config recovery UI in a live client; mouse-only Control Home interactions; Pack X-Ray with a real resource-pack override (no UI yet).

---

## 0.1.0-alpha — 2026-12-15

First local alpha checkpoint for Minecraft 1.21.11 (Fabric, Java 21, official Mojang mappings).

### Added

- Fabric project scaffold with Gradle wrapper 9.8.2 and Loom 1.17.21 (`fabric-loom-remap`), Loader 0.20.1, Fabric API 0.141.7+1.21.11.
- Pure-Java module system (`ControlModule`, `ModuleRegistry`) with toggle lifecycle callbacks.
- Local config persistence (`ConfigStore`, `ControlConfig`): versioning, safe defaults, invalid value repair, `.corrupt` backup recovery, atomic save writes.
- Input Scope technical prototype: armed 5-second tracing for Space (jump) and E (inventory), bounded last-test memory, gameplay vs screen route correlation, text-entry disarm, bounded overlay renderer, three non-canceling client mixins plus Fabric screen/HUD events. Disabled by default and marked experimental.
- Control Home native UI: dark gradient layout, sidebar pages (Modules, Inspector, Quick Actions, Settings, About), searchable module list, module details, enable/disable controls, hotkey rebinding, config status.
- Inspector: previous-screen title/class/source/widgets, keybind list with overlap detection and filter, Mod Menu optional integration.
- Quick Actions palette: Control pages, vanilla settings screens, keybind and installed mod metadata search, optional mod config screens, explicit local utility actions (copy version info, clear trace).
- Unit tests for config, Input Scope logic, keybind inspector, action registry and module registry.
- Documentation set (`README.md`, `ROADMAP.md`, `ARCHITECTURE.md`, `DEVELOPMENT.md`, `TESTING.md`, `COMPATIBILITY.md`, `SECURITY.md`, `BACKLOG.md`, `THIRD_PARTY_NOTICES.md`, `HANDOFF.md`), updated `AGENTS.md`, and GitHub Actions build workflow.

### Verified

- `./gradlew build` passes; tests pass.
- Dev client starts to title screen with Control loaded; no mixin or Control errors in `run/logs/latest.log`.
- Built JAR: `build/libs/control-0.1.0-alpha.jar`; mixin annotations verified remapped to intermediary targets.
