# Testing

A successful build is not proof that a feature works in game. Results below separate what actually ran from what is still manual.

## 0.3.3-alpha automated checks (run 2026-12-17)

Source, tests, docs and version changed for Mod Health false-positive fixes, the high-FPS Performance Lab graph, FPS parity checks and UI polish. Commands (Git Bash, Windows 11):

```bash
./gradlew build --console=plain
./gradlew runClientGameTest --console=plain
./gradlew runClientGameTest --console=plain -PcontrolCompatMods
```

- `./gradlew build --console=plain` succeeded; **89 unit tests, 0 failures, 0 errors, 0 skipped** (`build/test-results/test/TEST-*.xml`). Production JAR: `build/libs/control-0.3.3-alpha.jar` only (SHA-256 `9bd546d6fe1bc880d0d4328d2c6e2edf0fc3f45d5d3754c34abcb568dd27db40`). Preserved 0.3.2 JAR: `artifacts/phase5-0.3.2/control-0.3.2-alpha.jar` (SHA-256 `b913bb1ceb65e120c501ed137089a79271b1b7af14214c20c405fb0263cc8a7f`); preserved 0.3.1 JAR: `artifacts/phase5-0.3.1/control-0.3.1-alpha.jar` (SHA-256 `0f217b6f017427c5f2115f9b217d62b8e32d8fc6d408dd475ad884dd02e417b2`); preserved 0.3.0 JAR: `artifacts/phase4-0.3.0/control-0.3.0-alpha.jar` (SHA-256 `575391b10bd22e50d0d41f3e78b0c5b5b2f2513fc2689a9bf7f47d3cd2c0d476`).
- Clean Fabric Client GameTest: **384 checks passed**, exit 0, **50 screenshots** in local `artifacts/phase4/screenshots/`.
- Compatibility Client GameTest (Sodium 0.8.15, Iris 1.10.8, ImmediatelyFast 1.14.4, Mod Menu 17.0.1): **396 checks passed**, exit 0, **52 screenshots** in local `artifacts/phase4/compat-screenshots/`.
- Screenshot review (0.3.3): reviewed `11a-home-performance-comparison.png` (A/B labels, `Metric`/`A`/`B`/`Delta` headers, compact metric names, aligned columns, shorter footnote), `12d-home-receipt-health.png` (summary wraps to two lines, issue lines visible), `11-home-performance.png` (`Last 15 s` graph, live cards) and `11b-home-performance-sessions.png` (18×16 A/B buttons with 6 px gap). Core Cube mark and ring gear icon remain legible.
- Isolated production startup with `control-0.3.3-alpha.jar` (local runners under `build/tmp/prodtest/`, isolated run directories under `build/run/productionTest/`, never the personal client): full OneClient set with Control `0.3.3-alpha` + temporary probe `STARTUP_OK`; Vulkan confirmed on NVIDIA GTX 1660 SUPER. Earlier 0.3.2 startup table (clean 49 mods, VulkanMod 63 mods, full OneClient 408 mods `STARTUP_OK`; VulkanMod + Polydium failed) remains representative for the unchanged startup path.

### 0.3.3 regressions and checks

- **Mod Health false positives**: `ModHealthScannerTest` (9 tests) covers Loader-resolved snapshot handling (nested mods, `provides` aliases, built-ins, version predicates), installed-not-loaded INFO without dependency failures, `BREAKS` ERROR vs `CONFLICTS` INFO, reciprocal dedup (`Mutual declared break`/`Mutual declared conflict`), non-matching ranges producing no issue, resource overlaps as INFO, malformed archives including `ZipError`, and sanitized reports. GameTest checks async scan completion, separate installed/loaded counts, result preservation across page switches, synthetic findings and clipboard copy.
- **Real isolated OneClient health verification**: temporary probe mod in a local isolated copy of the full OneClient set (personal install untouched) reported **149 JARs installed, 407 mods loaded, 0 errors, 0 warnings**, 2 INFO resource overlaps (`respackopts`/`modmenu`, `shieldstatus`/`shieldfixes`), `truncated=false`; full OneClient startup `STARTUP_OK`.
- **Performance Lab graph**: `FrameHistoryTest` (3 tests) covers 15 s bucket retention, worst-frame-per-bucket aggregation at very high FPS, expiry/empty buckets and clear; GameTest checks graph buckets and `Last 15 s` label.
- **FPS parity**: GameTest compares `PerformanceLabService.frameStats().avgFps()` with `Minecraft.getFps()` after `resetWindow()` at FPS limit 30 and 260; clean run 30 vs 29.97 and uncapped 75 vs 76.07; compat run 30 vs 29.99 and uncapped 75 vs 75.64. Isolated Polydium `1.4.43` Vulkan lite run: capped 30 → Minecraft 30, Control 30.07; uncapped 260 → Minecraft 260, Control 260.0004; uncapped 1500 → Minecraft 5346, Control 5058.57 after settling (mid-run 4047 vs 4785). Full OneClient set run2: capped 30 → 30 vs 30.31; uncapped 260 → 260 vs 258.07; uncapped 1500 → 1941 vs 2804.95 (not settled). At 1500 unlimited both report thousands of FPS; the remaining difference is the 600-frame live window versus Minecraft's 1-second counter. Owner OneClient `1.4.45` was not touched.
- **Comparison/UI**: `PerformanceStatsTest` updated for compact metric labels; screenshots reviewed above.
- **Hygiene**: scan of intended changed/new files found no local absolute paths or credential patterns; `git diff --check` clean except the pre-existing `.gitignore` blank-line warning.

