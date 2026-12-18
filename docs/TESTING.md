# Testing

A successful build is not proof that a feature works in game. Results below separate what actually ran from what is still manual.

## Owner testing checklist (0.4.0-alpha)

Use only `build/libs/control-0.4.0-alpha.jar` in a test instance. Remove older Control JARs, especially any `-sources.jar`. Check the SHA-256 in `HANDOFF.md`. Record the environment, window size, GUI scale and pass/fail for each item.

### Shared smoke (each client)

- [ ] Client reaches a world with no Control errors in `logs/latest.log`.
- [ ] `F10` opens Control Home; `/control` works; `/control open` accepts `home`, `diagnostics`, `mod_health`, `performance_lab`, `sound_inspector`, `sounds` and `xray`; `Esc` closes.
- [ ] Six sidebar entries. On Tools: search, favorite, pin and open cards, and use the Favorites chip. A fifth pin shows `Shortcut limit: 4 max.`.
- [ ] Diagnostics shows complete Change Receipt before Mod Health; scroll to Mod Health and run scan, copy and expand findings.
- [ ] Settings keeps a rebound hotkey and accent after reopening. About shows environment notes.
- [ ] Sound Inspector: search `block.stone.break`, preview with `Enter`, and change Master with `-`/`+`; the value matches vanilla Sound settings.
- [ ] Performance Lab (enable first): average FPS vs `MINECRAFT NOW`, 15 s graph, record/stop, A/B compare, and pause while a screen is open.

### OneClient (owner OneClient `1.4.45`, test instance)

- [ ] Starts with OneClient mods; `H` does not open Control; check `F10`, `/control` and Hotwire.
- [ ] Small window (about 427x240): sidebar shows `Performance`, Tools hint is on a second line, and pin-limit text is not cut off.
- [ ] Check external voice overlay/sidebar overlap, mouse hover/click/wheel and fullscreen.
- [ ] Run Mod Health on the real mod set and record JAR/mod/error/warning counts. Run Change Receipt baseline/report, Pack X-Ray with a resource pack override, Quick Actions Mod Menu open/return, and Inspector rebind/restore.

### Polydium / Vulkan

- [ ] Test the owner's Polydium + Vulkan setup. In isolated tests, do not add VulkanMod `0.6.8+1.21.11` to Polydium: Polydium declares a conflict and startup failed.
- [ ] Start and open every primary page; enable Performance Lab, record a session, and compare two sessions.
- [ ] VulkanMod alone: start, open Home and resize; check pages, Pack X-Ray preview and Performance Lab graph. Interactive VulkanMod rendering is still unverified.
- [ ] Optional overhead check: same scene, Home closed, idle vs all modules off, several alternating runs; differences inside run-to-run spread are noise.

### Normal Fabric client

- [ ] Clean Fabric API + Control; optionally repeat with Sodium + Iris + ImmediatelyFast + Mod Menu.
- [ ] Check 427x240, 854x480 (GUI scale 2) and 1280x720: no clipped labels, reachable scrollbars, readable Diagnostics and narrow Performance comparison rows.
- [ ] Sound preview is audible at UI + Master levels; channel `-`/`+` matches vanilla Sound settings.
- [ ] Input Scope stays off by default; test it separately only if you choose to. Resize while Home is open; confirm no crash or lost input.

Report pass/fail per item, mod list, window/GUI scale and `logs/latest.log` on failure. Do not publish a release.

## 0.4.0-alpha automated checks (run 2026-12-17)

Stabilization pass over the 0.3.6 navigation candidate: shared pure-Java navigation/tool model, complete `/control open` command-key registration, pin-limit feedback, contiguous Diagnostics order, Tools keyboard scrolling, narrow-width polish, migrated config persistence and a fresh overhead check on the final JAR. Commands (Git Bash, Windows 11):

```bash
./gradlew build --console=plain
./gradlew runClientGameTest --console=plain
./gradlew runClientGameTest --console=plain -PcontrolCompatMods
```

- `./gradlew build --console=plain` succeeded; **127 unit tests, 0 failures, 0 errors, 0 skipped** across 23 test classes (`build/test-results/test/TEST-*.xml`). Added `ControlPageTest` (3: primary sidebar/tool grouping, enum/legacy alias mapping, every documented alias registered) and `ToolCatalogTest` (2: stable six-tool catalog/ids/config parity, experimental/module mapping). `ConfigStoreTest` (15) now asserts `LoadResult.migrated()` for migration and recovery. Production JAR: `build/libs/control-0.4.0-alpha.jar` only (SHA-256 `ef26b5c7e4a32912a480d1482dc28f456076c78f997ce8384f740492b152b387`). Archived verified `0.3.6-alpha` candidate: `artifacts/phase5-0.3.6/control-0.3.6-alpha.jar` (SHA-256 `30f1baf6b1a50d14ea7020e89f30d9e3309f4e7cbccab2c01fedaee3a3f716bf`); earlier preserved JARs under `artifacts/phase5-0.3.5/`, `phase5-0.3.4/`, `phase5-0.3.3/`, `phase5-0.3.2/`, `phase5-0.3.1/` and `phase4-0.3.0/` remain unchanged.
- Clean Fabric Client GameTest (final run after UI fixes): **539 checks passed**, exit 0, **72 screenshots** in local `artifacts/phase4/screenshots/`.
- Compatibility Client GameTest (Sodium 0.8.15, Iris 1.10.8, ImmediatelyFast 1.14.4, Mod Menu 17.0.1; final run): **551 checks passed**, exit 0, **74 screenshots** in local `artifacts/phase4/compat-screenshots/`.
- Screenshot review (0.4.0, clean and compat): `02-home-tools-default.png`, `02b-home-tools-favorited.png`, `02c-home-tools-pinned.png`, `02d-home-tools-favorites-filter.png`, `02e-home-diagnostics.png`, `02f-home-tools-shortcut-limit.png`, `layout-640x360-auto-tools.png`, `layout-640x360-auto-receipt.png`, `layout-1280x720-auto-receipt.png`, `12d-home-receipt-health.png`, `12d-home-receipt-health-expanded.png` and compat equivalents. Review fixes: sidebar now degrades `Performance Lab` → `Performance` → `Perf` (427x240 shows `Performance`), Tools toolbar hint moves to a second line instead of disappearing at narrow widths, and pin-limit feedback reads `Shortcut limit: 4 max.` and fits beside the search box. Re-verified in both reruns.

