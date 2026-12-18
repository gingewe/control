# Changelog

## 0.4.0-alpha — Review and stabilization: shared navigation model, UX fixes, migration persistence and overhead check (2026-12-17)

Candidate build for owner testing from `0.3.6-alpha` (commit `cb53de8`). The verified `0.3.6-alpha` candidate JAR is preserved locally at `artifacts/phase5-0.3.6/control-0.3.6-alpha.jar` (SHA-256 `30f1baf6b1a50d14ea7020e89f30d9e3309f4e7cbccab2c01fedaee3a3f716bf`); earlier preserved JARs remain unchanged. No public release.

### Review and stabilization

- **Shared pure-Java navigation model**: moved `ControlPage` and added `ToolCatalog` under `src/main/java/com/gingewe/control/navigation/`. `ToolCatalog` is the single source for the six Tools cards (id, name, short name, category, description, module id, experimental flag); `ControlConfig.KNOWN_TOOLS = ToolCatalog.ids()`; config validation, UI and tests no longer duplicate tool metadata.
- **Complete `/control open` key registration**: command registration now iterates `ControlPage.commandKeys()` from the same alias map used by `fromKey`, so every documented key (including `modhealth`, `performance_lab`, `sound_inspector` and `home`) is registered instead of a hand-maintained subset.
- **Explicit favorite/shortcut toggle results**: `ControlClient.toggleToolFavorite` and `toggleSidebarShortcut` return `ToggleResult` (`ADDED`, `REMOVED`, `LIMIT_REACHED`, `IGNORED`). At the 4-shortcut limit the action is rejected with visible feedback, and the message fits the narrow header: `Shortcut limit: 4 max.` (the previous long message truncated beside search).
- **Contiguous Diagnostics sections**: Change Receipt now renders completely (baseline/diff/settings/support report/note) before the Mod Health card; `receiptDetailsBottom` and `modHealthCardTop` expose the separation. Mod Health stays available below the disabled Change Receipt card when Change Receipt is off.
- **Tools keyboard scrolling**: moving selection with Up/Down scrolls the selected card into the visible body; moving to the first row resets page scroll to 0. Selected card/favorite/pin fields reset when scrolled out of view.
- **Narrow-width polish**: sidebar labels degrade progressively (`Performance Lab` → `Performance` → `Perf`; `Diagnostics` → `Diag`; Overview/Settings compact forms only when needed), so 427x240 shows `Performance` instead of `Perf`. On the Tools page the toolbar hint moves to a second line (toolbar height 34 → 44) instead of disappearing when it cannot fit beside the filter chips.
- **Config migration persistence**: `ConfigStore.LoadResult` now reports `migrated`; `ControlClient.onInitializeClient` immediately saves a migrated config when it was not recovered, so a version-1/2 file is upgraded on disk without waiting for a later settings save. Existing recovery behavior is unchanged.
- **Render-path allocations**: sidebar shortcut list, Tools favorites label and per-card status labels are cached in `refreshCaches()` and invalidated at the existing refresh points; `ModuleRegistry.size()` avoids copying the module list for the Tools status line.

### Retained

- All 0.3.6 navigation/page behavior, 0.3.5 Sound Inspector/mixer, 0.3.4 Performance Lab/Health, config version 3, hotkeys, deep links, Quick Actions and module settings retained. Input Scope remains experimental and off by default; Performance Lab remains opt-in; disabled modules do no background work. No new mixins, dependencies, networking or framebuffers.

### Tests and verification

- Unit tests: **127 total, 0 failures, 0 errors, 0 skipped**. Added `ControlPageTest` (3: primary sidebar/tool grouping, enum/legacy alias mapping, every documented alias registered) and `ToolCatalogTest` (2: stable six-tool catalog/ids/validation shared with config, experimental/module mapping); `ConfigStoreTest` now asserts the `migrated()` flag (recovery false, migration true).
- Clean Fabric Client GameTest: **539 checks passed**, exit 0, **72 screenshots** in local `artifacts/phase4/screenshots/`.
- Compatibility GameTest (Sodium `0.8.15`, Iris `1.10.8`, ImmediatelyFast `1.14.4`, Mod Menu `17.0.1`): **551 checks passed**, exit 0, **74 screenshots** in local `artifacts/phase4/compat-screenshots/`.
- New GameTest checks cover: `/control open` aliases incl. `commandKeys` coverage; pin limit rejection/feedback/persistence cleanup; Tools keyboard selection scrolling, selected card bounds and Up reset; Diagnostics title/subtitle and Change Receipt-before-Mod-Health ordering (`receiptDetailsBottom <= modHealthCardTop`); receipt health controls reachable by scrolling after the reorder; updated layout captures (Diagnostics at 640x360).
- Screenshot review (clean and compat): Tools default/favorited/pinned/favorites-filter/shortcut-limit at 427x240, 640x360/1280x720 layouts, Diagnostics and health screenshots. Narrow review fixes applied: progressive sidebar labels (`Performance` at 427 px), two-line Tools toolbar hint, short pin-limit feedback. Re-verified in both reruns.
- Build: `./gradlew build --console=plain` succeeded; only `build/libs/control-0.4.0-alpha.jar` in `build/libs` (SHA-256 `ef26b5c7e4a32912a480d1482dc28f456076c78f997ce8384f740492b152b387`).
- Docs: updated README, AGENTS, CHANGELOG, HANDOFF, TESTING, ARCHITECTURE, COMPATIBILITY, ROADMAP, BACKLOG, DEVELOPMENT, NAVIGATION, docs index, MOD_HEALTH and PERFORMANCE_LAB for 0.4.0.

### Repository readiness (2026-12-18)

- Added a concise owner testing checklist for OneClient, Polydium/Vulkan and normal Fabric clients in [docs/TESTING.md](docs/TESTING.md); linked from the README and documentation index.
- Pinned the Gradle 9.8.2 distribution SHA-256 (`21bd5da2de49b642904077f38c0efdc7778e92b3ed0889392dca61b97e389607`, from `services.gradle.org`) in `gradle/wrapper/gradle-wrapper.properties`; GitHub Actions remain pinned to full commit SHAs and all build/test dependency versions are fixed.
- Fixed stale documentation: CI unit-test count in `docs/DEVELOPMENT.md` (120 to 127), current-candidate version in `docs/research/README.md` (0.3.5 to 0.4.0), and a local machine hostname removed from `docs/TOOLING.md`.
- Readiness checks: 63 relative Markdown links across 30 Markdown files resolve; tracked-file path/credential scans are clean; the production JAR has all required entries and no `.java` files; the 0.4.0 JAR hash and all archived 0.2.0-0.3.6 JAR hashes match records; the owner's unstaged `.gitignore` and untracked `tools/` files were inspected and left untouched. No release was published.
- Added six verified 0.4.0-alpha UI captures (Overview, Tools, Diagnostics, Pack X-Ray, Sound Inspector, Performance Lab) to [docs/screenshots/](docs/screenshots/README.md) and linked them from the root README. Full local capture sets remain ignored under `artifacts/phase4/`.

### Measured (overhead check, 0.4.0 JAR)

- Method: same isolated Polydium `1.4.43` Vulkan lite production client and external `WorldRenderEvents.END_MAIN` probe as 0.3.4 (NVIDIA GTX 1660 SUPER Vulkan, Java 21, 854x480, FPS limit setting 1500, fixed copied test world, screen closed): 1.2 s warmup + 4.0 s per phase; 3 runs × 7 alternating phases (9 OFF, 6 DEFAULT_IDLE, 6 PERFLAB) + 2 runs × 4 no-Control phases (8 phases). `DEFAULT_IDLE` enables Inspector, Quick Actions, Pack X-Ray, Sound Inspector and Change Receipt (Performance Lab off, Input Scope off); `PERFLAB` adds Performance Lab.
- Results (medians): no Control 5260.8 FPS avg / 0.1901 ms mean / 0.2412 ms p95 / 3151.9 FPS 1% low; all modules off 5169.9 / 0.1934 / 0.2800 / 2688.9; default idle 5348.1 / 0.1870 / 0.2397 / 3251.5; Performance Lab active 5402.7 / 0.1851 / 0.2374 / 3229.9. Avg FPS ranges: no Control 4811.8–5598.1, OFF 4049.5–5644.6, idle 4930.9–5709.6, PerfLab 5000.8–5658.0.
- Differences vs no-Control median avg FPS: all-off −1.73% (+0.0033 ms mean), default idle +1.66% (−0.0031 ms), Performance Lab active +2.70% (−0.0050 ms). All differences are inside the run-to-run spread and low-sample noise (for example an OFF phase reached p99 0.7151 ms and 1% low 1398.4 FPS). **No measurable Control overhead detected in this isolated high-FPS scenario; no speedup is claimed.**

