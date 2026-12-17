# Roadmap

## Alpha 0.3.6 (current candidate — 2026-12-17)

| Item | Status |
| --- | --- |
| Fabric 1.21.11 scaffold, Java 21, Mojang mappings, Gradle wrapper | Done |
| Baseline build and unit tests | Done (**122 unit tests**, including 10 `SoundResolverTest`, 4 `SoundMixerTest`, 15 `ConfigStoreTest` with version-2→3 migration, explicit-false and navigation sanitization tests, 3 `ProductionJarPackagingTest`, 4 `SampleAccumulatorTest`, 4 `TimedSampleWindowTest`, 3 `FrameHistoryTest`, 1 `OptimizationModCatalogTest`, 10 `ModHealthScannerTest`, 9 `ModelResolverTest`, 9 `ReceiptDiffTest`, 8 `PerformanceStatsTest` and 4 `SessionGuardTest` tests) |
| Navigation reorganization (Tools hub, favorites, sidebar shortcuts, Diagnostics) | Done (0.3.6): six-entry primary sidebar (Overview, Tools, Diagnostics, Performance Lab, Settings, About); `TOOLS` page with six searchable cards, `All`/`Favorites N` chips, star favorites (max 8) and optional pinned sidebar shortcuts (max 4); `RECEIPT` retitled Diagnostics grouping Change Receipt and Mod Health; all existing pages, deep links, Quick Actions, hotkeys and module settings preserved plus new aliases/actions; config v3 migration; clean 524 / compat 536 checks; `docs/NAVIGATION.md` |
| Sound Inspector and vanilla channel mixer | Done (0.3.5): pure `SoundResolver`/`SoundMixer`, `SoundInspectorService`, 7th module `sound_inspector` (default enabled), 10th page `SOUND`, config v2 migration, read-only `sounds.json`/pack/.ogg explanation with override-pack GameTest, preview, 11-channel 5% mixer saved to `options.txt`; clean 479 / compat 491 checks; research in `docs/research/2026-12-17-next-capabilities.md`, feature doc `docs/SOUND_INSPECTOR.md` |
| Mod Health false-positive fixes + expandable findings | Done: Loader-resolved metadata, installed vs active, breaks vs conflicts, async scan; owner manual pass 145 JARs / 405 mods / 0 errors / 0 warnings / 3 INFO overlaps; isolated probe 149 JARs / 407 mods / 0 errors / 0 warnings; `Show all N`/`Show less` wrapped expanded findings, scanner/truncation notes and atomic `ReportSnapshot` verified |
| Performance Lab high-FPS graph, time-based live FPS, Minecraft Now and UI polish | Done (0.3.4): `TimedSampleWindow` 10 s / 8192-sample live window with honest `last X s` labels from actual `windowSeconds()`, five cards with separate `MINECRAFT NOW` (`1 s counter`), ms graph axis, responsive four-column/stacked comparison, scrollbar bounds/clamping, Polydium diagnostics, duplicate-start guard unit-tested via `SessionGuard`; clean 429 / compat 441 GameTest checks; owner 0.3.3 manual pass |
| Control overhead A/B/A measurements | Done (0.3.4): isolated Polydium `1.4.43` lite Vulkan target, external `WorldRenderEvents` probe, 3 × 7 alternating phases + 2 × 4 no-Control phases; no measurable overhead beyond run-to-run noise (other scenes/GPUs remain manual) |
| Original branding (Core Cube logo, three concepts, mod icon, in-game brand mark) | Done: `docs/branding/` assets, `assets/control/icon.png`, `UiDraw.brand` in sidebar/About, Overview icon three-panel layout; `docs/BRANDING.md`; Freebuff design board created (Figma not connected) |
| Focused correctness/performance/security/privacy audit | Done: Pack X-Ray PNG-only precheck + no error-preview caching, ConfigStore 1 MB backup cap, Performance Lab duplicate start guard, Control Home render allocation reductions, corrected VulkanMod/Polydium notes; `docs/AUDIT_2026-12-16.md` |
| CI supply chain and repository hygiene | Done: SHA-pinned actions, `persist-credentials: false`, wrapper validation, icon packaging check, tracked-file local-path/credential scan, Dependabot for Actions and Gradle |
| Input Scope technical prototype (bounded tracing, privacy guard, Space/E routes, F/Q action-only, overlay) | Implemented; unit-tested and verified by automated in-game Client GameTest (clean + compat); experimental, disabled by default pending human manual pass |
| Control Home UI redesign (9 pages, icon sidebar, global search, command palette, accents, reduced motion, responsive scroll indicators) | Implemented and screenshot-reviewed; 0.3.0 graphite/charcoal redesign, original icons, no auto search focus, restored icon/placeholder/caret spacing, direct enable controls on disabled pages, removed bottom shortcut strip/sidebar footer/page counters; 0.3.1 Core Cube brand mark and render-path allocation reductions |
| Hotkey fallback + default | Default `F10` for new/default configs; legacy bindings preserved; custom `options.txt` binding wins at startup; mouse rebind capture; `/control` fallback; Hotwire `H` default conflict addressed |
| Inspector/keybind improvements (confirmed/potential/context, origins, search/filter, direct rebind, free-key suggestions, routes) | Implemented; unit-tested and verified in game (0 confirmed overlaps clean/compat, synthetic Hotwire H/F10 checks, duplicate detection/restore, rebind K then F10) |
| Quick Actions palette (Control pages, vanilla screens, keybind/mod search, local actions) | Implemented; verified in game including all 9 vanilla screens and real Mod Menu + Iris config navigation with Esc return |
| Pack X-Ray (blockstate/model-chain/texture resolution, cache invalidation, LRU previews, UI, notes) | Implemented; verified with vanilla stone/grass, multipart `oak_fence`, multi-variant `oak_log`, real custom resource-pack override (wins then restores vanilla); 0.3.0 fixed 1.21.11 `blit` UV order and verifies rendered four-color preview pixels; 0.3.1 requires PNG IHDR before decode and caches only successful previews; 0.3.4 non-PNG fixture GameTest verifies rejection and no error caching |
| Performance Lab (opt-in bounded 10 s/8192-sample live window + 200-tick ring + bounded full-session `SampleAccumulator`, `GameRendererMixin` per-frame hook, active/elapsed time, frame count and pause state, FPS/percentiles/spikes/memory/ticks, ms graph labels, `MINECRAFT NOW`, sessions, responsive duration-normalized A/B comparison, sanitized diagnostics) | Implemented; functionally verified in game (sampling, pause skip/no samples during pause, full-session stats over >700 frames with bounded live window, five cards, responsive comparison, scrollbars, diagnostics privacy, compat notes); 0.3.1 rejects duplicate `startSession`; 0.3.4 extracts pure-Java `SessionGuard` with 4 `SessionGuardTest` duplicate-start tests; real benchmark claims remain manual |
| Change Receipt (local baseline, mod/settings diff, sanitized non-causal report, recovery) | Implemented; verified with exact `bobView` transition, reload persistence, synthetic added/removed/updated mod diff, malformed `.corrupt` recovery UI; real mod changes across restart remain manual |
| Mod folder health (read-only local `mods/` metadata scan inside Change Receipt) | Implemented in 0.3.2: bounded `ZipFile` scan for duplicate IDs, missing dependencies, declared conflicts, malformed metadata, missing mixin/access-widener files, server-only mods and resource overlaps; sanitized report and copy button; unit-tested and verified in GameTest with synthetic JARs; version ranges/nested jars intentionally not scanned |
| About/environment reporting (Unknown launcher/modpack, per-component detection incl. Hotwire, renderer fallback, compatibility notes) | Implemented; verified in clean and compatibility runs; 0.3.1 notes separate verified VulkanMod startup from unverified interactive UI and report the Polydium conflict |
| Configuration persistence, recovery, rebindable hotkeys, accent/reduced motion | Implemented; unit-tested; on-disk persistence across disconnect/reconnect verified in game; 256 KB cap recovery tested; 0.3.1 skips `.corrupt` backup copies above 1 MB |
| Mod Menu optional integration | Implemented through public API; real Mods screen and Iris `ShaderPackScreen` opened and returned in compat GameTest |
| Fabric Client GameTest suite (isolated world, clean + compatibility runs) | Done — **524 clean checks / 536 compat checks**; **70 / 72 screenshots** in local `artifacts/phase4/` |
| Local alpha JAR | Candidate built at `build/libs/control-0.3.6-alpha.jar` (SHA-256 `30f1baf6b1a50d14ea7020e89f30d9e3309f4e7cbccab2c01fedaee3a3f716bf`); only this production JAR is in `build/libs`; `0.3.5-alpha` archive rebuilt from commit `b1dc1f2` at `artifacts/phase5-0.3.5/control-0.3.5-alpha.jar` (SHA-256 `4849681c69dcf5c0dffb5de2f1bd308beabb8fe9bb643438aa3ec1ad3135774b`); `0.3.4-alpha` archive rebuilt from commit `9b65da3` at `artifacts/phase5-0.3.4/control-0.3.4-alpha.jar` (SHA-256 `71cf71ca1a56a225344b933a9b9ee34e45659abd0f2b001fb3879be37ff1b99f`); `0.3.3-alpha` preserved at `artifacts/phase5-0.3.3/`, `0.3.2-alpha` at `artifacts/phase5-0.3.2/`, `0.3.1-alpha` at `artifacts/phase5-0.3.1/` and `0.3.0-alpha` at `artifacts/phase4-0.3.0/` |
| Production JAR startup in isolated environments | Verified for 0.3.3-alpha: full OneClient 1.21.11 mod set (408 mods; health probe 149 JARs / 407 mods / 0 errors / 0 warnings); 0.3.4 code isolated Polydium `1.4.43` lite Vulkan target reached world/sampling and ran overhead probes with no Control mixin errors; earlier 0.3.2 startup verified clean Fabric API (49 mods) and VulkanMod `0.6.8+1.21.11` (63 mods); no Control mixin errors. VulkanMod + Polydium failed (Polydium declares conflict; VulkanMod device enumeration error). Interactive VulkanMod UI remains manual |
| Research: competitors, Fabric APIs, renderer/optimizer compatibility, Lens, Swift | Done: `docs/research/2026-12-15-*.md` and `docs/research/2026-12-16-competitive-and-vulkan.md`; Lens and Swift are separate future projects, not in Control |
| Tooling review (skills, RTK, Serena/MCP, Freebuff) | Done: `docs/TOOLING.md`; Serena Java LSP inactive; Figma not connected |
| Owner manual pass on `0.3.3-alpha` (OneClient `1.4.45` + Polydium + Vulkan) | Passed: Mod Health (145 JARs / 405 mods / 0 errors / 0 warnings / 3 INFO overlaps), Pack X-Ray, Change Receipt, benchmark recording, A/B comparison, diagnostic export |
| Human manual pass on `0.3.6-alpha` / `0.3.5-alpha` and other manual items (normal client visual/interactive, navigation/Tools/Diagnostics, audio preview/channel listening, voice overlay, real OneClient interaction, real benchmark runs, interactive VulkanMod UI) | Remaining manual follow-up (see `TESTING.md`) |