### 0.4.0 checks and regressions

- **Navigation model**: `ControlPage` lives in `src/main/java/com/gingewe/control/navigation/` with `ToolCatalog`; `ControlPageTest` asserts the six-entry primary sidebar, tool-page grouping, enum/legacy aliases and that `commandKeys()` includes every documented alias. `ToolCatalogTest` asserts six unique tools in stable order, `ControlConfig.KNOWN_TOOLS` parity, experimental flag only on Input Scope and module mappings.
- **Command registration**: GameTest `command registration uses every documented alias` checks the registered `/control open` branches against `ControlPage.commandKeys()`; `/control open` now derives from the same map as `fromKey`.
- **Pin/favorite limits**: GameTest pins all four shortcuts, checks all four render in the sidebar, rejects the fifth pin, checks visible feedback contains `Shortcut limit: 4 max.`, and verifies cleanup saves empty lists. `toggleToolFavorite`/`toggleSidebarShortcut` return explicit `ToggleResult` values.
- **Tools keyboard scrolling**: GameTest selects downward at narrow height, checks the selected card stays inside the visible body, checks `Up` selects the first card again and resets Tools page scroll to 0.
- **Diagnostics order**: GameTest checks `Mod Health card starts after the complete Change Receipt section` via `receiptDetailsBottom <= modHealthCardTop`; health scan, copy, expand and collapse checks now scroll each control into view first, verifying reachability after the reorder at 427x240.
- **Config migration persistence**: `ConfigStore.LoadResult` reports `migrated` (recovery false, migration true) and client initialization saves a migrated non-recovered config immediately; `ConfigStoreTest` covers both flags and migration/sanitization behavior.
- **Overhead check (final 0.4.0 JAR)**: isolated Polydium `1.4.43` lite Vulkan target with external `WorldRenderEvents.END_MAIN` probe, 3 × 7 alternating phases (9 OFF, 6 default-idle incl. Sound Inspector, 6 Performance Lab active) plus 2 × 4 no-Control phases. Median avg FPS: no Control 5260.8, OFF 5169.9 (−1.73%), default idle 5348.1 (+1.66%), Performance Lab active 5402.7 (+2.70%); all differences lie inside the run-to-run spread and low-sample noise (OFF range 4049.5–5644.6 FPS). No measurable overhead detected in this isolated high-FPS scenario; no speedup claimed. Details in `PERFORMANCE_LAB.md`.
- **Not run**: isolated production startup with the 0.4.0 JAR; startup evidence remains from the earlier 0.3.3/0.3.2 production runs on the unchanged startup path, and the 0.4.0 production packaging test passes.

## 0.3.6-alpha automated checks (run 2026-12-17)

Source, tests, docs and version changed for the navigation reorganization: minimal six-entry sidebar, central Tools page with searchable cards/favorites/sidebar shortcuts, Diagnostics grouping and config version 3. Commands (Git Bash, Windows 11):

```bash
./gradlew build --console=plain
./gradlew runClientGameTest --console=plain
./gradlew runClientGameTest --console=plain -PcontrolCompatMods
```

- `./gradlew build --console=plain` succeeded; **122 unit tests, 0 failures, 0 errors, 0 skipped** (`build/test-results/test/TEST-*.xml`). Added 2 `ConfigStoreTest` cases for invalid/duplicate/over-limit navigation tool sanitization and null lists; version-2→3 migration preserves explicit module flags including `soundInspectorEnabled = false` and adds empty navigation lists without a recovery message. Production JAR: `build/libs/control-0.3.6-alpha.jar` only (SHA-256 `30f1baf6b1a50d14ea7020e89f30d9e3309f4e7cbccab2c01fedaee3a3f716bf`). Archived `0.3.5-alpha` copy rebuilt from commit `b1dc1f2`: `artifacts/phase5-0.3.5/control-0.3.5-alpha.jar` (SHA-256 `4849681c69dcf5c0dffb5de2f1bd308beabb8fe9bb643438aa3ec1ad3135774b`); earlier preserved JARs remain unchanged.
- Clean Fabric Client GameTest: **524 checks passed**, exit 0, **70 screenshots** in local `artifacts/phase4/screenshots/`.
- Compatibility Client GameTest (Sodium 0.8.15, Iris 1.10.8, ImmediatelyFast 1.14.4, Mod Menu 17.0.1): **536 checks passed**, exit 0, **72 screenshots** in local `artifacts/phase4/compat-screenshots/`.
- Screenshot review (0.3.6, clean and compat): `02-home-tools-default.png`, `02b-home-tools-favorited.png`, `02c-home-tools-pinned.png`, `02d-home-tools-favorites-filter.png`, `02e-home-diagnostics.png`, `layout-640x360-auto-tools.png`, `layout-854x480-scale1-tools.png`, `layout-1280x720-auto-tools.png`, `layout-1280x720-auto-receipt.png` and compat `02c-home-tools-pinned.png`. Initial narrow captures showed a truncated Tools subtitle/status line; shortened the subtitle to `Utilities and shortcuts`, changed experimental status to `On`/`Off` and Modules status to `7 modules`, and hid the toolbar hint when it does not fit. Re-verified in both runs.