### Not yet verified

- Owner manual pass with `control-0.4.0-alpha.jar` (or archived `0.3.6-alpha`/`0.3.5-alpha`) in OneClient `1.4.45`/Vulkan; isolated production startup with the 0.4.0 JAR; human listening check; interactive VulkanMod UI; other scenes/GPUs/modpacks; long sessions or Control Home open. See `TESTING.md`.

## 0.3.6-alpha — Navigation reorganization: Tools hub, favorites, sidebar shortcuts and Diagnostics (2026-12-17)

Candidate build for owner testing from `0.3.5-alpha` (commit `b1dc1f2`). The `0.3.5-alpha` build directory JAR was overwritten before archiving; a local archive copy rebuilt from commit `b1dc1f2` is at `artifacts/phase5-0.3.5/control-0.3.5-alpha.jar` (SHA-256 `4849681c69dcf5c0dffb5de2f1bd308beabb8fe9bb643438aa3ec1ad3135774b`). Earlier archived JARs remain unchanged. No public release.

### Navigation

- **Minimal primary sidebar**: Overview, Tools, Diagnostics, Performance Lab, Settings and About. Tool pages (`Modules`, `Inspector`, `Quick Actions`, `Pack X-Ray`, `Sound`) stay reachable from Tools, Quick Actions, deep links and optional sidebar shortcuts. Performance Lab remains a top-level entry.
- **Central Tools page** (`ControlPage.TOOLS`): six searchable tool cards (Inspector, Quick Actions, Pack X-Ray, Sound Inspector, Input Scope, Modules) with category/status line, description, icon, star favorite toggle and pin sidebar-shortcut toggle. `All`/`Favorites N` filter chips, `Up`/`Down` selection, `Enter`/click open, and Input Scope opens Modules filtered to Input Scope.
- **Favorites and optional sidebar shortcuts**: `favoriteTools` (max 8) and `sidebarShortcuts` (max 4) persist in `control.json`; pinned tools appear under **SHORTCUTS** in the sidebar. Both lists start empty, so the default sidebar stays minimal.
- **Diagnostics**: `ControlPage.RECEIPT` is now titled **Diagnostics** with subtitle **Change Receipt and Mod Health**. Change Receipt and Mod Health remain on one scrollable page; if Change Receipt is disabled, Mod Health stays available below its disabled card.
- **Preserved routes and actions**: all existing `ControlPage` names, `/control open <page>` routes, `fromKey` aliases (`actions`, `xray`, `packxray`, `perf`, `sounds`, `mixer`), Quick Action ids, hotkeys and module settings remain. Added aliases `diagnostics`, `health`, `mod_health`, `modhealth`, `change_receipt`, `home`, `performance_lab`, `sound_inspector`; added Quick Actions `control.open_tools` and `control.open_diagnostics`.
- **Original UI additions**: code-drawn `TOOLS`, `DIAGNOSTICS`, `STAR` and `PIN` icons; Tools page uses the existing scroll container, wrap cache and native fills/text. No new mixins, dependencies, networking, framebuffers or per-frame allocations.

### Configuration version 3

- `ControlConfig.CURRENT_VERSION = 3` adds `favoriteTools` and `sidebarShortcuts` (empty by default).
- Version-1 configs still enable Sound Inspector and migrate without a recovery message; version-2 configs keep explicit module flags (including `soundInspectorEnabled = false`) and migrate with empty navigation lists.
- Invalid, duplicate or over-limit tool ids are sanitized; repaired files report the standard invalid-config message.

### Tests and verification

- Unit tests: **122 total, 0 failures, 0 errors, 0 skipped**. Added `ConfigStoreTest` coverage for version-2→3 migration, invalid/duplicate/over-limit tool sanitization and null lists.
- Clean Fabric Client GameTest: **524 checks passed**, exit 0, **70 screenshots** in local `artifacts/phase4/screenshots/`.
- Compatibility GameTest (Sodium `0.8.15`, Iris `1.10.8`, ImmediatelyFast `1.14.4`, Mod Menu `17.0.1`): **536 checks passed**, exit 0, **72 screenshots** in local `artifacts/phase4/compat-screenshots/`.
- New GameTest checks cover: Tools page six-card list, search filtering, card click, keyboard selection/Enter, favorite toggle and persistence, pin shortcut toggle and persistence, Favorites filter, sidebar shortcut click, unpin/unfavorite cleanup, Diagnostics title/subtitle grouping, deep-link aliases, Quick Action entries, primary-page arrow cycling, module toggles and on-disk navigation-list parity.
- Screenshot review: Tools default/favorited/pinned/favorites-filter at 427x240, Tools at 640x360, 854x480 and 1280x720, Diagnostics, and compat pinned-shortcut view. Shortened the Tools subtitle and status labels after narrow-width review.
- `./gradlew build --console=plain` succeeded; only `build/libs/control-0.3.6-alpha.jar` in `build/libs` (SHA-256 `30f1baf6b1a50d14ea7020e89f30d9e3309f4e7cbccab2c01fedaee3a3f716bf`).
- Docs: added `docs/NAVIGATION.md`; updated README, AGENTS, HANDOFF, TESTING, ARCHITECTURE, COMPATIBILITY, ROADMAP, BACKLOG, DEVELOPMENT and docs index.

## 0.3.5-alpha — Sound Inspector, vanilla channel mixer and next-capability research (2026-12-17)

Candidate build for owner testing from `0.3.4-alpha` (commit `9b65da3`). The `0.3.4-alpha` build directory JAR was superseded before archiving; a local archive copy rebuilt from commit `9b65da3` is at `artifacts/phase5-0.3.4/control-0.3.4-alpha.jar` (SHA-256 `71cf71ca1a56a225344b933a9b9ee34e45659abd0f2b001fb3879be37ff1b99f`). Earlier archived JARs remain unchanged. No public release.

### Research and selection

- Added `docs/research/2026-12-17-next-capabilities.md` comparing Sound Inspector/Mixer, deeper Inspector, resource diagnostics and configuration tools against existing mods (Enhanced Sound Control, Sound Sculptor, Sound Control, BetterSoundMixer, SoundTweaks, Controllable Sounds, SoundPlus+, GUI Inspector/ConfigGuard-style tools). Per-sound volume/mute/frequency/profiles are crowded; the selected gap is explaining `sounds.json` layers, replaces/appends, winning/missing files and subtitles across the active pack stack, plus a compact vanilla-category mixer and preview.
- Added `docs/SOUND_INSPECTOR.md` with verified 1.21.11 APIs, resolution semantics, bounds, verification and limits. Updated `docs/research/README.md` and documentation indexes.

### Added (Sound Inspector)

- **Pure sound resolver** `com.gingewe.control.sound.SoundResolver`: merges all `assets/<namespace>/sounds.json` layers low-to-high priority, appends variants, honors `replace: true` (resets variants/subtitle and records `replacedEarlier`), resolves unqualified sound names in the `minecraft` namespace to `<ns>:sounds/<path>.ogg`, labels `type: "event"` references, records subtitles and notes for malformed JSON/entries/invalid values/missing arrays/truncation. Bounds: 16 layers, 24 variants, 32 notes. Includes case-insensitive AND-token `filter` and `qualify`.
- **Pure mixer math** `com.gingewe.control.sound.SoundMixer`: 5% steps (`STEP = 0.05`), 0–1 clamping, percentage text, and vanilla effective-volume math (non-master channels multiply by Master).
- **Client service** `SoundInspectorService`: sorted union of `SoundManager.getAvailableSounds()` and `BuiltInRegistries.SOUND_EVENT` ids, 64-entry report cache cleared on resource reload (`clearCache()`/`cacheGeneration()`), shared `PackXrayService.packLabels(client)` labels, up to 1 MB per JSON layer, winning/shadowed `sounds.json` and `.ogg` candidates, missing-file notes, selected-event preview via `SoundEvent.createVariableRangeEvent` + `SimpleSoundInstance.forUI(event, 1.0F, 1.0F)` and `SoundManager.play` result reporting, channel volume get/set through vanilla `OptionInstance.set`, `options.save()`, `SoundManager.refreshCategoryVolume`, translated channel labels with English fallback, English short labels for narrow cells, and subtitle translation lookup.
- **New module and page**: 7th module `sound_inspector` — **Sound Inspector** (default enabled, not experimental), 10th page `SOUND` (“Sound”, subtitle “Events, packs and mixer”) after Pack X-Ray, `sounds`/`mixer` `fromKey` aliases, code-drawn `UiDraw.Icon.SOUND` icon, Quick Action `control.open_sound` (“Open Sound Inspector”).
- **Sound page UI**: mixer card (11 vanilla channels; two columns at content width >= 250 px, one column below; full translated labels when they fit, short English labels in narrow cells; 17×13 `-`/`+` buttons in 5% steps; percentage text; effective-level bars; `Sound settings` button opening the vanilla `SoundOptionsScreen`; note explaining channel vs effective volume), searchable event list (6 visible rows, wheel and scrollbar, Up/Down/Enter, default `minecraft:ui.button.click` scrolled into view), selected-event detail card (Event, Registry state, Subtitle translated plus key, winning `sounds.json` pack and layers/shadowed packs, preview status, notes, up to 8 variants with resource path or event reference, source pack, volume/pitch/weight/attenuation/stream/preload, winner/shadowed/missing-file state), honest note that playback category is chosen by game code or `/playsound` and preview uses UI + Master, disabled state with direct enable button, and resource-reload reset. All inspection is on demand; no new mixins, dependencies, framebuffers or gameplay render work.
- **Configuration version 2**: `CURRENT_VERSION = 2`, new `soundInspectorEnabled = true`; version-1 configs migrate to version 2 with Sound Inspector enabled and no recovery message; explicit `false` in version-2 configs is preserved. Added `ConfigStoreTest` cases for both.