### Input Scope gate status

The original runtime gate was checked inside the isolated Minecraft client by `./gradlew runClientGameTest` (clean and compatibility runs):

1. Gameplay Space: `KEYBOARD_HANDLER → GAMEPLAY_KEYMAP → JUMP_INPUT` observed.
2. Inventory screen Space/E: screen input route observed with no gameplay stages.
3. Text-entry: chat/recipe-book focus changes disarm tracing and record nothing; pending traces dropped.
4. Input unchanged: movement/jump still work; no key cancellation/duplication.
5. Startup logs: no Control mixin errors after joining a world.

Input Scope still stays labelled experimental and disabled by default until a human manual pass and explicit product decision.

## Future work (not in 0.3.6-alpha)

- Pack X-Ray follow-up: optional displayed enumeration of all blockstate variants/parts, transparent-layer fixtures, hidden mod pack descriptions where metadata is reliable.
- Performance Lab follow-up: real benchmark protocol runs in representative scenes, broader overhead/noise-floor checks (other GPUs/stacks, long sessions, Control Home open), optional JFR/Spark guidance; optional integration API for the separate Swift optimizer.
- Mod folder health follow-ups (implemented in 0.3.2): optional version-range evaluation and nested-jar scanning only if owner feedback shows a need; no downloads, no auto-fixes.
- Placement Spotlight: show the locally observable requirement preventing placement of supported vanilla blocks (doors, torches, lanterns first); never invent server reasons.
- String Lens: inspect translatable UI components, keys and fallbacks.
- Sound Inspector follow-ups: optional recursive event-reference expansion with cycle/depth bounds, optional missing-file-only filter, optional per-pack layer breakdown; per-sound volume/mute/frequency/profiles stay out of scope because existing mods cover them.
- Pin: movable lightweight reference panels, only if meaningfully better than existing mods.
- Profiles: activity-specific configurations with safe previews and restoration (only if not duplicating established tools).
- Additional Input Scope actions: more vanilla keys after verification, plus richer route context from observed sources only.
- Lens (smart glasses): separate repository; only optional integration opportunities in Control's roadmap.
- Interactive VulkanMod UI/gameplay verification when a suitable test environment is available; do not combine VulkanMod + Polydium (declared conflict).

## Separate projects

- **Swift** (previously called Velocity): standalone Fabric performance optimizer research in `docs/research/2026-12-15-swift-research.md`. No confirmed unaddressed 1.21.11 bottleneck found; profile the established optimization stack first. Not implemented in Control.
- **Lens**: smart-glasses mod research in `docs/research/2026-12-15-lens-research.md`. Clean-room original HUD design only unless NoxPhone+ licensing/permission is resolved; no NoxPhone+ code/assets reusable today. Not implemented in Control.

## Version support

Current target is 1.21.11 only. A 26.x port is out of scope for this milestone; the code isolates Minecraft-facing code in the client source set and mixins to make a future port smaller.