### 0.3.6 checks and regressions

- **Navigation model**: `ControlPage.TOOLS` added; primary sidebar order is Overview, Tools, Diagnostics, Performance Lab, Settings, About; `RECEIPT` title is `Diagnostics` with subtitle `Change Receipt and Mod Health`; tool pages highlight Tools; Left/Right cycles primary pages and maps tool pages relative to Tools.
- **Tools page**: six cards; search `xray` filters to `pack_xray`; clearing restores six; star toggles Inspector favorite and saves `favoriteTools`; pin toggles Inspector sidebar shortcut and saves `sidebarShortcuts`; Favorites chip shows only Inspector; All chip restores six; sidebar shortcut opens Inspector; Down+Enter opens Quick Actions; card click opens Inspector; unpin/unfavorite restores empty lists and saves.
- **Diagnostics and deep links**: Diagnostics title/subtitle; `fromKey` aliases for `diagnostics`, `receipt`, `tools`, `actions`, `xray`, `perf`, `sounds`, `mixer`; Quick Actions include `Open Control Tools` and `Open Control Diagnostics`; existing module list/search/toggle checks still pass; on-disk config compares `favoriteTools`/`sidebarShortcuts`.
- **Layout**: TOOLS added to 854x480 scale1/scale2, 1280x720 auto/scale1 and 640x360 auto captures; Diagnostics captured at 1280x720 auto. Tools uses two columns at content width >=340 px and one below.

## 0.3.5-alpha automated checks (run 2026-12-17)

Source, tests, docs and version changed for Sound Inspector and the vanilla channel mixer, plus next-capability research. Commands (Git Bash, Windows 11):

```bash
./gradlew build --console=plain
./gradlew runClientGameTest --console=plain
./gradlew runClientGameTest --console=plain -PcontrolCompatMods
```

- `./gradlew build --console=plain` succeeded; **120 unit tests, 0 failures, 0 errors, 0 skipped** (`build/test-results/test/TEST-*.xml`). Added `SoundResolverTest` (10 tests), `SoundMixerTest` (4 tests), and 2 `ConfigStoreTest` migration tests (version-1 config enables Sound Inspector without recovery message; version-2 explicit `false` stays false). Production JAR: `build/libs/control-0.3.5-alpha.jar` only (SHA-256 `47d821498908abdd952d0e6b74ed9c0ab9fa4b756e1941dc46f3836811abbd49`). Archived `0.3.4-alpha` copy rebuilt from commit `9b65da3`: `artifacts/phase5-0.3.4/control-0.3.4-alpha.jar` (SHA-256 `71cf71ca1a56a225344b933a9b9ee34e45659abd0f2b001fb3879be37ff1b99f`); earlier preserved JARs under `artifacts/phase5-0.3.3/`, `artifacts/phase5-0.3.2/`, `artifacts/phase5-0.3.1/` and `artifacts/phase4-0.3.0/` remain unchanged.
- Clean Fabric Client GameTest: **479 checks passed**, exit 0, **61 screenshots** in local `artifacts/phase4/screenshots/`.
- Compatibility Client GameTest (Sodium 0.8.15, Iris 1.10.8, ImmediatelyFast 1.14.4, Mod Menu 17.0.1): **491 checks passed**, exit 0, **63 screenshots** in local `artifacts/phase4/compat-screenshots/`.
- Screenshot review (0.3.5, clean and compat): `17-home-sound.png` (11 mixer channels, full/short labels, 17×13 `-`/`+` buttons, complete note), `17b-home-sound-detail.png` (stone break subtitle, preview status, variants), `17c-home-sound-override.png` (override event detail, registry warning, notes, pack label), `layout-1280x720-auto-sound.png`, `layout-640x360-auto-sound.png` (full labels, events list and selected `minecraft:ui.button.click` visible). Initial screenshots showed `...` buttons and truncated channel labels in narrow cells; fixed with wider buttons, short labels and 19 px rows, then re-verified in both runs.

### 0.3.5 checks and regressions