### Tests and verification

- Unit tests: **120 total, 0 failures, 0 errors, 0 skipped**. Added `SoundResolverTest` (10 tests: variants/defaults, namespace defaulting, appending layers, replace reset, event references, malformed entries/layers with notes, missing/empty/unreadable cases, bounds, token filter, qualification/invalid ids), `SoundMixerTest` (4 tests: stepping/clamping, percentages, effective-volume math, non-finite inputs) and 2 `ConfigStoreTest` migration tests.
- GameTest fixture extension: `control-test-override` now also writes `assets/control_test/sounds.json` (`test.sound`: subtitle, sample with volume 0.5 / pitch 1.25 / weight 2 / stream / attenuation 8, unqualified `dig/stone1`, event reference `minecraft:block.stone.break`), declaration-only `assets/control_test/sounds/test/sample.ogg`, and `assets/minecraft/sounds.json` with `replace: true` for `block.stone.break` using one sample variant. Clean GameTest: **479 checks passed**, exit 0, **61 screenshots**; compat GameTest (Sodium `0.8.15`, Iris `1.10.8`, ImmediatelyFast `1.14.4`, Mod Menu `17.0.1`): **491 checks passed**, exit 0, **63 screenshots**.
- New GameTest checks cover: default Sound Inspector config; module list count 7 and search `insp` matching Inspector and Sound Inspector; SOUND page event list/default selection and 11 mixer rows; stone break resolution (registered, subtitle key, 4 variants, vanilla file and `sounds.json` winners); preview via keyboard Enter; Master minus/plus updates value, saves `options.txt` and restores; unknown-event preview rejection; override event in list and real `SoundManager`, 3 variants with declared fields/namespaces/event reference and override pack winners; replaced stone break definition (1 variant, replace layer/note, shadowed vanilla candidates); override UI search; pack removal restores 4 vanilla variants and removes the custom event; resource reload invalidates `SoundInspectorService.cacheGeneration()`; on-disk config includes `soundInspectorEnabled`. Layout captures include SOUND. Reviewed screenshots: `17-home-sound.png`, `17b-home-sound-detail.png`, `17c-home-sound-override.png`, `layout-1280x720-auto-sound.png`, `layout-640x360-auto-sound.png` in both clean and compat runs; fixed narrow-cell `...` buttons and truncated channel labels before final verification.
- `./gradlew build --console=plain` succeeded; only `build/libs/control-0.3.5-alpha.jar` in `build/libs` (SHA-256 `47d821498908abdd952d0e6b74ed9c0ab9fa4b756e1941dc46f3836811abbd49`).

### Not yet verified

- Owner manual pass with `control-0.3.5-alpha.jar` (or the archived rebuilt `0.3.4-alpha` JAR) in the personal OneClient `1.4.45`/Vulkan install; human listening check for preview and channel steps; non-English channel/subtitle labels; interactive VulkanMod UI; existing manual items from 0.3.4 remain open.

## 0.3.4-alpha — Time-based live FPS, honest measurement windows, Minecraft Now card, Polydium diagnostics, graph ms axis, expandable health findings, audit fixes and overhead A/B measurements (2026-12-17)

Candidate build for owner testing from `0.3.3-alpha` (commit `16293a1`). The verified `0.3.3-alpha` JAR is preserved locally at `artifacts/phase5-0.3.3/control-0.3.3-alpha.jar` (SHA-256 `9bd546d6fe1bc880d0d4328d2c6e2edf0fc3f45d5d3754c34abcb568dd27db40`); earlier candidate JARs remain preserved. No public release.

### Owner manual testing (2026-12-17, personal OneClient `1.4.45` + Polydium + Vulkan)

- Control `0.3.3-alpha` passed owner testing for **Mod Health, Pack X-Ray, Change Receipt, benchmark recording, A/B comparison and diagnostic export**.
- Owner Mod Health result on the real personal install: **145 JARs installed, 405 loaded mods, 0 errors, 0 warnings, 3 informational resource overlaps**.
- The owner's personal OneClient installation was not touched by automated runs in this work.

### Improved (Performance Lab)

- **Time-based live FPS statistics**: new pure-Java `TimedSampleWindow` (10 s window, bounded at 8192 samples) replaces the fixed 600-frame live frame ring. The old ring covered only ~0.3 s at 2000 FPS; the new window keeps ~10 s of samples at low/moderate FPS and ~1.6 s at ~5000 FPS while staying bounded (`PerformanceLabService.LIVE_MAX_SAMPLES = TimedSampleWindow.MAX_SAMPLES`, `LIVE_WINDOW_SECONDS = 10.0`). `FrameStats.from(TimedSampleWindow)` computes the live cards from the recent window. Tick timing keeps its 200-tick ring; the graph keeps the bounded 15 s `FrameHistory` (60 × 250 ms worst-frame buckets).
- **Minecraft Now card, honest measurement windows and live Overview**: five cards — `AVERAGE FPS` (subtext shows the actual measured window from `FrameStats.windowSeconds()`: `last 10 s`, `last 5.9 s`, `last 0.54 s`, or `no samples yet`), `MINECRAFT NOW` (`Minecraft.getFps()` live reading, subtext `1 s counter`), `1% LOW` (`p99 in window`), `5% LOW` (`p95 in window`), `JVM MEMORY` — with responsive 5/3/2-column packing. Measurement notes explain the 10 s / 8192-sample cap and that Minecraft's 1 s counter continues counting UI frames while Control pauses its sampler on screens. The Overview performance card shows `avg, last X s` (or `recording avg`) and refreshes while open. Average FPS is measured by Control; Minecraft Now is shown separately.
- **Frame-time graph millisecond axis**: y-axis labels (`0 ms`, mid, top) scale with the worst frame (minimum 33.333 ms) and reserve label width inside the graph card; the top/mid labels are exposed for automated checks.
- **Responsive comparison table**: keeps the four-column table (`Metric`/`A`/`B`/`Delta`) when the content width is at least 300 px and switches to stacked two-line `A`/`B`/`Delta` rows below 300 px (for example 854×480 at GUI scale 2). Additions/methods: `perfComparisonStacked`, `perfComparisonTop`, `perfComparisonH`.
- **Polydium in diagnostics**: moved the optimization mod list to pure-Java `OptimizationModCatalog` and added `polydium` → `Polydium`; `EnvironmentInfo.optimizationMods()` uses the catalog. Unit tested.
- **Mod Health expanded findings**: truncated issue lists show `Show all N` / `Show less`; expanded findings wrap up to 12 lines each and can be scrolled, and expansion resets when a new report arrives. The card also shows scanner notes (up to four wrapped lines, with a marker when more notes are in the copied report), including truncation and nested-jar notes.

### Fixed (confirmed defects from module audit)

