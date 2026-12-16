# Testing

A successful build is not proof that a feature works in game. Results below separate what actually ran from what is still manual.

## Repository documentation cleanup (2026-12-16)

No mod code, mixins, resources or game-test assertions changed after these results. The documentation/CI cleanup commit moved development docs under `docs/`, added the README and research overview, and updated `.github/workflows/build.yml`. CI packaging checks were verified locally against the existing `build/libs/control-0.2.1-alpha.jar` (single JAR, required metadata/mixin/license/entrypoint entries, no `.java` entries, SHA-256 printed). GitHub Actions will run the same build and packaging verification on the pushed `dev` commit; successful 0.2.1 unit/game-test runs were not repeated for a documentation-only change.

## Automated checks (run 2026-12-15)

Commands (Git Bash, Windows 11):

```bash
./gradlew build --console=plain
./gradlew test compileGametestJava --console=plain
./gradlew runClientGameTest --console=plain
./gradlew runClientGameTest --console=plain -PcontrolCompatMods
```

### Unit tests — 71 tests, 0 failures, 0 errors, 0 skipped

Run by `./gradlew test`. Pure Java only; no Minecraft classes are loaded. `test` depends on `remapJar`, and `ProductionJarPackagingTest` inspects the real remapped production JAR.

| Test class | Coverage |
| --- | --- |
| `ConfigStoreTest` | defaults on missing file, save/load round trip, atomic temp cleanup, malformed/empty/oversized recovery with `.corrupt` backup, newer config version recovery, invalid hotkey/accent sanitization, missing fields, F10 new default and legacy hotkey preservation, new module defaults |
| `InputScopeServiceTest` | inactive/disabled behavior, gameplay Space/E routes, inventory/screen route difference, 5 s auto-disarm, expiry edge, unsupported keys, F/Q action-only handling, text-entry disarm + trace drop, bounded last-test-only events, grace window, clear/re-arm |
| `HotkeyPreferenceTest` | custom `options.txt` bindings win over stale config, legacy defaults upgrade, saved non-default bindings preserved |
| `KeybindOriginRulesTest` | reliable mod prefix/category namespace resolution, unknown `key.<modid>.*` not mislabeled, vanilla categories, sorted longest-prefix safety |
| `KeybindInspectorTest` | overlap detection, unbound exclusion, Debug/Spectator context-only exclusion, query filtering |
| `ConflictClassificationTest` | confirmed vs potential vs context-separated separation, `findOverlaps` confirmed-only contract, free-key suggestions never modify bindings, origin searchable |
| `EnvironmentCompatibilityTest` | Sodium+Iris/VulkanMod/Old ImmediatelyFast warnings and clean stacks produce no false notes |
| `ModelResolverTest` | blockstate variant/multipart selection, multipart apply arrays/weights, child texture override, model parent chain and texture variable resolution, missing parent/cycle/depth-limit notes, unsupported/missing model notes |
| `PerformanceStatsTest` | bounded ring buffer, average FPS, nearest-rank 1%/5% lows (p99/p95), median/spike threshold, duration-normalized spike rate comparison, session store and sanitized export |
| `ReceiptDiffTest` | added/removed/updated mod diff, exact setting transition, sanitized non-causal report, newline/privacy, malformed baseline backup, future schema rejection without rewrite, cap no-op flags |
| `QuickActionRegistryTest` | register/filter/run, duplicate id rejection |
| `ModuleRegistryTest` | toggle callback only on change, duplicate rejection and filtering |
| `ProductionJarPackagingTest` | remapped JAR has expanded `fabric.mod.json` version and client entrypoint; every declared mixin class exists; no `.java` entries; `build/libs` has no `-sources.jar` or `-dev.jar` |

### Fabric Client GameTest — clean Fabric 1.21.11 instance

Command: `./gradlew runClientGameTest --console=plain` → exit code 0, **333 checks passed**, **46 screenshots** in local `artifacts/phase4/screenshots/`.

The test runs the real Minecraft client in an isolated flat test world under `build/run/clientGameTest` (EULA accepted for the isolated integrated server, `clearRunDirectory = true`, test username `Player0`, test config deleted before each run). It never touches the normal `run/` client, personal worlds or a OneClient installation. Input is sent only to this isolated in-process test client through Fabric's `TestInput`.