- **Pure resolver/mixer**: `SoundResolverTest` covers file variants/defaults, unqualified namespace defaulting to `minecraft`, later-layer appends and retained subtitle, `replace` resetting variants/subtitle, event references, malformed entries/layers with notes, missing event/empty `sounds`/unreadable layer, layer/variant limits, case-insensitive token filtering and qualification/invalid ids. `SoundMixerTest` covers 5% step clamping, percentage rounding/text, effective-volume math and NaN/bounds. `ConfigStoreTest` covers the version-2 migration and explicit-false preservation.
- **Vanilla Sound page**: opens via `ControlPage.SOUND`; event list >100 includes `minecraft:block.stone.break` and `minecraft:ui.button.click`; default selection `minecraft:ui.button.click`; 11 mixer rows with row 0 `master`/translated label/`100%`/effective `100%`; search `block.stone.break` filters to one event, resolves registered/defined with subtitle `subtitles.block.generic.break`, 4 variants, vanilla winners for all files and `sounds.json`; keyboard `Tab` then `Enter` previews via real `SoundManager.play` and sets `Preview requested...`; unknown preview returns `Preview unavailable`; Master `-`/`+` updates value (1.0 → 0.95 → 1.0), row text, `options.txt` `soundCategory_master:0.95` persistence and restore.
- **Override pack sound fixture**: `control-test-override` writes `assets/control_test/sounds.json` (`test.sound`: subtitle, sample with volume 0.5 / pitch 1.25 / weight 2 / stream / attenuation 8, unqualified `dig/stone1`, event reference `minecraft:block.stone.break`), declaration-only `assets/control_test/sounds/test/sample.ogg`, and `assets/minecraft/sounds.json` replacing `block.stone.break` with one sample variant. Checks: custom event in list and `SoundManager.getSoundEvent`; report defined/unregistered with subtitle and 3 variants (declared sample fields, override pack label, unqualified `minecraft:sounds/dig/stone1.ogg`, event reference not a file); override pack wins sample file and `sounds.json`; stone break has 1 variant, replace layer/replacedEarlier/note, shadowed vanilla `sounds.json` candidate and override variant winner; UI search finds override event; after disabling/removing the pack, stone break returns to 4 variants with vanilla `sounds.json` winner and custom event is gone.
- **Reload/config/module checks**: resource reload increments both `PackXrayService.cacheGeneration()` and `SoundInspectorService.cacheGeneration()`; on-disk config compares `soundInspectorEnabled`; module search `insp` matches `inspector` and `sound_inspector`; clearing search restores 7 modules.
- **Layout**: SOUND added to 1280x720 auto and 640x360 auto captures. At 427x240 logical, the 19 px row mixer card is 176 px tall including its note; two columns switch to one column below 250 px content width; short English labels (`Master`, `Jukebox`, `Friendly`, `Ambient`, etc.) appear only when full translated labels do not fit.

## 0.3.4-alpha automated checks (run 2026-12-17)

Source, tests, docs and version changed for the time-based live FPS window, honest measurement-window labels, separate Minecraft FPS card, Polydium diagnostics, graph millisecond axis, responsive comparison/scrollbar fixes, expandable Mod Health findings with scanner notes, and confirmed module-audit defect fixes (comparison rounding, no-baseline report, live Input Scope keybind, atomic health snapshot, ModelResolver namespace/cycle at depth bound, newest-12 session load, Overview refresh and dynamic heights). Commands (Git Bash, Windows 11):

```bash
./gradlew build --console=plain
./gradlew runClientGameTest --console=plain
./gradlew runClientGameTest --console=plain -PcontrolCompatMods
```

- `./gradlew build --console=plain` succeeded; **104 unit tests, 0 failures, 0 errors, 0 skipped** (`build/test-results/test/TEST-*.xml`). Added 6 audit tests plus 4 `SessionGuardTest` tests beyond the earlier 0.3.4 candidate: `PerformanceStatsTest` comparison display-rounding consistency and newest-12 load, `ReceiptDiffTest` no-baseline report, `ModelResolverTest` declaring-namespace relative texture and depth-boundary cycle, `ModHealthScannerTest` snapshot truncation notes/flags, and `SessionGuardTest` duplicate-start guard; `TimedSampleWindowTest` also asserts the capped high-FPS actual window duration. Production JAR: `build/libs/control-0.3.4-alpha.jar` only (SHA-256 `0f101f985e41e2bfdadb0255babcf2c2a8b4cddc34d4b794da5cadeb4a7873e9`). Preserved 0.3.3 JAR: `artifacts/phase5-0.3.3/control-0.3.3-alpha.jar` (SHA-256 `9bd546d6fe1bc880d0d4328d2c6e2edf0fc3f45d5d3754c34abcb568dd27db40`); earlier preserved JARs under `artifacts/phase5-0.3.2/`, `artifacts/phase5-0.3.1/` and `artifacts/phase4-0.3.0/` remain unchanged.
- Clean Fabric Client GameTest: **429 checks passed**, exit 0, **56 screenshots** in local `artifacts/phase4/screenshots/`.
- Compatibility Client GameTest (Sodium 0.8.15, Iris 1.10.8, ImmediatelyFast 1.14.4, Mod Menu 17.0.1): **441 checks passed**, exit 0, **58 screenshots** in local `artifacts/phase4/compat-screenshots/`.
- Screenshot review (0.3.4): reviewed `11-home-performance.png` (`AVERAGE FPS 119.6` / `last 5.9 s`, `MINECRAFT NOW 120 fps` / `1 s counter`, lows `p99 in window` / `p95 in window`), `11h-home-performance-graph-axis.png` (`AVERAGE FPS 120.0` / `last 0.54 s` and `33 ms`/`17 ms`/`0 ms` axis labels), `11f-home-performance-comparison-wide.png` (wrapped notes and complete four-column table with gray `0.0 /min`), `11g-home-performance-comparison-narrow.png` (stacked rows at 854×480 scale 2), `12d-home-receipt-health.png`, `12d-home-receipt-health-expanded.png`, `12d-home-receipt-health-expanded-lower.png` (nested-jar scan note under wrapped expanded findings) and `12e-home-receipt-narrow-bottom.png` (complete non-causal footer note and narrow receipt scroll).

### 0.3.4 checks and regressions

