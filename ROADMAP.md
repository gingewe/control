# Roadmap

## Alpha 0.2.0 (current — 2026-12-15)

| Item | Status |
| --- | --- |
| Fabric 1.21.11 scaffold, Java 21, Mojang mappings, Gradle wrapper | Done |
| Baseline build and unit tests | Done (52 tests pass, including 3 production JAR packaging checks) |
| Input Scope technical prototype (bounded tracing, privacy guard, Space/E routes, F/Q action-only, overlay) | Implemented; unit-tested and verified by automated in-game Client GameTest (clean + compat); experimental, disabled by default pending human manual pass |
| Control Home UI redesign (9 pages, icon sidebar, global search, command palette, accents, reduced motion, responsive scroll indicators) | Implemented; verified in-game with automated checks and reviewed screenshots at 640x360, 854x480, 1280x720 (scales 1/2/auto) |
| Hotkey fallback + default | Default changed to `F10` for new/default configs; legacy bindings preserved; `/control` client command added; owner-confirmed H/Hotwire issue addressed |
| Inspector/keybind improvements (confirmed/potential/context, origins, search/filter, direct rebind, free-key suggestions, routes) | Implemented; unit-tested and verified in game (0 confirmed overlaps in clean/compat, duplicate detection/restore, direct rebind K then F10) |
| Quick Actions palette (Control pages, vanilla screens, keybind/mod search, local actions) | Implemented; verified in-game (all 9 vanilla screens, keybind/mod search, local actions, Mod Menu bridge) |
| Pack X-Ray (blockstate/model-chain/texture resolution, cache invalidation, bounded preview cache, UI, notes) | Implemented; verified with vanilla stone backend and targeted grass block UI with preview; real custom resource-pack override remains manual |
| Performance Lab (opt-in bounded sampling, FPS/percentiles/spikes/memory/ticks, graph, sessions, A/B comparison, sanitized diagnostics) | Implemented; functionally verified in game (sampling, 2 sessions, comparison, diagnostics privacy); real benchmark claims remain manual |
| Change Receipt (local baseline, mod/settings diff, sanitized non-causal report) | Implemented; verified in game with saved baseline and `bobView` change + report copy; mod diff unit-tested |
| About/environment reporting (Unknown launcher/modpack, per-component optional detection, renderer fallback) | Implemented; verified in clean and compatibility GameTest runs |
| Configuration persistence, recovery, rebindable hotkeys, accent/reduced motion | Implemented; unit-tested; on-disk persistence across disconnect/reconnect verified in game |
| Mod Menu optional integration | Implemented through public API; runtime bridge verified against Mod Menu 17.0.1 in isolated compatibility run; interactive config-screen opening remains manual |
| Fabric Client GameTest suite (isolated world, clean + compatibility runs) | Done — 285 clean checks / 288 compat checks; 38 screenshots each in local `artifacts/phase4/` |
| Local alpha JAR | Built at `build/libs/control-0.2.0-alpha.jar`; only this production JAR is in `build/libs` |
| Production JAR startup in isolated OneClient 1.21.11 mod set | Verified for 0.2.0-alpha: 408 loaded mods (incl. Hotwire 0.9.8.1-beta.2, OneConfig 1.12.0, Polydium 1.4.43, AsyncLogger 2.2.3, Sodium 0.8.15, Iris 1.10.8), reached `Sound engine started`, no Control mixin errors; clean 49 mods passed |
| Human manual pass (normal client visual/interactive, voice overlay, real OneClient, Mod Menu config screens, custom resource pack, Vulkan) | Remaining manual follow-up (see `TESTING.md`) |

### Input Scope gate status

The original runtime gate was checked inside the isolated Minecraft client by `./gradlew runClientGameTest` (clean and compatibility runs):

1. Gameplay Space: `KEYBOARD_HANDLER → GAMEPLAY_KEYMAP → JUMP_INPUT` observed.
2. Inventory screen Space/E: screen input route observed with no gameplay stages.
3. Text-entry: chat/recipe-book focus disarms tracing and records nothing; pending traces dropped.
4. Input unchanged: movement/jump still work; no key cancellation/duplication.
5. Startup logs: no Control mixin errors after joining a world.

Input Scope still stays labelled experimental and disabled by default until a human manual pass and explicit product decision.

## Future work (not in 0.2.0-alpha)

- Pack X-Ray follow-up: real custom resource-pack override test, richer multipart/weighted variant selection where honest, optional atlas/rendered-output notes, compare extra candidates.
- Performance Lab follow-up: real benchmark protocol runs in representative scenes, noise-floor documentation, optional JFR/Spark guidance; optional integration API for the separate optimizer.
- Placement Spotlight: show the locally observable requirement preventing placement of supported vanilla blocks (doors, torches, lanterns first); never invent server reasons.
- String Lens: inspect translatable UI components, keys and fallbacks.
- Sound Lab: compare local sound variants without full resource pack reload.
- Pin: movable lightweight reference panels, only if meaningfully better than existing mods.
- Profiles: activity-specific configurations with safe previews and restoration.
- Additional Input Scope actions: more vanilla keys after verification, plus richer route context from observed sources only.
- Lens (smart glasses): separate repository; only optional integration opportunities in Control's roadmap.

## Separate project: Velocity

A standalone Fabric performance optimization mod is researched separately (first hypothesis: repeated dropped-item model preparation in `ItemEntityRenderer.extractRenderState` / `ItemModelResolver.updateForNonLiving`). It is not implemented in Control and remains a separate repository/mod. Control may later expose an optional integration API; neither mod will require the other.

## Version support

Current target is 1.21.11 only. A 26.x port is out of scope for this milestone; the code isolates Minecraft-facing code in the client source set and mixins to make a future port smaller.
