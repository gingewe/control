# Testing

A successful build is not proof that a feature works in game. Results below separate what actually ran from what is still manual.

## Automated checks (run 2026-12-15)

Commands (Git Bash, Windows 11):

```bash
./gradlew build --console=plain
./gradlew test compileGametestJava --console=plain
./gradlew runClientGameTest --console=plain
./gradlew runClientGameTest --console=plain -PcontrolCompatMods
```

### Unit tests — 52 tests, 0 failures, 0 errors, 0 skipped

Run by `./gradlew test`. Pure Java only; no Minecraft classes are loaded. `test` depends on `remapJar`, and `ProductionJarPackagingTest` inspects the real remapped production JAR.

| Test class | Tests | Coverage |
| --- | --- | --- |
| `ConfigStoreTest` | 9 | defaults on missing file, save/load round trip, atomic temp cleanup, malformed and empty file recovery with `.corrupt` backup, newer config version recovery, invalid hotkey/accent sanitization, missing fields, F10 new default and legacy hotkey preservation, new module defaults |
| `InputScopeServiceTest` | 16 | inactive/disabled behavior, gameplay Space route, gameplay E → inventory route, inventory/screen route difference, 5 s auto-disarm, expiry edge, unsupported keys, F/Q action-only handling, text-entry disarm + trace drop even after armed window, bounded last-test-only events, matching key filter, grace window completion, clear and re-arm |
| `KeybindInspectorTest` | 4 | overlap detection, unbound exclusion, Debug/Spectator context-only exclusion, query filtering |
| `ConflictClassificationTest` | 3 | confirmed vs potential vs context-separated separation, `findOverlaps` confirmed-only contract, free-key suggestions exclude bound keys and never modify bindings, origin searchable |
| `ModelResolverTest` | 4 | blockstate variant/multipart selection, model parent chain and texture variable resolution, missing parent/cycle notes, unsupported/missing model notes |
| `PerformanceStatsTest` | 5 | bounded ring buffer, average FPS, nearest-rank 1%/5% lows (p99/p95), median/spike threshold, benchmark comparison text, session store and sanitized export |
| `ReceiptDiffTest` | 4 | added/removed/updated mod diff, settings diff, no-change baseline, sanitized non-causal report |
| `QuickActionRegistryTest` | 2 | register/filter/run, duplicate id rejection |
| `ModuleRegistryTest` | 2 | toggle callback only on change, duplicate rejection and filtering |
| `ProductionJarPackagingTest` | 3 | remapped JAR has expanded `fabric.mod.json` version and client entrypoint class; every declared mixin class exists (3 mixins); no `.java` entries; `build/libs` has no `-sources.jar` or `-dev.jar` |

### Fabric Client GameTest — clean Fabric 1.21.11 instance

Command: `./gradlew runClientGameTest --console=plain` → exit code 0, **285 checks passed**, **38 screenshots** in local `artifacts/phase4/screenshots/`.

The test runs the real Minecraft client in an isolated flat test world under `build/run/clientGameTest` (EULA accepted for the isolated integrated server, `clearRunDirectory = true`, test username `Player0`, test config deleted before each run). It never touches the normal `run/` client, personal worlds or a OneClient installation. Input is sent only to this isolated in-process test client through Fabric's `TestInput`.

Covered checks (0.2.0-alpha):