- **Time-based live window**: `TimedSampleWindowTest` (4 tests) covers 10 s at 30 FPS (~300 samples, ~30 FPS), a 20 s simulated 2000 FPS session staying bounded at 8192 samples with the capped actual window duration (~4.096 s, under the 10 s cap), expiry relative to the latest sample, invalid samples and clear. `SampleAccumulatorTest` still verifies whole-recording stats over 2200 frames; `FrameHistoryTest` (3 tests) retains 15 s graph coverage. GameTest waits for a >700-frame recording and checks `frameSampleCount() <= PerformanceLabService.LIVE_MAX_SAMPLES` while saved session stats cover the whole recording.
- **Separate Minecraft FPS and honest window labels**: GameTest checks five cards (`perfCardValues.length == 5`), card 0 equals Control's measured average, card 1 equals `perfCurrentFpsText` (`<n> fps`) and differs from card 0; `AVERAGE FPS` subtext matches `expectedWindowLabel(perfFrames.windowSeconds())` (`last X s` or `no samples yet`), `MINECRAFT NOW` subtext is `1 s counter`, and low subtexts are `p99 in window`/`p95 in window`. FPS parity GameTest: clean 30 vs 29.96, uncapped 2144 vs 1960.93 (4986 samples); compat 30 vs 29.98, uncapped 1587 vs 1525.07 (3878 samples).
- **Module-audit defect fixes**: GameTest verifies comparison delta/sign/color/`changed()` agree after display rounding, explicit no-baseline Receipt start/report/copy feedback, nested-jar health scan notes, expanded-health reset on a new report, and Input Scope rebind to `K` while the inventory screen is open (full restart of the earlier recipe-book-focus checks retained). Unit tests cover the pure-Java sides (comparison rounding, newest-12 session load, no-baseline report, declaring-namespace relative texture, cycle at depth boundary, snapshot truncation notes/flags).
- **Regression follow-ups**: the custom override pack includes `control_test:bad_fixture` with a non-PNG `.png` texture; GameTest checks its winning texture candidate resolves, `PackXrayTextureCache.preview` rejects it with `Texture preview requires a PNG file.` before decode, cache size is unchanged, and a second call repeats the error without eviction. `SessionGuardTest` (4 tests) checks the pure-Java guard used by `PerformanceLabService`: start rejected while inactive or already recording without clearing the active recording, stop allows restart, repeated active set keeps recording, and deactivation clears recording state.
- **Graph ms axis**: GameTest checks top/mid labels end with ` ms`; screenshot `11h` shows `33 ms`, `17 ms`, `0 ms`.
- **Polydium diagnostic list**: `OptimizationModCatalogTest` checks unique ids and `polydium` → `Polydium` (and that VulkanMod is not mislabeled as an optimization mod); `EnvironmentInfo.optimizationMods()` uses the catalog. No Polydium JAR is loaded in the clean/compat GameTest.
- **Responsive comparison + scrollbar**: GameTest wide checks at 640×360 (four-column table, page overflow, scrollbar visible/thumb bounded, wheel scroll to comparison, thumb moves, bottom clamp/thumb reaches track bottom, top clamp/thumb at track top) and narrow checks at 854×480 GUI scale 2 (`perfComparisonStacked=true`, stacked rows reachable, receipt overflow/scrollbar/bottom clamp). `11f`, `11g`, `12e` reviewed.
- **Expanded Mod Health findings and notes**: synthetic report now includes a third JAR (`control-health-c.jar`) giving 10 findings and nested-jar metadata; GameTest checks `Show all 10` button, expansion, increased `pageMaxScroll`, scroll to expanded lower wrapping, collapse via `Show less`, the nested-jar scan note, and that a new report resets expanded findings when returning to Receipt; screenshots `12d-home-receipt-health-expanded.png` and `-expanded-lower.png` reviewed (note visible). **Owner manual pass (0.3.3-alpha, personal OneClient `1.4.45` + Polydium + Vulkan)**: Mod Health, Pack X-Ray, Change Receipt, benchmark recording, A/B comparison and diagnostic export passed; Mod Health reported **145 JARs, 405 loaded mods, 0 errors, 0 warnings, 3 informational resource overlaps**. Personal install untouched by automated runs.
- **Overhead A/B/A**: isolated Polydium `1.4.43` Vulkan lite production client, external `WorldRenderEvents.END_MAIN` probe, 3 × 7 alternating phases plus 2 × 4 no-Control phases (details and numbers in `PERFORMANCE_LAB.md`): median avg FPS 4755.6 (no Control), 4648.5 (all modules off), 4798.8 (default idle), 4701.8 (Performance Lab active); all differences inside run-to-run phase spread (no measurable overhead in this scenario).

## 0.3.3-alpha automated checks (historical, run 2026-12-17)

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
- **FPS parity**: GameTest compares `PerformanceLabService.frameStats().avgFps()` with `Minecraft.getFps()` after `resetWindow()` at FPS limit 30 and 260; clean run 30 vs 29.97 and uncapped 75 vs 76.07; compat run 30 vs 29.99 and uncapped 75 vs 75.64. Isolated Polydium `1.4.43` Vulkan lite run: capped 30 → Minecraft 30, Control 30.07; uncapped 260 → Minecraft 260, Control 260.0004; uncapped 1500 → Minecraft 5346, Control 5058.57 after settling (mid-run 4047 vs 4785). Full OneClient set run2: capped 30 → 30 vs 30.31; uncapped 260 → 260 vs 258.07; uncapped 1500 → 1941 vs 2804.95 (not settled). At 1500 unlimited both report thousands of FPS; the remaining difference was the 600-frame live window versus Minecraft's 1-second counter (0.3.4 replaces it with the time-based window). Automated runs did not touch Owner OneClient `1.4.45`; the owner manual pass completed separately (see 0.3.4 section).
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
- **Pack X-Ray PNG precheck**: covered indirectly by the existing four-color PNG override GameTest (preview still renders); now directly covered by the 0.3.4 non-PNG fixture GameTest and no-error-caching checks.
- **Performance Lab duplicate start guard**: code-reviewed and now covered by the 0.3.4 pure-Java `SessionGuard`/`SessionGuardTest` duplicate-start tests.
- **Control Home render allocations**: code-reviewed only; no benchmark was run for the open-screen allocation changes.
- **Branding**: mod icon entry checked by unit test and CI; in-game brand mark reviewed in clean screenshots. A Freebuff design board with the three concepts and selected usage was created and checked via artifact read; live render was unavailable because no Freebuff tab answered. Figma was not connected.

