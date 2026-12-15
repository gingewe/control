# Roadmap

## Alpha 0.1.1 (current — startup packaging fix; Phase 2 base)

| Item | Status |
| --- | --- |
| Fabric 1.21.11 scaffold, Java 21, Mojang mappings, Gradle wrapper | Done |
| Baseline build and unit tests | Done (33 tests pass, including 3 production JAR packaging checks) |
| Input Scope technical prototype (bounded tracing, privacy guard, two vanilla actions, overlay) | Implemented; unit-tested and verified by automated in-game Client GameTest (clean + compat); experimental, disabled by default pending human manual pass |
| Control Home UI (sidebar, search, module details, toggles, keyboard navigation) | Implemented; verified in-game with automated checks and reviewed screenshots at multiple GUI scales/window sizes |
| Inspector (previous screen, widgets, source mod, keybind overlaps) | Implemented; verified in-game (previous OptionsScreen, source, widgets, overlap detection, default overlap count 0) |
| Quick Actions palette (Control pages, vanilla screens, keybind/mod search, local actions) | Implemented; verified in-game (all 9 vanilla screens, keybind/mod search, local actions, Mod Menu bridge) |
| Configuration persistence, recovery, rebindable hotkeys | Implemented; unit-tested; on-disk persistence across disconnect/reconnect verified in game |
| Mod Menu optional integration | Implemented through public API; runtime bridge verified against Mod Menu 17.0.1 in isolated compatibility run; interactive config-screen opening remains manual |
| Fabric Client GameTest suite (isolated world, clean + compatibility runs) | Done — 218 clean checks, 221 compat checks; screenshots in `artifacts/phase2/` |
| Local alpha JAR | Built at `build/libs/control-0.1.1-alpha.jar`; only this production JAR is in `build/libs` (sources JAR disabled) |
| Production JAR startup in isolated OneClient 1.21.11 mod set | Verified for 0.1.1-alpha: 408 loaded mods (OneClient v2.0.682, Polydium 1.4.43, AsyncLogger 2.2.3, Sodium 0.8.15, Iris 1.10.8), reached `Sound engine started`; old sources JAR reproduced the `KeyboardHandlerMixin` crash |
| Human manual pass (normal client visual/interactive, real OneClient installation, opening Mod Menu config screens) | Remaining manual follow-up (see `TESTING.md`) |
| Pack X-Ray | Researched 1.21.11 resource APIs; experimental backend prototype (`PackXrayService`) validated by game tests; no UI yet (`PACK_XRAY.md`) |
| Performance Lab | Measurement architecture and benchmarking protocol designed (`PERFORMANCE_LAB.md`); not implemented |

### Input Scope gate status

The original runtime gate was checked inside the isolated Minecraft client by `./gradlew runClientGameTest` (clean and compatibility runs):

1. Gameplay Space: `KEYBOARD_HANDLER → GAMEPLAY_KEYMAP → JUMP_INPUT` observed.
2. Inventory screen Space/E: screen input route observed with no gameplay stages.
3. Text-entry: chat/recipe-book focus disarms tracing and records nothing; pending traces dropped.
4. Input unchanged: movement/jump still work; no key cancellation/duplication.
5. Startup logs: no Control mixin errors after joining a world.

Input Scope still stays labelled experimental and disabled by default until a human manual pass and explicit product decision.

## Future modules (not implemented in this milestone)

- Pack X-Ray: follow-up on the experimental backend prototype — resolve real models through the client model loader, cache results, test a real resource-pack override, then add a small UI to compare winning and overridden resources for looked-at blocks; distinguish raw texture paths from final models/shader output.
- Performance Lab: implement the designed bounded opt-in sampler, statistics, Control Home page, local diagnostic exports, controlled A/B/A benchmark protocol and JFR/Spark guidance; optional optimizer integration later.
- Placement Spotlight: show the locally observable requirement preventing placement of supported vanilla blocks (doors, torches, lanterns first); never invent server reasons.
- String Lens: inspect translatable UI components, keys and fallbacks.
- Sound Lab: compare local sound variants without full resource pack reload.
- Pin: movable lightweight reference panels, only if meaningfully better than existing mods.
- Profiles: activity-specific configurations with safe previews and restoration.
- Additional Input Scope actions: more vanilla keys after the first two are verified, plus richer route context from observed sources only.

## Separate project: Velocity

A standalone Fabric performance optimization mod is researched separately (first hypothesis: repeated dropped-item model preparation in `ItemEntityRenderer.extractRenderState` / `ItemModelResolver.updateForNonLiving`). It is not implemented here and has not been started in Phase 2. Control may later expose an optional integration API; neither mod will require the other.

## Version support

Current target is 1.21.11 only. A 26.x port is out of scope for this milestone; the code isolates Minecraft-facing code in the client source set and mixins to make a future port smaller.