- World loads with player and level; Control client initialized; default config: Input Scope disabled, Inspector enabled, Quick Actions enabled, Pack X-Ray enabled, Performance Lab opt-in disabled, Change Receipt enabled, blue accent, reduced motion off; Input Scope inactive.
- Control key mappings: Control Home `F10`, Input Scope arm `I`; old default `H` does not open Control on a fresh config.
- Unchanged vanilla input: W moves the player, Space jumps.
- Optional Mod Menu availability/safe reflection only when present.
- Pack X-Ray backend: stone registered/supported, blockstate/model/texture records, no notes, model candidates with one winner, texture candidates with one winner, unknown/missing blocks return empty reports; notes on unsupported/missing; cache generation.
- Pack X-Ray UI: aiming down targets a visible block (`minecraft:grass_block` in the flat test world), page resolves supported report, selects a default texture tab, loads a texture preview, screenshot `05b-home-pack-xray-target`.
- Control Home opens with `F10` on Overview; search focused; typing global search shows Inspector results; backspace clears; Tab moves focus; Right arrow switches to Modules; module search filters to Inspector; six modules restored; Tab/Up/Down selection; Enter toggles Inspector off/on and persists; Left/Right page switching; Esc closes; `H` does not open on fresh default.
- Inspector: previous screen title/class/source/widgets, keybind count matches all registered mappings, default confirmed overlaps = 0, potential/context-separated groups are reported separately and context-separated groups contain only context-only bindings, origin resolves Control from key metadata, duplicate binding detected and restored, direct rebind of Control binding to `K` updates KeyMapping and saved config, restored to `F10`.
- Quick Actions: default palette, search "video" → Video Settings, Enter opens it, Esc returns to Control Home with query, installed mod metadata search, keybind search → Inspector filtered by Jump, disabling module empties palette and persists, copy version action, all 9 vanilla screen actions open and return.
- Settings and About: hotkey rebind/restore persists; accent violet and reduced motion on persist and restore; About reports Unknown launcher/modpack, component list has no `oneclient` id, renderer info non-null; screenshots.
- Performance Lab: default off; enabling activates opt-in sampling and saves; samples frames and client ticks; manual sessions A/B start/stop and save; local `control-benchmarks.json` exists; page lists 2 sessions and a before/after comparison; diagnostic export action runs, clipboard contains privacy note + session labels and excludes player/server/token fields; disabling stops sampling and saves.
- Change Receipt: no baseline at start; save baseline creates `control-baseline.json`; toggling `bobView` option triggers a supported setting change (`bobView: true -> false`); sanitized non-causal report preview contains `bobView`; copy report action's clipboard contains report; option restored; screenshots.
- Layout captures and visual inspection: 854x480 at GUI scale 1 and 2, 1280x720 at automatic scale (3× → 427x240 logical) and scale 1, 640x360 automatic (1×), 640x360 quick actions, 1280x720 all pages. Screenshots reviewed for scroll indicators, clipping, alignment, search, lists and detail panels; issues found and fixed are listed in `CHANGELOG.md`.
- Input Scope enabled through Control Home keyboard navigation, persisted, active; arm hotkey rebind honored; gameplay Space trace stages `KEYBOARD_HANDLER → GAMEPLAY_KEYMAP → JUMP_INPUT`; gameplay E trace stages `KEYBOARD_HANDLER → GAMEPLAY_KEYMAP → INVENTORY_OPENED`; overlay visible over gameplay and inventory (screenshots 12–14); inventory screen Space/E traces use `KEYBOARD_HANDLER → SCREEN_INPUT` with no gameplay stages and differ from the gameplay route; E closes inventory in vanilla and reopens it.
- Text-entry privacy: focusing inventory recipe book blocks arming and records no trace; clearing focus restores handling; opening chat via real gameplay T disarms, drops pending trace, clears overlay; typing `testtext` goes only to vanilla chat field and nothing is stored; pending trace dropped immediately when chat opens.
- Auto-disarm after 5 seconds of real time; later Space ignored; clear-trace action works; disabling Input Scope clears armed/trace/overlay and ignores hotkey; re-enabling saves and activates.
- Resource reload with Control Home open and in gameplay: reload completes, Control remains loaded, Pack X-Ray cache generation increments, Input Scope stays enabled, Control hotkey still opens Home after reload.
- World disconnect/title screen: returns to TitleScreen, Input Scope state cleared, title cannot arm Input Scope, screenshot; on-disk config verified. Reconnect in a new world: config persistence (Input Scope enabled, hotkeys restored), arm hotkey works, E inventory route still observed, Esc returns to gameplay.

### Fabric Client GameTest — isolated compatibility run

Command: `./gradlew runClientGameTest --console=plain -PcontrolCompatMods` → exit code 0, **288 checks passed**, **38 screenshots** in local `artifacts/phase4/compat-screenshots/`.

Verified mod versions (Modrinth, Minecraft 1.21.11 Fabric):

- Sodium `0.8.15+mc1.21.11`
- Iris `1.10.8+mc1.21.11`
- ImmediatelyFast `1.14.4+1.21.11`
- Mod Menu `17.0.1` with Text Placeholder API `2.8.2+1.21.10`
- Dev-run classpath note: ImmediatelyFast nests `net.lenni0451:Reflect:1.6.2` as a jar-in-jar; the optional Gradle compat configuration adds `runtimeOnly "net.lenni0451:Reflect:1.6.2"` because the nested jar was not on the dev classpath. Control does not bundle or require Reflect.