### 0.3.0-alpha automated checks (earlier run 2026-12-16)

- `./gradlew build --console=plain`: 75 unit tests, 0 failures/errors/skipped; `control-0.3.0-alpha.jar` only.
- Clean GameTest: 368 checks, 49 screenshots; compat GameTest: 380 checks, 51 screenshots.
- Isolated production startup with `control-0.3.0-alpha.jar`: clean 49 mods and full OneClient 408 mods `STARTUP_OK`; no VulkanMod jar in that set.
- 0.3.0 fixes retained in 0.3.1: Pack X-Ray `blit` UV order with rendered four-color pixel regression; `GameRendererMixin` frame hook; bounded `SampleAccumulator` full-session stats; search focus/spacing; graphite redesign; direct enable controls; paused recording checks; >600-frame session checks.

## Unit tests — 127 tests, 0 failures, 0 errors, 0 skipped

Run by `./gradlew test`. Pure Java only; no Minecraft classes are loaded. `test` depends on `remapJar`, and `ProductionJarPackagingTest` inspects the real remapped production JAR.

| Test class | Coverage |
| --- | --- |
| `ConfigStoreTest` | defaults on missing file, save/load round trip, atomic temp cleanup, malformed/empty/oversized recovery with `.corrupt` backup, newer config version recovery, invalid hotkey/accent sanitization, missing fields, F10 new default and legacy hotkey preservation, new module defaults, **>1 MB backup skip**, version-2 explicit `soundInspectorEnabled=false` preservation, version-1 migration enabling Sound Inspector without recovery message, navigation list sanitization, `LoadResult.migrated()` flags (migration true, recovery false) |
| `SoundResolverTest` | `sounds.json` layer merge, defaults, unqualified `minecraft` namespace, append/subtitle retention, `replace` reset, event references, malformed/missing/unreadable notes, layer/variant bounds, token filter, qualification/invalid ids |
| `SoundMixerTest` | 5% stepping and clamping, percentage text/rounding, vanilla effective-volume math, non-finite inputs |
| `InputScopeServiceTest` | inactive/disabled behavior, gameplay Space/E routes, inventory/screen route difference, 5 s auto-disarm, expiry edge, unsupported keys, F/Q action-only handling, text-entry disarm + trace drop, bounded last-test-only events, grace window, clear/re-arm |
| `HotkeyPreferenceTest` | custom `options.txt` bindings win over stale config, legacy defaults upgrade, saved non-default bindings preserved |
| `KeybindOriginRulesTest` | reliable mod prefix/category namespace resolution, unknown `key.<modid>.*` not mislabeled, vanilla categories, sorted longest-prefix safety |
| `KeybindInspectorTest` | overlap detection, unbound exclusion, Debug/Spectator context-only exclusion, query filtering |
| `ConflictClassificationTest` | confirmed vs potential vs context-separated separation, `findOverlaps` confirmed-only contract, free-key suggestions never modify bindings, origin searchable |
| `EnvironmentCompatibilityTest` | Sodium+Iris/VulkanMod/ImmediatelyFast warnings, verified VulkanMod startup note, Polydium conflict/failure note, clean stacks produce no false notes |
| `ModelResolverTest` | blockstate variant/multipart selection, multipart apply arrays/weights, child texture override, model parent chain and texture variable resolution, declaring-namespace relative textures, missing parent/cycle/depth-limit notes, cycle at the depth boundary reported as cycle, unsupported/missing model notes |
| `PerformanceStatsTest` | bounded ring buffer, average FPS, nearest-rank 1%/5% lows (p99/p95), median/spike threshold, duration-normalized spike rate comparison, compact comparison labels, display-rounded comparison delta/sign/color/`changed()`, session store keeps newest 12 on load and sanitized export |
| `SessionGuardTest` | inactive start rejected, duplicate start rejected without clearing active recording, stop permits restart, repeated active set keeps recording, deactivation clears recording state |
| `FrameHistoryTest` | 15 s time-based graph history, worst-frame-per-bucket aggregation at very high FPS, expiry/empty buckets, clear |
| `TimedSampleWindowTest` | 10 s live window at 30 FPS, bounded 8192-sample high-FPS window with actual capped window duration, expiry relative to latest sample, invalid samples/clear |
| `OptimizationModCatalogTest` | unique optimization mod ids and Polydium entry in diagnostics catalog |
| `SampleAccumulatorTest` | whole-session stats over 2,200 synthetic frames (1,200 fast + 1,000 slow), bucket resolution, tick stats/bounds and memory release, legacy session `elapsedSeconds` loading |
| `ReceiptDiffTest` | added/removed/updated mod diff, exact setting transition, sanitized non-causal report, explicit no-baseline report without diff sections, newline/privacy, malformed baseline backup, future schema rejection without rewrite, >1 MB baseline backup skip, cap no-op flags |
| `ModHealthScannerTest` | Loader-resolved snapshot (nested mods, `provides`, built-ins, version predicates), installed-not-loaded INFO, `BREAKS` ERROR vs `CONFLICTS` INFO, mutual dedup, non-matching ranges, duplicate IDs, missing dependencies, malformed/unreadable/non-Fabric/oversized JARs, missing mixin/access widener, server-only, resource overlap INFO, missing folder, nested jars, snapshot truncation notes/flags, sanitized report |
| `QuickActionRegistryTest` | register/filter/run, duplicate id rejection |
| `ModuleRegistryTest` | toggle callback only on change, duplicate rejection and filtering |
| `ControlPageTest` | six-entry primary sidebar and Performance Lab primary grouping, tool-page classification, enum/legacy alias mapping, `commandKeys()` includes every documented alias |
| `ToolCatalogTest` | six unique tools in stable order, shared ids with `ControlConfig.KNOWN_TOOLS`, only Input Scope experimental, module mappings |
| `ProductionJarPackagingTest` | remapped JAR has expanded `fabric.mod.json` version and client entrypoint, icon entry present, every declared mixin class exists, no `.java` entries, exactly one JAR in `build/libs` |