## 0.3.1-alpha automated checks (run 2026-12-16)

Source, resources, tests, docs, CI and version changed for branding, focused audit fixes and compatibility notes. Commands (Git Bash, Windows 11):

```bash
./gradlew build --console=plain
./gradlew runClientGameTest --console=plain
./gradlew runClientGameTest --console=plain -PcontrolCompatMods
```

- `./gradlew build --console=plain` succeeded; **76 unit tests, 0 failures, 0 errors, 0 skipped** (`build/test-results/test/TEST-*.xml`). Production JAR: `build/libs/control-0.3.1-alpha.jar` only (SHA-256 `0f217b6f017427c5f2115f9b217d62b8e32d8fc6d408dd475ad884dd02e417b2`). Preserved 0.3.0 JAR: `artifacts/phase4-0.3.0/control-0.3.0-alpha.jar` (SHA-256 `575391b10bd22e50d0d41f3e78b0c5b5b2f2513fc2689a9bf7f47d3cd2c0d476`).
- Clean Fabric Client GameTest: **368 checks passed**, exit 0, **49 screenshots** in local `artifacts/phase4/screenshots/`.
- Compatibility Client GameTest (Sodium 0.8.15, Iris 1.10.8, ImmediatelyFast 1.14.4, Mod Menu 17.0.1): **380 checks passed**, exit 0, **51 screenshots** in local `artifacts/phase4/compat-screenshots/`.
- Screenshot review (0.3.1): reviewed clean Overview and About screenshots; the new Core Cube brand mark is visible and legible in the sidebar 22 px box and About hero. Other 0.3.0 layout screenshots remain representative (branding is additive; no layout rewrite).
- Isolated production startup with `control-0.3.1-alpha.jar` (local runner `build/tmp/prodtest/run-client.mjs`, isolated run directories under `build/run/productionTest/`, never the personal client):

| Setup | Loaded mods | Result |
| --- | --- | --- |
| Clean Fabric API | 49 | **STARTUP_OK** at `Sound engine started`; no Control mixin errors |
| VulkanMod `0.6.8+1.21.11` + Fabric API | 63 (incl. `control 0.3.1-alpha`, `vulkanmod 0.6.8+1.21.11`) | **STARTUP_OK** at `Sound engine started`; no Control mixin errors. Startup/mixin application only; interactive VulkanMod UI rendering is unverified |
| Full OneClient `v2.0.682` 1.21.11 mod set | 408 (incl. `control 0.3.1-alpha`, Hotwire `0.9.8.1-beta.2`, OneConfig `1.12.0`, Polydium `1.4.43`, AsyncLogger `2.2.3`, Sodium `0.8.15`, Iris `1.10.8`) | **STARTUP_OK** at `Sound engine started`; no Control mixin errors |
| VulkanMod `0.6.8+1.21.11` + Polydium `1.4.43` (+ OneConfig `1.12.0`, fabric-language-kotlin `1.14.4`, Polycompose `3.2.1`, AsyncLogger `2.2.3`) | 173 | **FAILED**: Fabric Loader warned that Polydium conflicts with any version of VulkanMod; startup crashed in VulkanMod `Device.getUnsupportedExtensions` with `OutOfMemoryError: Out of stack space`. Not a Control mixin failure |