Covered checks (0.2.1-alpha additions in bold):

- World/defaults: Input Scope disabled, Inspector/Quick Actions/Pack X-Ray/Change Receipt enabled, Performance Lab opt-in disabled; Control Home `F10`, Input Scope `I`; old default `H` does not open Control (and any Hotwire-style external screen opened by H is closed).
- Optional Mod Menu availability/safe reflection only when present; without Mod Menu `openModConfig` reports feedback and returns false.
- **Hotwire conflict logic** (synthetic): `key.hotwire.open` origin resolves to Hotwire; Control `H` + Hotwire `H` is confirmed; Control `F10` + Hotwire `H` has no confirmed overlap.
- Pack X-Ray backend: vanilla stone/grass, multipart `oak_fence` and multi-variant `oak_log` notes, texture role bound ≤4, unknown/missing empty reports.
- **Custom resource pack override**: isolated `control-test-override` pack (`pack_format`/`min_format`/`max_format` 75) with stone/grass blockstates, models and texture; reload; override wins blockstate/model/texture candidates with readable description label and targeted UI; removing pack and reloading restores vanilla winners and removes preview override.
- Pack X-Ray UI: aim down targets a visible block, supported report, default texture tab, preview loaded, override winning, screenshots `05b`, `05c`.
- Control Home navigation/search/Modules/Inspector/Quick Actions: unchanged from 0.2.0 plus scrolled screenshots and dynamic-height checks.
- Inspector: default confirmed overlaps 0, duplicate detection/restore, direct rebind to K and back to F10; Hotwire synthetic checks.
- **Mod Menu/Iris navigation (compat run)**: real `ModsScreen` opens from Quick Actions, Esc returns to Control Home with query; search `iris` finds `Open config: Iris`, Enter opens real Iris `ShaderPackScreen`, Esc returns to Control Home; unknown mod id and missing Mod Menu/config paths fail cleanly with feedback. Screenshots `06b`, `06c`.
- Settings/About: hotkey rebind/restore, accent/reduced motion, optional component list (8 entries), compatibility notes match installed Sodium+Iris, renderer cached summary, scrolled screenshots.
- Performance Lab: enable samples frames/ticks; **1200 ms screen-open pause adds no ignored gap and no multi-second frame**; sessions A/B save with duration fields; comparison and saved sessions screenshots; diagnostics privacy and compatibility notes; disable stops sampling and saves.
- Change Receipt: baseline stored locally with loaded mod IDs and without `minecraft`/`java`/`fabricloader`; file contains no player/server/token/path fields; `bobView` exact transition in report; report sanitized; reload persistence; **synthetic added/removed/updated mod diff**; **malformed baseline rejected, `.corrupt` backup created, recovery notice shown in receipt page (`12c`)**; baseline resaves cleanly after recovery.
- Layout captures: 854x480 at GUI scale 1/2, 1280x720 auto/scale 1, 640x360 auto, all pages; screenshots reviewed and clipping/spacing fixes applied.
- Input Scope: enabled through UI, rebound hotkey, gameplay Space/E routes, inventory screen routes, text-entry privacy incl. **focus change to recipe book disarms and clears trace without another key event**, auto-disarm, clear action, disable/re-enable, resource reload, disconnect/reconnect.
- Resource reload invalidates Pack X-Ray cache, keeps Control loaded, hotkey works; on-disk config verified.

### Fabric Client GameTest — isolated compatibility run

Command: `./gradlew runClientGameTest --console=plain -PcontrolCompatMods` → exit code 0, **345 checks passed**, **48 screenshots** in local `artifacts/phase4/compat-screenshots/`.

Verified mod versions (Modrinth, Minecraft 1.21.11 Fabric):

- Sodium `0.8.15+mc1.21.11`
- Iris `1.10.8+mc1.21.11`
- ImmediatelyFast `1.14.4+1.21.11`
- Mod Menu `17.0.1` with Text Placeholder API `2.8.2+1.21.10`
- Dev-run classpath note: ImmediatelyFast nests `net.lenni0451:Reflect:1.6.2` as a jar-in-jar; the optional Gradle compat configuration adds `runtimeOnly "net.lenni0451:Reflect:1.6.2"`. Control does not bundle or require Reflect.
- Hotwire is not added to the dev compat classpath: its nested `hotwire-core.jar` language adapter `hotwire_part` (`dev.moon.hotwire.fabric.EarlyPart`) is not exposed on the Loom dev classpath and the nested jar is intermediary-mapped. It is verified in the isolated production OneClient startup instead; conflict logic is covered by synthetic GameTest entries and unit tests.