## Fabric Client GameTest coverage (0.3.1 retains 0.3.0 checks)

Commands: `./gradlew runClientGameTest --console=plain` (clean) and `./gradlew runClientGameTest --console=plain -PcontrolCompatMods` (compat). The test runs the real Minecraft client in an isolated flat test world under `build/run/clientGameTest` (EULA accepted for the isolated integrated server, `clearRunDirectory = true`, test username `Player0`, test config deleted before each run). It never touches the normal `run/` client, personal worlds or a OneClient installation. Input is sent only to this isolated in-process test client through Fabric's `TestInput`.

Covered checks include:

- World/defaults: Input Scope disabled, Inspector/Quick Actions/Pack X-Ray/Change Receipt enabled, Performance Lab opt-in disabled; Control Home `F10`, Input Scope `I`; old default `H` does not open Control.
- Optional Mod Menu availability/safe reflection only when present; without Mod Menu `openModConfig` reports feedback and returns false.
- Hotwire conflict logic (synthetic): `key.hotwire.open` origin resolves to Hotwire; Control `H` + Hotwire `H` confirmed; Control `F10` + Hotwire `H` clean.
- Pack X-Ray backend: vanilla stone/grass, multipart `oak_fence`, multi-variant `oak_log`, texture role bound ≤4, unknown/missing empty reports; custom `control-test-override` pack (format 75 incl. `min_format`/`max_format`) wins blockstate/model/texture candidates and restores vanilla after removal; non-PNG fixture is rejected with `Texture preview requires a PNG file.` before decode, failure is not cached and repeats without eviction; rendered four-color preview pixel check via `05c-home-pack-xray-override-details.png`; resource reload invalidates cache.
- Sound Inspector: default enabled; 7-module list/search; event list/default selection and 11 mixer rows; stone break resolution (registered, subtitle key, 4 variants, vanilla winners); preview via Enter with real `SoundManager.play` and unknown-event rejection; Master minus/plus updates value, saves `options.txt` and restores; override pack sound event in list and real `SoundManager`, 3 variants with declared fields/namespaces/event reference and override pack winners; `block.stone.break` replace definition (1 variant, replace layer/note, shadowed vanilla candidates); override UI search; pack removal restores 4 vanilla variants and removes custom event; resource reload invalidates `SoundInspectorService.cacheGeneration()`; `soundInspectorEnabled` on-disk config match; SOUND layout captures.
- Control Home navigation/search/Modules/Inspector/Quick Actions: search not focused on open/page switch/row click; Tab toggles; field click focuses; elsewhere blurs; typing/backspace auto-focuses; disabled pages expose direct enable buttons that persist config.
- Navigation stabilization (0.4.0): full `/control open` alias registration; pin limit rejection/feedback/save cleanup; Tools keyboard selection scrolling, selected card bounds and Up scroll reset; Diagnostics title/subtitle and Change Receipt-before-Mod-Health ordering; scrolled reachability of health scan/copy/expand controls.
- Inspector: default confirmed overlaps 0, duplicate detection/restore, direct rebind to K and back to F10; Hotwire synthetic checks.
- Mod Menu/Iris navigation (compat run): real `ModsScreen` opens from Quick Actions, Esc returns; search `iris` opens real Iris `ShaderPackScreen`, Esc returns; unknown id/missing config fail cleanly.
- Settings/About: hotkey rebind/restore, accent/reduced motion, optional component list, compatibility notes match installed Sodium+Iris, renderer cached summary, scrolled screenshots.
- Performance Lab: enable samples frames/ticks; 1200 ms screen-open pause adds no ignored gap and no multi-second frame; recording >700 frames keeps live window <=8192 samples while saved session covers full recording; separate average and Minecraft Now cards with honest window labels (`last X s`, `1 s counter`, `p99`/`p95 in window`); ms graph labels; wide four-column and narrow stacked comparison; comparison delta/color agrees after display rounding; mouse-wheel scrolling clamps at top/bottom and scrollbar thumb stays within track/moves; paused state keeps sample count fixed while elapsed advances; sessions A/B save with duration fields; comparison and diagnostics privacy; Overview refreshes live; disable stops sampling and saves.
- Change Receipt: baseline stored locally without `minecraft`/`java`/`fabricloader`; no player/server/token/path fields; `bobView` exact transition; report sanitized; reload persistence; synthetic added/removed/updated mod diff; malformed baseline rejected with `.corrupt` backup and recovery notice; resave after recovery; explicit no-baseline start/report/copy feedback; 0.3.2 read-only mod folder health scan with synthetic JARs, sanitized report and clipboard copy; 0.3.4 expanded findings (`Show all N`/`Show less`, wrapped lines, extra scroll content), nested-jar scan notes, expansion reset on a new report and narrow receipt scrollbar/footer.
- Layout captures: 854x480 at GUI scale 1/2, 1280x720 auto/scale 1, 640x360 auto, all pages; responsive Performance comparison at 640×360 and 854×480 scale 2, narrow Receipt scroll; screenshots reviewed and clipping/spacing fixes applied.
- Input Scope: enabled through UI, rebound hotkey, gameplay Space/E routes, inventory screen routes (including rebind to `K` while the inventory screen is open, config sync and restore to `I`), text-entry privacy incl. focus change to recipe book disarms and clears trace without another key event, auto-disarm, clear action, disable/re-enable, resource reload, disconnect/reconnect.