- Third-party network activity observed in isolated runs: OneConfig `1.12.0` downloaded sound assets from GitHub during the VulkanMod + Polydium run; StackDeobfuscator fetched yarn mappings in the full OneClient run. Control itself adds no networking.
- Logs are local under `artifacts/phase5/` (`prod-031-*.out`, `gametest-*-final.out`, `vulkan-030.out`).

### 0.3.1 confirmed-bug regressions and audit checks

- **Config backup cap**: `ConfigStoreTest.veryLargeConfigSkipsUnboundedBackupCopy` verifies a >1 MB config is not copied to `.corrupt` and reports the skip message.
- **VulkanMod/Polydium notes**: `EnvironmentCompatibilityTest.vulkanCombinationsReportVerifiedStartupAndKnownConflicts` verifies the Polydium conflict/failure note, ImmediatelyFast version note, verified VulkanMod startup note and unverified interactive UI note.
- **Packaging**: `ProductionJarPackagingTest` verifies the icon entry (`assets/control/icon.png`), expanded version/client entrypoint, all four mixin classes, no `.java` entries and exactly one JAR in `build/libs`.
- **Pack X-Ray PNG precheck**: covered indirectly by the existing four-color PNG override GameTest (preview still renders); a dedicated non-PNG fixture GameTest was not added.
- **Performance Lab duplicate start guard**: code-reviewed; the UI hides Start while recording, and no dedicated unit test was added (audit follow-up).
- **Control Home render allocations**: code-reviewed only; no benchmark was run for the open-screen allocation changes.
- **Branding**: mod icon entry checked by unit test and CI; in-game brand mark reviewed in clean screenshots. A Freebuff design board with the three concepts and selected usage was created and checked via artifact read; live render was unavailable because no Freebuff tab answered. Figma was not connected.

### 0.3.0-alpha automated checks (earlier run 2026-12-16)

- `./gradlew build --console=plain`: 75 unit tests, 0 failures/errors/skipped; `control-0.3.0-alpha.jar` only.
- Clean GameTest: 368 checks, 49 screenshots; compat GameTest: 380 checks, 51 screenshots.
- Isolated production startup with `control-0.3.0-alpha.jar`: clean 49 mods and full OneClient 408 mods `STARTUP_OK`; no VulkanMod jar in that set.
- 0.3.0 fixes retained in 0.3.1: Pack X-Ray `blit` UV order with rendered four-color pixel regression; `GameRendererMixin` frame hook; bounded `SampleAccumulator` full-session stats; search focus/spacing; graphite redesign; direct enable controls; paused recording checks; >600-frame session checks.

## Unit tests — 89 tests, 0 failures, 0 errors, 0 skipped

Run by `./gradlew test`. Pure Java only; no Minecraft classes are loaded. `test` depends on `remapJar`, and `ProductionJarPackagingTest` inspects the real remapped production JAR.