- **Comparison display consistency**: `BenchmarkComparison` now computes delta, sign, color state and `changed()` from display-rounded values, so a row can no longer show `0.0` with a changed color; zero deltas render unsigned. GameTest verifies the four-column and stacked rows agree after display rounding.
- **Explicit no-baseline Change Receipt**: without a saved baseline, `ReceiptDiff` emits an explicit report (`Baseline saved: none`, no mod/setting diff sections), `ChangeReceiptService` returns an empty diff, the support report states that no baseline is saved yet, and the copy action gives honest no-baseline feedback. UI info/no-baseline cards use dynamic heights.
- **Input Scope stale cached key**: removed the cached key snapshot in `ControlClient`; the screen key handler now parses the current saved binding, so rebinding Input Scope to `K` while an inventory screen is open arms from `K` immediately. GameTest verifies rebind, config sync and restore to `I`.
- **Mod Health torn reads and bounds**: `ModHealthService` exposes an immutable atomic `ReportSnapshot` so report/version cannot be read out of sync; pre-caps were removed so scanner truncation notes reach the UI, and provided-alias truncation is reported. Expansion resets on new report/version or scan start, and dynamic heights keep the description and notes visible.
- **Pack X-Ray model resolution**: relative texture references resolve against the declaring model's namespace, and a parent cycle that reaches the depth boundary reports a cycle note instead of a depth-limit note.
- **SessionStore newest sessions**: loading more than 12 saved sessions keeps the newest 12 instead of the oldest 12.
- **Layout clipping**: dynamic heights/wrapping added for Mod Health notes, graph notes, benchmark controls/status, measurement notes and limits, disabled pages, recovery/no-baseline/non-causal Receipt notes, diagnostic notes and Pack X-Ray info/empty-texture cards; Overview performance card updates live.

### Added (test follow-ups)

- **Pack X-Ray non-PNG fixture**: the custom override test pack now includes `control_test:bad_fixture` with a non-PNG `.png` texture; GameTest checks its winning texture candidate resolves, `PackXrayTextureCache.preview` rejects it with `Texture preview requires a PNG file.` before decode, cache size stays unchanged, and a second call reports the same error without evicting cached previews.
- **Performance Lab duplicate-start guard**: recording/sampling state moved to pure-Java `SessionGuard` used by `PerformanceLabService`; `SessionGuardTest` (4 tests) verifies start is rejected while inactive or already recording without clearing the active recording, stop allows a new start, and deactivation clears recording state.

### Measured (Control overhead A/B/A, isolated production client)

