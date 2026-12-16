# Roadmap

## Alpha 0.3.0 (current — 2026-12-16)

| Item | Status |
| --- | --- |
| Fabric 1.21.11 scaffold, Java 21, Mojang mappings, Gradle wrapper | Done |
| Baseline build and unit tests | Done (**75 unit tests**, including 4 production JAR packaging/mixin checks and 4 `SampleAccumulatorTest` tests) |
| Input Scope technical prototype (bounded tracing, privacy guard, Space/E routes, F/Q action-only, overlay) | Implemented; unit-tested and verified by automated in-game Client GameTest (clean + compat); experimental, disabled by default pending human manual pass |
| Control Home UI redesign (9 pages, icon sidebar, global search, command palette, accents, reduced motion, responsive scroll indicators) | Implemented and screenshot-reviewed; 0.3.0 graphite/charcoal redesign, original icons, no auto search focus, restored icon/placeholder/caret spacing, direct enable controls on disabled pages, removed bottom shortcut strip/sidebar footer/page counters; improved Inspector/Performance/Pack X-Ray/Settings/module layouts |
| Hotkey fallback + default | Default `F10` for new/default configs; legacy bindings preserved; custom `options.txt` binding wins at startup; mouse rebind capture; `/control` fallback; Hotwire `H` default conflict addressed |
| Inspector/keybind improvements (confirmed/potential/context, origins, search/filter, direct rebind, free-key suggestions, routes) | Implemented; unit-tested and verified in game (0 confirmed overlaps clean/compat, synthetic Hotwire H/F10 checks, duplicate detection/restore, rebind K then F10) |
| Quick Actions palette (Control pages, vanilla screens, keybind/mod search, local actions) | Implemented; verified in game including all 9 vanilla screens and real Mod Menu + Iris config navigation with Esc return |
| Pack X-Ray (blockstate/model-chain/texture resolution, cache invalidation, LRU previews, UI, notes) | Implemented; verified with vanilla stone/grass, multipart `oak_fence`, multi-variant `oak_log`, real custom resource-pack override (wins then restores vanilla); 0.3.0 fixed 1.21.11 `blit` UV order and verifies rendered four-color preview pixels |
| Performance Lab (opt-in bounded live 600-frame/200-tick rings + bounded full-session `SampleAccumulator`, `GameRendererMixin` per-frame hook, active/elapsed time, frame count and pause state, FPS/percentiles/spikes/memory/ticks, graph, sessions, duration-normalized A/B comparison, sanitized diagnostics) | Implemented; functionally verified in game (sampling, pause skip/no samples during pause, full-session stats over >600 frames with bounded live ring, 2 sessions, comparison, diagnostics privacy, compat notes); owner HUD-throttled FPS mismatch addressed by hook move; real benchmark claims remain manual |
| Change Receipt (local baseline, mod/settings diff, sanitized non-causal report, recovery) | Implemented; verified with exact `bobView` transition, reload persistence, synthetic added/removed/updated mod diff, malformed `.corrupt` recovery UI; real mod changes across restart remain manual |
| About/environment reporting (Unknown launcher/modpack, per-component detection incl. Hotwire, renderer fallback, compatibility notes) | Implemented; verified in clean and compatibility runs |
| Configuration persistence, recovery, rebindable hotkeys, accent/reduced motion | Implemented; unit-tested; on-disk persistence across disconnect/reconnect verified in game; size cap recovery tested |
| Mod Menu optional integration | Implemented through public API; real Mods screen and Iris `ShaderPackScreen` opened and returned in compat GameTest |
| Fabric Client GameTest suite (isolated world, clean + compatibility runs) | Done — **368 clean checks / 380 compat checks**; **49 / 51 screenshots** in local `artifacts/phase4/` |
| Local alpha JAR | Built at `build/libs/control-0.3.0-alpha.jar`; only this production JAR is in `build/libs` (0.2.0/0.2.1 archived locally outside build/libs) |
| Production JAR startup in isolated OneClient 1.21.11 mod set | Verified for 0.3.0-alpha in isolated clean and full OneClient mod-set startups (see `TESTING.md` for exact loaded-mod counts and log evidence); interactive Vulkan/Polydium runtime remains manual |
| Research: competitors, Fabric APIs, renderer/optimizer compatibility, Lens, Swift | Done: `docs/research/2026-12-15-*.md`; Lens and Swift are separate future projects, not in Control |
| Human manual pass (normal client visual/interactive, voice overlay, real OneClient interaction, real benchmark runs, Vulkan) | Remaining manual follow-up (see `TESTING.md`) |

### Input Scope gate status

The original runtime gate was checked inside the isolated Minecraft client by `./gradlew runClientGameTest` (clean and compatibility runs):

1. Gameplay Space: `KEYBOARD_HANDLER → GAMEPLAY_KEYMAP → JUMP_INPUT` observed.
2. Inventory screen Space/E: screen input route observed with no gameplay stages.
3. Text-entry: chat/recipe-book focus changes disarm tracing and record nothing; pending traces dropped.
4. Input unchanged: movement/jump still work; no key cancellation/duplication.
5. Startup logs: no Control mixin errors after joining a world.

Input Scope still stays labelled experimental and disabled by default until a human manual pass and explicit product decision.

## Future work (not in 0.3.0-alpha)

- Pack X-Ray follow-up: optional displayed enumeration of all blockstate variants/parts, transparent-layer fixtures, hidden mod pack descriptions where metadata is reliable.
- Performance Lab follow-up: real benchmark protocol runs in representative scenes, noise-floor documentation, optional JFR/Spark guidance; optional integration API for the separate Swift optimizer.
- Placement Spotlight: show the locally observable requirement preventing placement of supported vanilla blocks (doors, torches, lanterns first); never invent server reasons.
- String Lens: inspect translatable UI components, keys and fallbacks.
- Sound Lab: compare local sound variants without full resource pack reload.
- Pin: movable lightweight reference panels, only if meaningfully better than existing mods.
- Profiles: activity-specific configurations with safe previews and restoration (only if not duplicating established tools).
- Additional Input Scope actions: more vanilla keys after verification, plus richer route context from observed sources only.
- Lens (smart glasses): separate repository; only optional integration opportunities in Control's roadmap.
- VulkanMod/Polydium runtime testing when an isolated Vulkan environment is available.

## Separate projects

- **Swift** (previously called Velocity): standalone Fabric performance optimizer research in `docs/research/2026-12-15-swift-research.md`. No confirmed unaddressed 1.21.11 bottleneck found; profile the established optimization stack first. Not implemented in Control.
- **Lens**: smart-glasses mod research in `docs/research/2026-12-15-lens-research.md`. Clean-room original HUD design only unless NoxPhone+ licensing/permission is resolved; no NoxPhone+ code/assets reusable today. Not implemented in Control.

## Version support

Current target is 1.21.11 only. A 26.x port is out of scope for this milestone; the code isolates Minecraft-facing code in the client source set and mixins to make a future port smaller.