| Test class | Coverage |
| --- | --- |
| `ConfigStoreTest` | defaults on missing file, save/load round trip, atomic temp cleanup, malformed/empty/oversized recovery with `.corrupt` backup, newer config version recovery, invalid hotkey/accent sanitization, missing fields, F10 new default and legacy hotkey preservation, new module defaults, **>1 MB backup skip** |
| `InputScopeServiceTest` | inactive/disabled behavior, gameplay Space/E routes, inventory/screen route difference, 5 s auto-disarm, expiry edge, unsupported keys, F/Q action-only handling, text-entry disarm + trace drop, bounded last-test-only events, grace window, clear/re-arm |
| `HotkeyPreferenceTest` | custom `options.txt` bindings win over stale config, legacy defaults upgrade, saved non-default bindings preserved |
| `KeybindOriginRulesTest` | reliable mod prefix/category namespace resolution, unknown `key.<modid>.*` not mislabeled, vanilla categories, sorted longest-prefix safety |
| `KeybindInspectorTest` | overlap detection, unbound exclusion, Debug/Spectator context-only exclusion, query filtering |
| `ConflictClassificationTest` | confirmed vs potential vs context-separated separation, `findOverlaps` confirmed-only contract, free-key suggestions never modify bindings, origin searchable |
| `EnvironmentCompatibilityTest` | Sodium+Iris/VulkanMod/ImmediatelyFast warnings, verified VulkanMod startup note, Polydium conflict/failure note, clean stacks produce no false notes |
| `ModelResolverTest` | blockstate variant/multipart selection, multipart apply arrays/weights, child texture override, model parent chain and texture variable resolution, missing parent/cycle/depth-limit notes, unsupported/missing model notes |
| `PerformanceStatsTest` | bounded ring buffer, average FPS, nearest-rank 1%/5% lows (p99/p95), median/spike threshold, duration-normalized spike rate comparison, compact comparison labels, session store and sanitized export |
| `FrameHistoryTest` | 15 s time-based graph history, worst-frame-per-bucket aggregation at very high FPS, expiry/empty buckets, clear |
| `SampleAccumulatorTest` | whole-session stats over 2,200 synthetic frames (1,200 fast + 1,000 slow), bucket resolution, tick stats/bounds and memory release, legacy session `elapsedSeconds` loading |
| `ReceiptDiffTest` | added/removed/updated mod diff, exact setting transition, sanitized non-causal report, newline/privacy, malformed baseline backup, future schema rejection without rewrite, >1 MB baseline backup skip, cap no-op flags |
| `ModHealthScannerTest` | Loader-resolved snapshot (nested mods, `provides`, built-ins, version predicates), installed-not-loaded INFO, `BREAKS` ERROR vs `CONFLICTS` INFO, mutual dedup, non-matching ranges, duplicate IDs, missing dependencies, malformed/unreadable/non-Fabric/oversized JARs, missing mixin/access widener, server-only, resource overlap INFO, missing folder, nested jars, sanitized report |
| `QuickActionRegistryTest` | register/filter/run, duplicate id rejection |
| `ModuleRegistryTest` | toggle callback only on change, duplicate rejection and filtering |
| `ProductionJarPackagingTest` | remapped JAR has expanded `fabric.mod.json` version and client entrypoint, icon entry present, every declared mixin class exists, no `.java` entries, exactly one JAR in `build/libs` |

## Fabric Client GameTest coverage (0.3.1 retains 0.3.0 checks)

Commands: `./gradlew runClientGameTest --console=plain` (clean) and `./gradlew runClientGameTest --console=plain -PcontrolCompatMods` (compat). The test runs the real Minecraft client in an isolated flat test world under `build/run/clientGameTest` (EULA accepted for the isolated integrated server, `clearRunDirectory = true`, test username `Player0`, test config deleted before each run). It never touches the normal `run/` client, personal worlds or a OneClient installation. Input is sent only to this isolated in-process test client through Fabric's `TestInput`.

Covered checks include:

- World/defaults: Input Scope disabled, Inspector/Quick Actions/Pack X-Ray/Change Receipt enabled, Performance Lab opt-in disabled; Control Home `F10`, Input Scope `I`; old default `H` does not open Control.
- Optional Mod Menu availability/safe reflection only when present; without Mod Menu `openModConfig` reports feedback and returns false.
- Hotwire conflict logic (synthetic): `key.hotwire.open` origin resolves to Hotwire; Control `H` + Hotwire `H` confirmed; Control `F10` + Hotwire `H` clean.
- Pack X-Ray backend: vanilla stone/grass, multipart `oak_fence`, multi-variant `oak_log`, texture role bound ≤4, unknown/missing empty reports; custom `control-test-override` pack (format 75 incl. `min_format`/`max_format`) wins blockstate/model/texture candidates and restores vanilla after removal; rendered four-color preview pixel check via `05c-home-pack-xray-override-details.png`; resource reload invalidates cache.
- Control Home navigation/search/Modules/Inspector/Quick Actions: search not focused on open/page switch/row click; Tab toggles; field click focuses; elsewhere blurs; typing/backspace auto-focuses; disabled pages expose direct enable buttons that persist config.
- Inspector: default confirmed overlaps 0, duplicate detection/restore, direct rebind to K and back to F10; Hotwire synthetic checks.
- Mod Menu/Iris navigation (compat run): real `ModsScreen` opens from Quick Actions, Esc returns; search `iris` opens real Iris `ShaderPackScreen`, Esc returns; unknown id/missing config fail cleanly.
- Settings/About: hotkey rebind/restore, accent/reduced motion, optional component list, compatibility notes match installed Sodium+Iris, renderer cached summary, scrolled screenshots.
- Performance Lab: enable samples frames/ticks; 1200 ms screen-open pause adds no ignored gap and no multi-second frame; recording >600 frames keeps live ring <=600 while saved session covers full recording; paused state keeps sample count fixed while elapsed advances; sessions A/B save with duration fields; comparison and diagnostics privacy; disable stops sampling and saves.
- Change Receipt: baseline stored locally without `minecraft`/`java`/`fabricloader`; no player/server/token/path fields; `bobView` exact transition; report sanitized; reload persistence; synthetic added/removed/updated mod diff; malformed baseline rejected with `.corrupt` backup and recovery notice; resave after recovery; 0.3.2 read-only mod folder health scan with synthetic JARs, sanitized report and clipboard copy.
- Layout captures: 854x480 at GUI scale 1/2, 1280x720 auto/scale 1, 640x360 auto, all pages; screenshots reviewed and clipping/spacing fixes applied.
- Input Scope: enabled through UI, rebound hotkey, gameplay Space/E routes, inventory screen routes, text-entry privacy incl. focus change to recipe book disarms and clears trace without another key event, auto-disarm, clear action, disable/re-enable, resource reload, disconnect/reconnect.