Additional compat checks beyond clean: all four optional mods detected; default confirmed overlaps with installed mods = 0; Mod Menu configurable list includes `iris`; real `ModsScreen` and Iris `ShaderPackScreen` open/return checks; About/Performance/diagnostics compatibility notes for Sodium+Iris.

### Production JAR isolated launch — `control-0.2.1-alpha.jar` (run 2026-12-15)

Method: launched the real remapped JAR with `KnotClient` (Fabric Loader 0.20.1) in isolated run directories under `build/run/productionTest/`, using the official Minecraft 1.21.11 client JAR, intermediary mappings, Fabric API `0.141.7+1.21.11` and downloaded Modrinth production mods. The dev classes/resources were removed from the Loom run classpath. The personal OneClient installation and normal `run/` client were not touched. Local logs (with local Windows paths, not tracked) are in `artifacts/phase4/prod-clean.log` and `artifacts/phase4/prod-oneclient-full.log`.

| Setup | Mods | Result |
| --- | --- | --- |
| `control-0.2.1-alpha.jar` + Fabric API | 49 loaded mods | **STARTUP_OK**: reached `Sound engine started`; no Control mixin errors |
| `control-0.2.1-alpha.jar` + full OneClient `v2.0.682` 1.21.11 mod set (147 Modrinth JARs) | 408 loaded mods (incl. nested Fabric API modules, `control 0.2.1-alpha`, Hotwire `0.9.8.1-beta.2+mc1.21.1-1.21.11`, OneConfig `1.12.0`, Polydium `1.4.43`, AsyncLogger `2.2.3`, Sodium `0.8.15`, Iris `1.10.8`, fabric-language-kotlin `1.14.4`) | **STARTUP_OK**: AsyncLogger configured, Hotwire logged `H or /hotwire opens it`, reached `Sound engine started`; no `InvalidMixinException`, `Mixin prepare for mod control failed`, `FAILED during PREPARE` or `MixinApplyError` |

`build/libs` contains only `control-0.2.1-alpha.jar` (old `control-0.2.0-alpha.jar` removed from `build/libs` and preserved locally in ignored `artifacts/phase4-0.2.0/`). `ProductionJarPackagingTest` passes against the new JAR. This verifies startup only, not interactive gameplay inside OneClient.

## Not covered by automated tests (manual follow-up)

These were not performed by a human in a normal client and are not claimed as passed:

| Item | Status |
| --- | --- |
| Human visual/interactive pass in a normal client (mouse resizing/hover/click, external voice overlay overlap, real fullscreen) | Manual follow-up (layout screenshots reviewed at 640x360, 854x480 and 1280x720 with scales 1/2/auto) |
| Real OneClient interactive gameplay, Hotwire keybind rebind interaction in-game, owner's personal installation | Manual follow-up (isolated production startup verified with full mod set including Hotwire; H default confirmed in log; owner's actual instance untouched) |
| Performance Lab real benchmarking in representative gameplay, FPS claims, A/B noise floor | Manual follow-up (functional sampling/sessions/comparison/export/pause checks tested in isolated world; no performance claim made) |
| Change Receipt with real added/removed/updated mods across a real restart | Manual follow-up (setting change, synthetic mod diff, malformed recovery and reload persistence tested) |
| VulkanMod / Polydium runtime environment | Not available; research notes and caution text only, no runtime claim |
| Human Input Scope manual pass and explicit product decision before changing default enablement | Remaining; Input Scope stays experimental and disabled by default |

## Input Scope status

Input Scope stays **experimental and disabled by default**. The automated client game tests verify the runtime gate criteria inside the isolated Minecraft client (gameplay Space/E routes, inventory screen route, text-entry privacy incl. nested focus change, auto-disarm, unchanged input, clean startup log). A human manual pass in a normal instance and an explicit product decision are still recommended before changing the default enablement.