- Method: isolated Polydium `1.4.43` Vulkan lite client (Sodium `0.8.15`, Iris `1.10.8`, OneConfig `1.12.0`, AsyncLogger `2.2.3`, fabric-language-kotlin `1.14.4`, Polycompose `3.2.1`, Fabric API, Control `0.3.4` code; NVIDIA GTX 1660 SUPER Vulkan, Java 21, 854×480, FPS limit setting 1500 effectively uncapped, fixed copied test world, screen closed). An external probe measured raw frame intervals via `WorldRenderEvents.END_MAIN` (not Control's own numbers): 1.2 s warmup + 4.0 s measure per phase, states `OFF` (all Control modules disabled), `DEFAULT_IDLE` (Inspector/Quick Actions/Pack X-Ray/Change Receipt enabled, Performance Lab off), `PERFLAB` (same + Performance Lab active), plus separate no-Control baseline runs. 3 runs × 7 phases A/B/C/A/B/C/A (9 OFF, 6 DEFAULT_IDLE, 6 PERFLAB phases) and 2 runs × 4 no-Control phases (8 phases).
- Results (medians, phase range in parentheses): no-Control baseline **4755.6 FPS** avg (4493.3–4970.8), 0.2105 ms mean frame (0.2012–0.2226), 0.3147 ms p95, 2275.5 FPS 1% low; all modules off **4648.5 FPS** (4236.1–4918.8), 0.2151 ms (0.2033–0.2361), 0.3222 ms p95, 2209.0 FPS 1% low; default idle **4798.8 FPS** (4236.4–5043.3), 0.2085 ms (0.1983–0.2360), 0.3165 ms p95, 2233.1 FPS 1% low; Performance Lab active **4701.8 FPS** (4625.4–5056.8), 0.2127 ms (0.1978–0.2162), 0.3124 ms p95, 2208.7 FPS 1% low.
- Difference vs no-Control baseline: all-off −2.25% median avg FPS (+0.0046 ms mean), default idle +0.91% (−0.0020 ms), Performance Lab active −1.13% (+0.0023 ms); Performance Lab vs all-off +1.14% (−0.0024 ms). Every difference is inside the run-to-run phase spread (for example all-off FPS range spanned ~15% and mean frame time 0.2033–0.2361 ms). **No measurable Control overhead was detected in this isolated high-FPS scenario.** This does not cover other GPUs/stacks, long gameplay, Control Home open or the owner's personal `1.4.45` install.

### Verified

- `./gradlew build --console=plain`: success; **104 unit tests, 0 failures, 0 errors, 0 skipped** (`build/test-results/test/TEST-*.xml`). Added 6 audit tests plus 4 `SessionGuardTest` tests beyond the earlier 0.3.4 candidate: `PerformanceStatsTest` comparison display-rounding consistency and newest-12 load, `ReceiptDiffTest` no-baseline report, `ModelResolverTest` declaring-namespace relative texture and depth-boundary cycle, `ModHealthScannerTest` snapshot truncation notes/flags, and `SessionGuardTest` duplicate-start guard; `TimedSampleWindowTest` also asserts the capped high-FPS actual window duration. Only `build/libs/control-0.3.4-alpha.jar` in `build/libs` (SHA-256 `0f101f985e41e2bfdadb0255babcf2c2a8b4cddc34d4b794da5cadeb4a7873e9`).
- Clean Fabric Client GameTest: **429 checks passed**, exit 0, 56 screenshots in local `artifacts/phase4/screenshots/`; compatibility GameTest: **441 checks passed**, exit 0, 58 screenshots in local `artifacts/phase4/compat-screenshots/`. New checks cover honest Performance card labels from `windowSeconds()`, comparison display-rounding agreement, explicit no-baseline report/copy, nested-jar health scan notes, expanded-findings reset on a new report, Input Scope rebind while an inventory screen is open, Pack X-Ray non-PNG fixture rejection and no error-cache pollution, plus the earlier five-card, ms graph label, wide/narrow comparison, mouse-wheel/clamping, scrollbar and Mod Health expand/collapse checks.
- Reviewed screenshots: `11-home-performance.png` (`AVERAGE FPS 119.6` / `last 5.9 s`, `MINECRAFT NOW 120 fps` / `1 s counter`, lows `p99 in window` / `p95 in window`), `11h-home-performance-graph-axis.png` (`AVERAGE FPS 120.0` / `last 0.54 s` and `33 ms`/`17 ms`/`0 ms` axis), `11f-home-performance-comparison-wide.png` (wrapped notes and four-column table with gray `0.0 /min`), `11g-home-performance-comparison-narrow.png` (stacked rows at 854×480 scale 2), `12d-home-receipt-health.png`, `12d-home-receipt-health-expanded.png`, `12d-home-receipt-health-expanded-lower.png` (nested-jar scan note under wrapped findings) and `12e-home-receipt-narrow-bottom.png` (complete non-causal footer note and narrow receipt scroll).
- Owner manual pass on `0.3.3-alpha` (recorded above) plus isolated A/B/A overhead runs and FPS parity GameTest (clean 30 vs 29.96, uncapped 2144 vs 1960.93 with 4986 samples; compat 30 vs 29.98, uncapped 1587 vs 1525.07 with 3878 samples) passed.

### Not yet verified

- Owner manual pass with `control-0.3.4-alpha.jar` on the personal OneClient (the owner pass above was for `0.3.3-alpha`).
- Interactive VulkanMod UI/gameplay rendering; exact FPS parity at 1500 unlimited; overhead in other scenes/GPUs/modpacks or with Control Home open; long-session memory/GC behavior; live Hotwire rebind/voice overlay; manual Input Scope decision. No FPS improvement is claimed.

## 0.3.3-alpha — Mod Health false-positive fixes, high-FPS graph and UI polish (2026-12-17)

Candidate build for owner testing from `0.3.2-alpha` (commit `805b912`). The verified `0.3.2-alpha` JAR is preserved locally at `artifacts/phase5-0.3.2/control-0.3.2-alpha.jar` (SHA-256 `b913bb1ceb65e120c501ed137089a79271b1b7af14214c20c405fb0263cc8a7f`); `0.3.1-alpha` and `0.3.0-alpha` remain preserved. No public release.

### Fixed (Mod Health false positives)

- **Loader-resolved dependency truth**: `ModHealthService` now builds a sanitized `ModHealthSnapshot` from `FabricLoader.getAllMods()` (nested jar mods, `provides` aliases, built-in modules and Loader-evaluated `ModDependency.matches` version predicates). The pure-Java `ModHealthScanner` still reads top-level `mods/*.jar` metadata and ZIP entries for file checks. This removes false missing-dependency, version-mismatch and conflict findings in real modpacks.
- **Installed vs active**: installed JARs and actively loaded mods are counted separately (`jarsScanned` vs `activeMods`, plus `nestedMods`/`builtinMods`). Installed JARs not loaded in this session get an INFO note and are not dependency-verified; they are not reported as confirmed failures.
- **Breaks vs conflicts**: matching `breaks` is an ERROR with reciprocal dedup (`Mutual declared break`); matching `conflicts` is an INFO soft note (`Mutual declared conflict`, Fabric Loader does not block loading); non-matching ranges produce no issue.
- **Resource overlaps**: now INFO (`usually harmless`, resolved by mod order). Malformed archives including `ZipError` are handled as bounded errors. Added scan bounds for resolved mods (4096), dependencies per mod (128), dependency checks (20,000), provides per mod (64) and mixin checks (32).
- **Async scan**: scan runs on a single daemon worker (`Control-ModHealth`); the latest result survives page switches and screen reopen until the client stops.
- **Real OneClient verification**: isolated full OneClient set with Control `0.3.3-alpha` + temporary probe reported **149 JARs installed, 407 mods loaded, 0 errors, 0 warnings**, 2 INFO resource overlaps (`respackopts`/`modmenu`, `shieldstatus`/`shieldfixes`); full OneClient startup `STARTUP_OK`; Vulkan confirmed on NVIDIA GTX 1660 SUPER. Personal OneClient installation untouched.

### Improved (Performance Lab)

- **High-FPS graph**: new bounded time-based `FrameHistory` (60 buckets × 250 ms = 15 s, worst frame per bucket) keeps spikes visible at very high FPS; graph label is `Last 15 s`. Live cards remain the 600-frame / 200-tick rings.
- **FPS parity**: GameTest compares `PerformanceLabService.frameStats().avgFps()` with `Minecraft.getFps()` after `resetWindow()` at FPS limit 30 and 260; both pass in clean and compat runs. Isolated Polydium `1.4.43` Vulkan lite run: capped 30 → Minecraft 30, Control 30.07; uncapped 260 → Minecraft 260, Control 260.0004; uncapped 1500 → Minecraft 5346, Control 5058.57 after settling (short-window variance; mid-run 4047 vs 4785). Full OneClient set run2: capped 30 → 30 vs 30.31; uncapped 260 → 260 vs 258.07; uncapped 1500 → 1941 vs 2804.95 (not settled).
- **Comparison and UI polish**: comparison card shows `A: <label> B: <label>`, `Metric`/`A`/`B`/`Delta` headers, compact metric names (`Avg FPS`, `1% low FPS`, `5% low FPS`, `Mean frame`, `95th pct`, `Spike rate`, `Avg tick`), dynamic widths that subtract `maxBefore`, shorter non-causal footnote and fixed height padding. Mod Health summary wraps up to 2 lines. A/B buttons are 18×16 with a 6 px gap. Removed duplicate JVM text and the old graph window label.

### Verified

- `./gradlew build --console=plain`: success; **89 unit tests, 0 failures, 0 errors, 0 skipped** (`build/test-results/test/TEST-*.xml`); only `build/libs/control-0.3.3-alpha.jar` in `build/libs` (SHA-256 `9bd546d6fe1bc880d0d4328d2c6e2edf0fc3f45d5d3754c34abcb568dd27db40`).
- Clean Fabric Client GameTest: **384 checks passed**, exit 0, 50 screenshots in local `artifacts/phase4/screenshots/`; compatibility GameTest (Sodium `0.8.15`, Iris `1.10.8`, ImmediatelyFast `1.14.4`, Mod Menu `17.0.1`): **396 checks passed**, exit 0, 52 screenshots in local `artifacts/phase4/compat-screenshots/`. Reviewed `11a-home-performance-comparison.png`, `12d-home-receipt-health.png`, `11-home-performance.png`, `11b-home-performance-sessions.png`.
- Hygiene scan of intended files found no local absolute paths or credential patterns; `git diff --check` clean except the pre-existing `.gitignore` blank-line warning.

### Not yet verified

- Owner manual pass with `control-0.3.3-alpha.jar` in personal OneClient `1.4.45`/Vulkan (completed 2026-12-17 — see 0.3.4-alpha above); exact FPS parity at 1500 unlimited (short-window variance measured); interactive VulkanMod UI/gameplay rendering; real gameplay benchmark sessions/noise floor; live Hotwire rebind; external voice overlay; manual Input Scope decision. No FPS improvement is claimed.

## 0.3.2-alpha — Read-only mod folder health and final audit fixes (2026-12-16)

Candidate build for owner testing from `0.3.1-alpha` (commit `2d539b0`). The verified `0.3.1-alpha` JAR is preserved locally at `artifacts/phase5-0.3.1/control-0.3.1-alpha.jar` (SHA-256 `0f217b6f017427c5f2115f9b217d62b8e32d8fc6d408dd475ad884dd02e417b2`); `0.3.0-alpha` remains at `artifacts/phase4-0.3.0/control-0.3.0-alpha.jar` (SHA-256 `575391b10bd22e50d0d41f3e78b0c5b5b2f2513fc2689a9bf7f47d3cd2c0d476`). No public release.

### Added (read-only mod folder health)

- **Mod folder health** card inside the existing **Change Receipt** page (no new sidebar page or module): on-demand, read-only scan of local `mods/` JAR metadata. Checks unreadable/non-ZIP JARs, missing/malformed/oversized/id-less `fabric.mod.json`, missing version, duplicate mod IDs, missing required dependencies (built-ins `minecraft`/`java`/`fabricloader` ignored; `provides` satisfies), declared `breaks`/`conflicts` against present mods, server-only mods in the client folder, missing declared mixin configs/access wideners, duplicate `assets/`/`data/` resource paths between JARs, and notes nested jars without scanning them. Version ranges are not evaluated; findings are structural hints, not crash diagnoses.
- Pure Java `com.gingewe.control.health` (`ModHealthIssue`, `ModHealthReport`, `ModHealthScanner`) and client `ModHealthService`; bounded scan (512 JARs, 256 KB metadata, 20,000 entries/JAR, 50,000 resource paths, 200 issues, 40 resource-overlap issues). Sanitized plain-text report contains no absolute paths or private data; **Scan mods folder** and **Copy health report** buttons; summary plus up to six issue lines in the UI.
- `docs/MOD_HEALTH.md` documents checks, limits, bounds, privacy and verification.

### Fixed (final audit)

- **Baseline recovery bound**: `BaselineStore.reject` now skips the `.corrupt` copy when the original file exceeds 1 MB (same defect already fixed in `ConfigStore`), with regression `ReceiptDiffTest.veryLargeBaselineSkipsUnboundedBackupCopy`.
- **Pack X-Ray JSON read bound**: `PackXrayService.readJson` now caps reads at 1 MB instead of unbounded `JsonParser.parseReader`.
- **Gear icon mask**: `UiDraw.Icon.GEAR` now draws a proper ring with a transparent center instead of a no-op transparent fill over a solid square.
- **Wrapped text allocation**: `UiDraw.wrapParagraph` measures words incrementally instead of building a candidate string per word.
- **Control page lookup**: `ControlPage.fromKey` no longer checks aliases inside the enum loop and removes a stray space; Change Receipt subtitle now mentions folder health.
- **Control Home cleanup**: `drawHeader` reads reduced motion once; removed a redundant ternary in Overview search results; health summary uses singular/plural wording.

### Verified

- `./gradlew build --console=plain`: success; **83 unit tests, 0 failures, 0 errors, 0 skipped** (`build/test-results/test/TEST-*.xml`); only `build/libs/control-0.3.2-alpha.jar` in `build/libs` (SHA-256 `b913bb1ceb65e120c501ed137089a79271b1b7af14214c20c405fb0263cc8a7f`).
- Clean Fabric Client GameTest: **377 checks passed**, exit 0, **50 screenshots** in local `artifacts/phase4/screenshots/`; reviewed `12d-home-receipt-health.png` (health card, summary and issue lines visible after partial scroll).
- Compatibility Client GameTest (Sodium `0.8.15+mc1.21.11`, Iris `1.10.8+mc1.21.11`, ImmediatelyFast `1.14.4+1.21.11`, Mod Menu `17.0.1`): **389 checks passed**, exit 0, **52 screenshots** in local `artifacts/phase4/compat-screenshots/`.
- Isolated production startup with `control-0.3.2-alpha.jar`: clean Fabric API 49 mods `STARTUP_OK`; VulkanMod `0.6.8+1.21.11` 63 mods `STARTUP_OK`; full OneClient `v2.0.682` set 408 mods `STARTUP_OK`; no Control mixin errors. Interactive VulkanMod UI remains unverified.
- GitHub Actions `build` workflow on `2d539b0` (`dev`): run `49804001006`, success; run `49927636156` for `3b81f9a` (`dev`), success. Dependabot PRs #1–#4 remain open for owner decision; Dependabot alerts are disabled for the repository (owner must enable in GitHub settings). The Dependabot Gradle update job failed with a generic annotation after opening PRs #2–#4; the exact failing dependency is not visible in the available logs.

### Not yet verified

- Owner manual pass with `control-0.3.2-alpha.jar` in personal OneClient; interactive VulkanMod UI/gameplay rendering; real gameplay benchmark sessions/noise floor; live Hotwire rebind; external voice overlay; manual Input Scope decision. No FPS improvement is claimed.

## 0.3.1-alpha — Branding, focused audit, VulkanMod startup and tooling (2026-12-16)

Candidate build for owner testing from `0.3.0-alpha` (commit `ada72eb`). The verified `0.3.0-alpha` JAR is preserved locally at `artifacts/phase4-0.3.0/control-0.3.0-alpha.jar` (SHA-256 `575391b10bd22e50d0d41f3e78b0c5b5b2f2513fc2689a9bf7f47d3cd2c0d476`). No public release.

### Added (branding)

- Original **Core Cube** logo: isometric voxel cube with inset dark core and power glyph. Replaces the Windows-like four-square mark; no Windows, PowerToys, Minecraft or other proprietary logo/texture was copied.
- Three original concepts in `docs/branding/concepts/`: **A. Core Cube** (selected), **B. Power Prism** (cube + lightning bolt) and **C. Mech Block** (front-facing beveled technical block), each as SVG and 32/128/512 PNG exports plus icon variants. Selected production assets: `docs/branding/control-logo.svg`, `control-logo-{64,128,256,512}.png`, `control-logo-lockup.svg`, `control-icon-128.png`.
- Mod icon `src/main/resources/assets/control/icon.png` (128×128 opaque graphite tile), declared as `"icon": "assets/control/icon.png"` in `fabric.mod.json`.
- In-game brand mark: `UiDraw.brand(...)` with a 16×16 `BRAND_MASK` and `UiDraw.shade(...)`, tinted by the active accent; used in the sidebar brand box and About hero. `Icon.OVERVIEW` changed from four equal squares to a three-panel dashboard layout.
- `docs/BRANDING.md` documents concepts, selection rationale, assets and implementation. A Freebuff design board with the three concepts and selected usage was created; Figma was not connected in this environment.

### Fixed (focused audit)

- **Pack X-Ray preview hardening**: `PackXrayTextureCache` now requires a valid PNG signature/IHDR before decode (`Texture preview requires a PNG file.`) and caches only successful previews, so malformed non-PNG files cannot allocate before rejection and failed previews cannot evict usable ones.
- **Config recovery bound**: `ConfigStore` skips copying a `.corrupt` backup when the original file exceeds 1 MB (`Backup skipped because the file exceeds 1 MB.`), preventing an unbounded local copy; regression test `ConfigStoreTest.veryLargeConfigSkipsUnboundedBackupCopy`.
- **Performance Lab session guard**: `PerformanceLabService.startSession` returns false when a recording is already active instead of silently clearing it.
- **Render-path allocations**: Control Home performance page uses static labels/nav arrays, cached tick line and card values; Overview uses static `PAGES` and switch-selected values; wrapped-text cache uses nested text/width keys without per-lookup composite strings. These affect only the open Control Home screen, not gameplay HUD or frame sampling.
- **VulkanMod compatibility notes**: `EnvironmentCompatibility` now distinguishes verified isolated startup with VulkanMod `0.6.8+1.21.11` from unverified interactive UI rendering. VulkanMod + Polydium reports that Polydium declares a conflict with VulkanMod and that startup with the pair failed in an isolated harness (see Verified).

### Changed (CI, dependencies and repository hygiene)

- `.github/workflows/build.yml`: all actions pinned to full commit SHAs with version comments (`actions/checkout` v6, `gradle/actions/wrapper-validation` v6, `actions/setup-java` v5, `actions/upload-artifact` v7); `persist-credentials: false`; packaging check also requires `assets/control/icon.png`; new repository-hygiene step scans tracked files for local user paths and credential patterns.
- Added `.github/dependabot.yml` for weekly GitHub Actions and Gradle updates.
- `ProductionJarPackagingTest` now checks the mod icon entry and that `build/libs` contains exactly one JAR.
- Added `docs/AUDIT_2026-12-16.md`, `docs/TOOLING.md` and `docs/research/2026-12-16-competitive-and-vulkan.md`; updated documentation index and cross-links.

### Verified

- `./gradlew build --console=plain`: success; **76 unit tests, 0 failures, 0 errors, 0 skipped** (`build/test-results/test/TEST-*.xml`); only `build/libs/control-0.3.1-alpha.jar` in `build/libs` (SHA-256 `0f217b6f017427c5f2115f9b217d62b8e32d8fc6d408dd475ad884dd02e417b2`).
- Clean Fabric Client GameTest: **368 checks passed**, exit 0, **49 screenshots** in local `artifacts/phase4/screenshots/`; reviewed sidebar/About brand mark screenshots.
- Compatibility Client GameTest (Sodium `0.8.15+mc1.21.11`, Iris `1.10.8+mc1.21.11`, ImmediatelyFast `1.14.4+1.21.11`, Mod Menu `17.0.1`): **380 checks passed**, exit 0, **51 screenshots** in local `artifacts/phase4/compat-screenshots/`.
- Isolated production startup with `control-0.3.1-alpha.jar`:
  - Clean Fabric API: 49 loaded mods, `STARTUP_OK` at `Sound engine started`.
  - VulkanMod `0.6.8+1.21.11` (SHA-512 verified from Modrinth) + Fabric API: 63 loaded mods including `control 0.3.1-alpha` and `vulkanmod 0.6.8+1.21.11`, `STARTUP_OK` at `Sound engine started`; no Control mixin errors. Startup/mixin application only; interactive VulkanMod UI rendering remains unverified.
  - Full OneClient `v2.0.682` 1.21.11 mod set: 408 loaded mods including `control 0.3.1-alpha`, Hotwire `0.9.8.1-beta.2`, OneConfig `1.12.0`, Polydium `1.4.43`, AsyncLogger `2.2.3`, Sodium `0.8.15`, Iris `1.10.8`; `STARTUP_OK` at `Sound engine started`; no Control mixin errors.
  - VulkanMod + Polydium `1.4.43` (with OneConfig `1.12.0`, fabric-language-kotlin `1.14.4`, Polycompose `3.2.1`, AsyncLogger `2.2.3`): **failed**. Fabric Loader warned that Polydium conflicts with any version of VulkanMod; startup then crashed inside VulkanMod's device enumeration (`OutOfMemoryError: Out of stack space` at `Device.getUnsupportedExtensions`). This is a third-party incompatibility, not a Control mixin failure. OneConfig also downloaded sound assets from GitHub during the isolated run (third-party behavior; Control adds no networking).
- Logs are local under `artifacts/phase5/` (`prod-031-*.out`, `gametest-*-final.out`); 0.3.0 VulkanMod startup log is `artifacts/phase5/vulkan-030.out`.

### Not yet verified

- Interactive VulkanMod UI/gameplay rendering (Control Home, Pack X-Ray previews, Performance Lab) — startup only was verified. VulkanMod + Polydium is not a supported combination (Polydium declares a conflict).
- Owner manual pass in personal OneClient with Vulkan/Polydium; real gameplay benchmark sessions/noise floor; live Hotwire rebind; external voice overlay; normal-client mouse/fullscreen pass.
- Figma design workflow (Figma not connected); Serena Java language server inactive (no symbol-level Serena use).

## 0.3.0-alpha — Owner feedback fixes, graphite redesign and verification (2026-12-16)

### Fixed

- **Pack X-Ray solid-color previews**: on Minecraft 1.21.11 `GuiGraphics.blit(Identifier, x1, y1, x2, y2, u0, u1, v0, v1)` takes the four floats as `(u0, u1, v0, v1)`; the old call passed `(0, 0, 1, 1)`, a zero-width U range, so every preview drew a solid color despite correct resource resolution and texture registration. New `UiDraw.preview` passes `(0.0F, 1.0F, 0.0F, 1.0F)`. Verified with a generated 16×16 four-color override texture by sampling rendered screenshot quadrant pixels (red/green/blue/yellow plus four distinct colors) after scrolling to the preview card.
- **Performance Lab sampling hook**: frame timing moved off the Fabric HUD callback (which can be throttled or cached by client mods/overlays; owner saw Minecraft ~1,405 FPS vs Control ~58.8 FPS) to a narrow non-canceling `GameRendererMixin` at `GameRenderer.render(DeltaTracker, boolean)` HEAD calling `ControlClient.onRenderFrame()` once per rendered frame. Patch-time `Integer` allocation removed. The mixin returns immediately when Performance Lab is inactive.
- **Full benchmark session statistics vs bounded live graph**: new pure Java `SampleAccumulator` fixed histogram (about 872 KB total while recording; released on stop/disable) records whole-session sample count, active duration, mean, percentiles and spikes over the entire recording. Live cards/graph stay on the bounded 600-frame/200-tick ring buffers. `BenchmarkSession.elapsedSeconds` records wall-clock duration separately from active `windowSeconds`; saved sessions use accumulator stats, not only the last 600 frames; legacy session files default `elapsedSeconds` to `windowSeconds`.
- **Benchmark UI accuracy**: Performance Lab shows recording label, active/elapsed seconds, whole-recording frame count, paused state (`Paused: a screen is open or no world is active. Paused time is not recorded.`), a full-recording vs live-window note, expanded measurement notes, and session rows with average/low1 FPS, duration, frame count and UTC time. Paused screens add no samples; wall-clock elapsed time still advances. Snapshots refresh immediately on recording/pause state changes.
- **Search focus and spacing**: removed automatic search focus on page open, page switch and unrelated row clicks. `Tab` toggles focus; typing or backspace auto-focuses search (intentional keyboard navigation preserved); clicking the field focuses and clicking elsewhere blurs. Widened the search field and fixed icon, placeholder and caret spacing (placeholder offset while focused).
- **UI clipping and polish**: responsive module list uses short labels/subtitles that fit at 854×480 and 640×360; module detail description extends to 6 lines and info/status rows no longer overlap; Settings appearance/config heights fit wrapped text; Performance benchmark card grows when recording; session rows show complete metrics without ellipsis; Pack X-Ray preview geometry recorded for pixel tests.

### Changed (graphite redesign)

- Replaced the overly blue dashboard look with an original premium graphite/charcoal palette (`UiTheme`/`UiDraw`) and graphite-compatible accent tints; accent keys `blue`/`violet`/`teal`/`amber`/`rose` and default `blue` are preserved, existing config data is unchanged.
- Improved typography hierarchy, original code-drawn icons (new search, power, play/stop glyphs), spacing, primary/secondary/secondary-danger buttons, cards, section titles and list selection markers.
- Removed the bottom shortcut strip, cramped sidebar footer and unnecessary page counters; sidebar shows brand mark + version and compact nav labels at small widths.
- Disabled Inspector, Quick Actions, Pack X-Ray, Performance Lab and Change Receipt pages now show an explanation plus a direct primary `Enable <Module>` button that enables and persists the module, refreshes its data and shows feedback.
- Improved Inspector layout (title fallback, keycap alignment, information/status spacing), Pack X-Ray hierarchy (toolbar, preview, candidate markers), and Performance Lab layout (summary cards, graph, tick/memory, benchmark controls, notes, comparison, sessions, environment, diagnostics).
- Subtle underline transition remains reduced-motion aware and allocation-free; no blur/framebuffer passes or idle animation loops added.

### Added

- `src/main/java/com/gingewe/control/perf/SampleAccumulator.java` + `SampleAccumulatorTest` (4 tests: whole-session stats, bucket resolution, tick stats/bounds, legacy session compatibility).
- `src/client/java/com/gingewe/control/client/mixin/GameRendererMixin.java`, registered in `control.client.mixins.json`; `ControlClient.onRenderFrame()`; removed HUD frame sampler.
- GameTest regressions: four-color Pack X-Ray rendered pixel assertion with preview bounds; search no auto-focus on open/switch/row click, Tab, field click, blur and typing auto-focus checks; direct enable controls for disabled Quick Actions and Performance Lab; paused recording stays sample-stable with advancing elapsed time; recording >600 frames keeps live ring <=600 while saved session stats cover the whole recording; new screenshots `11c`,`11d`,`11e` and adjusted scroll captures.
- `ProductionJarPackagingTest` now expects 4 client mixins including `GameRendererMixin`.

### Verified

- `./gradlew build --console=plain`: success; **75 unit tests, 0 failures, 0 errors, 0 skipped** (`build/test-results/test/TEST-*.xml`); only `build/libs/control-0.3.0-alpha.jar` in `build/libs` (old `control-0.2.1-alpha.jar` archived locally under ignored `artifacts/phase4-0.2.1/`).
- Clean Fabric Client GameTest: **368 checks passed**, exit 0, **49 screenshots** in local `artifacts/phase4/screenshots/`.
- Compatibility Client GameTest (Sodium `0.8.15+mc1.21.11`, Iris `1.10.8+mc1.21.11`, ImmediatelyFast `1.14.4+1.21.11`, Mod Menu `17.0.1`): **380 checks passed**, exit 0, **51 screenshots** in local `artifacts/phase4/compat-screenshots/`.
- Isolated production startup with `control-0.3.0-alpha.jar`: clean Fabric API 49 loaded mods `STARTUP_OK`; full OneClient `v2.0.682` 1.21.11 mod set 408 loaded mods `STARTUP_OK` (incl. `control 0.3.0-alpha`, Hotwire `0.9.8.1-beta.2` logging `H or /hotwire opens it`, OneConfig `1.12.0`, Polydium `1.4.43`, AsyncLogger `2.2.3`, Sodium `0.8.15`, Iris `1.10.8`), reached `Sound engine started`, no Control mixin errors. Logs local: `artifacts/phase4/prod-clean.log`, `artifacts/phase4/prod-oneclient-full.log`.
- Screenshot review of redesigned pages at default 854×480 scale 2, 640×360 auto, 854×480 scale 1/2 and 1280×720 layouts; final reviewed captures include Modules, Quick Actions, Inspector, Pack X-Ray four-color preview, Performance paused/sessions/environment, Settings, About and layouts.

### Not yet verified

- Interactive OneClient with Vulkan and Polydium: isolated production set has no VulkanMod jar (Polydium loaded at startup only); owner visual/runtime testing with `control-0.3.0-alpha.jar` is still required. No Vulkan runtime claim is made.
- Real gameplay benchmark sessions/noise floor; Performance Lab functional checks only, no FPS gain claim.
- Owner personal installation untouched; interactive Hotwire rebind, voice overlay and normal-client mouse/fullscreen pass remain manual.

## Unreleased — repository documentation cleanup (2026-12-16)

At the time of this cleanup, no mod code or behavior changed and Control `0.2.1-alpha` remained the build for owner testing (superseded by `0.3.0-alpha` above).

- Reorganized public repository documentation: development, architecture, testing, compatibility, feature and planning docs moved from the root into `docs/` with a documentation index (`docs/README.md`); added a user-facing root `README.md` with build, use, compatibility, privacy, independence and license sections.
- Added `docs/research/README.md` summarizing competitor, Lens and Swift research, strongest opportunities, recommended architecture, reusable licensed components and practical milestones.
- Strengthened `.github/workflows/build.yml`: read-only permissions, concurrency/timeout, CI packaging verification (exactly one JAR in `build/libs`, no `-sources`/`-dev` JAR, required `fabric.mod.json`, mixin config, license and client entrypoint present, no `.java` entries, SHA-256 printed) and explicit artifact `control-production-jar` with `if-no-files-found: error`.
- Reviewed licensing and notices: Control remains MIT with `LICENSE_control` packaged in the JAR; documented that OneConfig, OneClient, Hotwire and PowerToys are inspiration/compatibility targets only, and that no NoxPhone+ or optimizer code/assets were copied.

## 0.2.1-alpha — Research, correctness fixes and verification (2026-12-15)

### Added

- **Research documents** (separate from Control): `docs/research/2026-12-15-competitive-landscape.md` (OneConfig, Hotwire, Control Freak, Input Tweaks, GUI Inspector, ConfigGuard, Scope Launcher; Fabric 1.21.11 APIs, lightweight UI options, VulkanMod/Polydium/Sodium/Iris/ImmediatelyFast/client compatibility), `docs/research/2026-12-15-lens-research.md` (original clean-room smart-glasses HUD design; NoxPhone+ reuse review: no verified sufficient license basis today) and `docs/research/2026-12-15-swift-research.md` (independent optimizer; no confirmed unaddressed 1.21.11 bottleneck found; reproducible A/B protocol proposed). Lens and Swift are not implemented in Control.
- **Pack X-Ray custom pack verification**: GameTest writes an isolated `control-test-override` resource pack (pack format 75 with `min_format`/`max_format`) overriding `stone`/`grass_block` blockstates/models and adding a texture, reloads packs, verifies the override wins blockstate/model/texture candidates and the targeted UI, then removes the pack and verifies vanilla winners return.
- **Pack X-Ray complex block checks**: `oak_fence` multipart and `oak_log` multi-variant blockstates checked in-game with honest notes and bounded texture roles.
- **Mod Menu/Iris navigation verification**: compat GameTest opens the real Mod Menu `ModsScreen` through Quick Actions, closes it with Esc back to Control Home, searches `iris`, opens Iris `ShaderPackScreen` through the real config map, closes with Esc back to Control Home, and verifies the clean failure/feedback path when Mod Menu or a config screen is unavailable.
- **Hotwire conflict logic checks**: synthetic `key.hotwire.open` origin/conflict tests (Control `H` vs Hotwire `H` confirmed; Control `F10` vs Hotwire `H` clean); isolated full OneClient production launch verifies real Hotwire `0.9.8.1-beta.2` loads with `H or /hotwire`.
- **Change Receipt recovery/accuracy checks**: on-disk baseline sanitization, exact `bobView` transition, reload persistence, synthetic added/removed/updated mod diff, malformed-baseline `.corrupt` backup and recovery notice UI, and resave after recovery.
- **Performance paused-time checks**: screen-open pause is skipped without counting an ignored gap or multi-second frame; sessions record window seconds; compatibility notes match installed Sodium+Iris in About, Performance and diagnostics.
- **Input Scope focus-change check**: programmatically focusing the nested recipe-book field disarms and clears a visible trace without another key event.
- Additional scrolled screenshots for Overview, Pack X-Ray, Performance Lab, Change Receipt, Settings and About; 11a comparison screenshot.

### Fixed

- **ModelResolver**: child model textures now override parent variables (`putIfAbsent` after child-first traversal), missing/cyclic/built-in parents stop resolution cleanly, depth-limit note handling, and weighted/array model references resolve safely.
- **Keybind origin**: reliable metadata rules extracted to pure `KeybindOriginRules`; unknown `key.<modid>.*` keys no longer get mislabeled as vanilla; labels/mod-id list cached until resource reload.
- **Hotkey preference**: startup uses `HotkeyPreference.choose` so a custom binding already in `options.txt` wins over stale `control.json`; `setHotkey` now saves `options.txt`; Settings and Inspector mouse rebinding captures mouse buttons (`key.mouse.*`) as well as keys.
- **Performance Lab**: benchmark comparison now compares duration-normalized spike rate per minute instead of raw spike count; frames/ticks while a screen is open or not in gameplay are skipped and stale deltas dropped; session rows show window seconds; comparison columns use measured text widths instead of colliding fixed offsets; diagnostic-export card height is dynamic; renderer summary is cached per screen instead of querying GPU state every frame.
- **Change Receipt / storage**: `BaselineStore.loadResult` rejects malformed, empty, oversized (1 MB) and future-schema files without rewriting future files, backs up rejected files to `.corrupt`, and never silently accepts partial data; `ConfigStore` adds a 256 KB size cap with `.corrupt` backup/default recovery; `ClientBaseline` only marks cap flags changed when entries are actually dropped; failed baseline save rolls back in-memory baseline; Recovery notice shown in the UI and cleared on successful save; support report exact setting transition verified.
- **Pack X-Ray**: preview cache rewritten as access-order LRU (24 entries, 512 px max, PNG IHDR dimension check before decode, cleanup only on failed decode/registration or eviction/reload/shutdown); folder resource packs use `pack.mcmeta` description as readable candidate label; model card dynamic height; notes card reserves the "more lines" row; derived note/chain wrapping cached per report/width and reset on inspect.
- **UI clipping/performance**: Control Home wrap cache (bounded LRU) for wrapped text and key-value heights, `EnvironmentInfo.rendererSummary(rendererInfo)` avoids per-frame renderer query, recovery card height computed from wrapped lines (third line no longer clipped), sidebar version label replaced with `F10 or /control` and exact-fit nav item height at small windows, search placeholder drawn when empty regardless of focus, compact Inspector routes/heading at narrow widths, shorter module-list subtitles, feedback cleared when switching pages/opening Inspector, dynamic diagnostic card height.
- **Input Scope**: overlay renderer uses fixed static line arrays instead of allocating a list/line objects per frame; shorter armed line; nested text-entry focus clears armed state and pending trace immediately on tick/key event.
- **Config**: second layer of validation (size cap) and recovery beyond JSON parse errors.

### Changed

- `EnvironmentInfo` adds optional Hotwire component and `compatibilityNotes()` for known risky renderer stacks (VulkanMod + Sodium/Iris, mismatched Sodium/Iris versions, old ImmediatelyFast on VulkanMod, etc.); notes are shown in Performance/About and included in opt-in diagnostics JSON only when present.
- Version bumped to `0.2.1-alpha`; old `control-0.2.0-alpha.jar` preserved locally in ignored `artifacts/phase4-0.2.0/`; `build/libs` contains only `control-0.2.1-alpha.jar`.
- Compatibility Gradle run does not add Hotwire: its nested `hotwire-core.jar` language adapter (`hotwire_part`) is not exposed on the Loom dev classpath and the nested jar is intermediary-mapped. Hotwire is verified in the isolated production OneClient startup instead; conflict logic is covered by synthetic entries and unit tests.
- Docs updated: `CHANGELOG.md`, `TESTING.md`, `COMPATIBILITY.md`, `PACK_XRAY.md`, `PERFORMANCE_LAB.md`, `ROADMAP.md`, `BACKLOG.md`, `SECURITY.md`, `ARCHITECTURE.md`, `DEVELOPMENT.md`, `README.md`, `AGENTS.md`, `HANDOFF.md`, `THIRD_PARTY_NOTICES.md`, local `.agents/memory/MEMORY.md` and new research docs.

### Verified

- `./gradlew build --console=plain`: success; **71 unit tests, 0 failures, 0 errors, 0 skipped**. New/updated tests: `KeybindOriginRulesTest`, `HotkeyPreferenceTest`, `EnvironmentCompatibilityTest`, `ModelResolverTest` (child texture override, multipart array/weighted, depth chain), `PerformanceStatsTest` (spike rate/normalization), `ReceiptDiffTest` (exact transition, newline/privacy, malformed backup, future schema, cap no-op), `ConfigStoreTest` (oversized config).
- Clean Fabric Client GameTest: **333 checks passed**, exit 0, **46 screenshots** in local `artifacts/phase4/screenshots/`.
- Compatibility Client GameTest (Sodium `0.8.15+mc1.21.11`, Iris `1.10.8+mc1.21.11`, ImmediatelyFast `1.14.4+1.21.11`, Mod Menu `17.0.1`): **345 checks passed**, exit 0, **48 screenshots** in local `artifacts/phase4/compat-screenshots/`.
- Isolated production startup with `control-0.2.1-alpha.jar`:
  - Clean Fabric API: 49 loaded mods, reached `Sound engine started`, STARTUP_OK.
  - Full OneClient `v2.0.682` 1.21.11 mod set: 408 loaded mods including `control 0.2.1-alpha` and Hotwire `0.9.8.1-beta.2+mc1.21.1-1.21.11`; Hotwire logged `H or /hotwire opens it`; reached `Sound engine started`, STARTUP_OK, no Control mixin errors.
- Screenshot review (default 854x480 auto, 640x360, 1280x720 scale/auto): fixed recovery-notice clipping, Performance comparison column collision, diagnostic text clipping at narrow widths; remaining layout and scrolled pages checked.
- Secret/path scan of staged files completed before commit (no tokens, local paths or private data).

### Not yet verified / human testing needed

- Owner's personal OneClient installation and interactive gameplay (F10/Hotwire keys in game, voice overlay, visual pass) remain manual.
- Real real-world performance benchmark runs/noise floor; Performance Lab functional checks only, no FPS gain claim.
- VulkanMod and Polydium runtime testing (not available; notes are research-based warnings, not runtime claims).
- Real Hotwire keybind rebinding inside a live client (synthetic conflict and production load/H-default log verified).
- Human Input Scope manual pass and product default decision.

---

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