Compatibility run adds: all four optional mods detected; default confirmed overlaps with installed mods = 0; Mod Menu configurable list includes `iris`; real `ModsScreen` and Iris `ShaderPackScreen` open/return checks; About/Performance/diagnostics compatibility notes for Sodium+Iris.

## Production JAR isolated launch method

Launched the real remapped JAR with `KnotClient` (Fabric Loader 0.20.1) in isolated run directories under `build/run/productionTest/`, using the official Minecraft 1.21.11 client JAR, intermediary mappings, Fabric API `0.141.7+1.21.11` and downloaded Modrinth production mods. Dev classes/resources were removed from the Loom run classpath. The personal OneClient installation and normal `run/` client were not touched. Local logs (with local Windows paths, not tracked) are under `artifacts/phase5/`.

- 0.3.1 results are in the table above. VulkanMod `0.6.8+1.21.11` was downloaded from Modrinth and SHA-512 verified against the Modrinth API before the isolated run.
- Historical 0.1.1-alpha root cause: the reported OneClient startup crash was caused by installing `control-0.1.0-alpha-sources.jar` (no compiled classes). That crash was reproduced in isolated launches and fixed by disabling sources JAR output. `control-0.1.1-alpha.jar`, `control-0.2.0-alpha.jar`, `control-0.2.1-alpha.jar`, `control-0.3.0-alpha.jar` and `control-0.3.1-alpha.jar` all start normally in the isolated production environment.

## Not covered by automated tests (manual follow-up)

These were not performed by a human in a normal client and are not claimed as passed:

| Item | Status |
| --- | --- |
| Owner visual/interactive pass with `control-0.3.3-alpha.jar` in OneClient `1.4.45`/Vulkan (Mod Health 0 errors/0 warnings, Performance Lab high-FPS graph and capped/uncapped parity, comparison layout, Pack X-Ray previews, Change Receipt, diagnostic export) | Manual follow-up; isolated GameTests, production startup and isolated Polydium `1.4.43` parity verified, owner personal instance untouched |
| Interactive VulkanMod UI/gameplay rendering (Control Home, Pack X-Ray previews, Performance Lab) | Manual follow-up; startup verified with VulkanMod `0.6.8+1.21.11` only. Do not combine VulkanMod + Polydium (Polydium declares conflict; isolated startup failed) |
| Human visual/interactive pass in a normal client (mouse resizing/hover/click, external voice overlay overlap, real fullscreen) | Manual follow-up (layout screenshots reviewed at 640x360, 854x480 and 1280x720 with scales 1/2/auto) |
| Real OneClient interactive gameplay, Hotwire keybind rebind interaction in-game, owner's personal installation | Manual follow-up (isolated production startup verified with full mod set including Hotwire; H default confirmed in log; owner's actual instance untouched) |
| Performance Lab real benchmarking in representative gameplay, FPS claims, A/B noise floor | Manual follow-up (functional sampling/sessions/comparison/export/pause and >600-frame full-session checks tested in isolated world; no performance claim made) |
| Change Receipt with real added/removed/updated mods across a real restart | Manual follow-up (synthetic diff and setting change verified) |
| Input Scope human manual pass and default decision | Manual follow-up; remains experimental and disabled by default |