Compatibility run adds: all four optional mods detected; default confirmed overlaps with installed mods = 0; Mod Menu configurable list includes `iris`; real `ModsScreen` and Iris `ShaderPackScreen` open/return checks; About/Performance/diagnostics compatibility notes for Sodium+Iris.

## Production JAR isolated launch method

Launched the real remapped JAR with `KnotClient` (Fabric Loader 0.20.1) in isolated run directories under `build/run/productionTest/`, using the official Minecraft 1.21.11 client JAR, intermediary mappings, Fabric API `0.141.7+1.21.11` and downloaded Modrinth production mods. Dev classes/resources were removed from the Loom run classpath. The personal OneClient installation and normal `run/` client were not touched. Local logs (with local Windows paths, not tracked) are under `artifacts/phase5/`.

- 0.3.1 results are in the table above. VulkanMod `0.6.8+1.21.11` was downloaded from Modrinth and SHA-512 verified against the Modrinth API before the isolated run.
- Historical 0.1.1-alpha root cause: the reported OneClient startup crash was caused by installing `control-0.1.0-alpha-sources.jar` (no compiled classes). That crash was reproduced in isolated launches and fixed by disabling sources JAR output. `control-0.1.1-alpha.jar`, `control-0.2.0-alpha.jar`, `control-0.2.1-alpha.jar`, `control-0.3.0-alpha.jar` and `control-0.3.1-alpha.jar` all start normally in the isolated production environment.

## Not covered by automated tests (manual follow-up)

These were not performed by a human in a normal client and are not claimed as passed:

| Item | Status |
| --- | --- |
| Owner visual/interactive pass with `control-0.3.3-alpha.jar` in OneClient `1.4.45`/Vulkan | **Passed (owner report, 2026-12-17)**: Mod Health (145 JARs / 405 mods / 0 errors / 0 warnings / 3 INFO overlaps), Pack X-Ray, Change Receipt, benchmark recording, A/B comparison, diagnostic export; personal instance untouched by automated runs |
| Owner visual/interactive pass with `control-0.4.0-alpha.jar` in OneClient `1.4.45`/Vulkan (Tools sidebar labels/hint/pin-limit feedback, Diagnostics order and scrolled Mod Health, `/control open` aliases, retained 0.3.6/0.3.5 pages) | Manual follow-up; automated GameTests verified on clean and compat runs, owner personal instance untouched |
| Owner visual/interactive pass with `control-0.3.6-alpha.jar` in OneClient `1.4.45`/Vulkan (six-entry sidebar, Tools search/cards/favorites/pinned shortcuts, Diagnostics grouping, preserved deep links/module toggles, retained pages) | Manual follow-up (retained behavior covered by the 0.4.0 candidate); automated GameTests verified on clean and compat runs, owner personal instance untouched |
| Owner visual/interactive pass with `control-0.3.5-alpha.jar` in OneClient `1.4.45`/Vulkan (Sound page mixer/preview/detail, override pack explanation, retained 0.3.4 performance/health pages) | Manual follow-up (retained behavior covered by the 0.4.0 candidate); automated GameTests verified on clean and compat runs, owner personal instance untouched |
| Owner visual/interactive pass with `control-0.3.4-alpha.jar` in OneClient `1.4.45`/Vulkan (time-based live FPS with honest window labels, Minecraft Now, ms axis, expandable health and scan notes, stacked narrow comparison/scrollbar, Polydium in diagnostics) | Manual follow-up (superseded by 0.3.5 candidate); automated GameTests and isolated overhead runs verified, owner personal instance untouched |
| Human listening check for Sound Inspector preview and channel steps | Manual follow-up; preview verified through real `SoundManager.play` result and UI status, mixer through `options.txt`; automated runs cannot judge audio output |
| Interactive VulkanMod UI/gameplay rendering (Control Home, Pack X-Ray previews, Performance Lab) | Manual follow-up; startup verified with VulkanMod `0.6.8+1.21.11` only. Do not combine VulkanMod + Polydium (Polydium declares conflict; isolated startup failed) |
| Human visual/interactive pass in a normal client (mouse resizing/hover/click, external voice overlay overlap, real fullscreen) | Manual follow-up (layout screenshots reviewed at 640x360, 854x480 and 1280x720 with scales 1/2/auto) |
| Real OneClient interactive gameplay, Hotwire keybind rebind interaction in-game, owner's personal installation | Manual follow-up (isolated production startup verified with full mod set including Hotwire; H default confirmed in log; owner's actual instance untouched) |
| Performance Lab real benchmarking in representative gameplay, FPS claims, broader A/B noise floor | Manual follow-up (functional sampling/sessions/comparison/export/pause and >700-frame full-session checks tested in isolated world; isolated Polydium `1.4.43` lite Vulkan A/B/A overhead measured with no difference beyond noise; no FPS improvement claim made) |
| Change Receipt with real added/removed/updated mods across a real restart | Manual follow-up (synthetic diff and setting change verified) |
| Input Scope human manual pass and default decision | Manual follow-up; remains experimental and disabled by default |