All clean-run checks pass with these mods. Additional checks: all four mods detected and shown on the About screenshot/optional list; default confirmed keybind overlaps with installed mods = 0; Mod Menu integration available, `ModMenuIntegration.configurableMods()` returns `[iris]`, `createModsScreen(parent)` creates the Mod Menus screen object, unknown mod id rejected, `hasConfigScreenSafe("iris")` true. Overview shows 4 optional components detected in the compatibility run and 0 in clean Fabric.

### Production JAR isolated launch — `control-0.2.0-alpha.jar` (run 2026-12-15)

Method: launched the real remapped JAR with `KnotClient` (Fabric Loader 0.20.1) in isolated run directories under `build/run/productionTest/`, using the official Minecraft 1.21.11 client JAR, intermediary mappings, Fabric API `0.141.7+1.21.11` and downloaded Modrinth production mods. The dev classes/resources were removed from the Loom run classpath. The personal OneClient installation and normal `run/` client were not touched. Local logs (with local Windows paths, not tracked) are in `artifacts/phase4/prod-clean.log` and `artifacts/phase4/prod-oneclient-full.log`.

| Setup | Mods | Result |
| --- | --- | --- |
| `control-0.2.0-alpha.jar` + Fabric API | 49 loaded mods | **STARTUP_OK**: reached `Sound engine started`; no Control mixin errors |
| `control-0.2.0-alpha.jar` + full OneClient `v2.0.682` 1.21.11 mod set (147 Modrinth JARs) | 408 loaded mods (incl. nested Fabric API modules, `control 0.2.0-alpha`, Hotwire `0.9.8.1-beta.2+mc1.21.1-1.21.11`, OneConfig `1.12.0`, Polydium `1.4.43`, AsyncLogger `2.2.3`, Sodium `0.8.15`, Iris `1.10.8`, fabric-language-kotlin `1.14.4`) | **STARTUP_OK**: AsyncLogger configured, reached `Sound engine started`; no `InvalidMixinException`, `Mixin prepare for mod control failed`, `FAILED during PREPARE` or `MixinApplyError` |

`build/libs` contains only `control-0.2.0-alpha.jar` (stale local `control-0.1.1-alpha.jar` was removed). `ProductionJarPackagingTest` passes against the new JAR. This verifies startup only, not interactive gameplay inside OneClient. The earlier 0.1.1-alpha packaging crash investigation and results remain valid; see `COMPATIBILITY.md`.

## Not covered by automated tests (manual follow-up)

These were not performed by a human in a normal client and are not claimed as passed:

| Item | Status |
| --- | --- |
| Human visual review in a normal `runClient` window, interactive mouse resizing/hover, and the owner's external voice overlay overlap | Manual follow-up (layout screenshots reviewed at 640x360, 854x480 and 1280x720 with scales 1/2/auto) |
| Opening Mod Menu's Mods screen and an actual mod config screen (Iris) through Control's Quick Actions, then closing it | Manual follow-up (bridge calls verified in isolation; screen not opened in game test) |
| Real OneClient interactive gameplay, Hotwire keybind interaction in-game, and owner personal installation | Manual follow-up (isolated production startup verified with full mod set including Hotwire/OneConfig; owner's actual instance untouched) |
| Pack X-Ray with a real custom resource-pack override (pack that overrides models/textures) and complex/multipart block visual checks | Manual follow-up (vanilla stone/grass resolved; override candidates logic unit/game tested against vanilla pack stack) |
| Performance Lab real benchmarking in representative gameplay, FPS claims, A/B noise floor | Manual follow-up (functional sampling/sessions/comparison/export tested in isolated world; no performance claim made) |
| Change Receipt with real added/removed/updated mods across a restart | Manual follow-up (setting change verified; mod diff unit-tested; baseline persistence tested) |
| Vulkan environment | Not available; no claim made |
| Malformed config recovery UI message in a live client | Unit-tested; game test covers normal on-disk config and no-notice state |
| Input Scope human manual pass and explicit product decision before changing default enablement | Remaining |

## Input Scope status

Input Scope stays **experimental and disabled by default**. The automated client game tests verify the runtime gate criteria inside the isolated Minecraft client (gameplay Space/E routes, inventory screen route, text-entry privacy, auto-disarm, unchanged input, clean startup log). A human manual pass in a normal instance and an explicit product decision are still recommended before changing the default enablement.
