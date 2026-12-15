# Roadmap

## Alpha 0.1.0 (current milestone)

| Item | Status |
| --- | --- |
| Fabric 1.21.11 scaffold, Java 21, Mojang mappings, Gradle wrapper | Done |
| Baseline build and unit tests | Done (28 tests pass) |
| Input Scope technical prototype (bounded tracing, privacy guard, two vanilla actions, overlay) | Implemented; unit-tested; runtime verification pending, disabled by default |
| Control Home UI (sidebar, search, module details, toggles, keyboard navigation) | Implemented; in-game visual verification pending |
| Inspector (previous screen, widgets, source mod, keybind overlaps) | Implemented; runtime verification pending |
| Quick Actions palette (Control pages, vanilla screens, keybind/mod search, local actions) | Implemented; runtime verification pending |
| Configuration persistence, recovery, rebindable hotkeys | Implemented; unit-tested; persistence test in game pending |
| Mod Menu optional integration | Implemented through public API; runtime test pending |
| Local alpha JAR | Built at `build/libs/control-0.1.0-alpha.jar` |
| Manual runtime/UI/compatibility verification | Pending (see `TESTING.md`) |

### Exit criteria for the Input Scope runtime gate

1. In a world with Input Scope enabled, arming and pressing Space shows: keyboard handler observed → gameplay key mapping observed → jump input observed.
2. With the inventory open, pressing Space shows the screen input route and no gameplay stages.
3. Opening chat/sign/book text entry while armed disarms tracing and records nothing.
4. Input behavior is unchanged and no key events are cancelled/duplicated.
5. Startup log has no mixin errors after joining a world.

Until these pass live, Input Scope stays labelled experimental and disabled by default.

## Future modules (not implemented in this milestone)

- Pack X-Ray: inspect candidate resource pack textures for looked-at vanilla blocks; compare active and overridden resources; distinguish raw texture paths from final models/shader output.
- Performance Lab: frame-time measurement, baselines, controlled benchmarks, config diffs, JFR guidance, local diagnostic exports, optional optimizer integration.
- Placement Spotlight: show the locally observable requirement preventing placement of supported vanilla blocks (doors, torches, lanterns first); never invent server reasons.
- String Lens: inspect translatable UI components, keys and fallbacks.
- Sound Lab: compare local sound variants without full resource pack reload.
- Pin: movable lightweight reference panels, only if meaningfully better than existing mods.
- Profiles: activity-specific configurations with safe previews and restoration.
- Additional Input Scope actions: more vanilla keys after the first two are verified, plus richer route context from observed sources only.

## Separate project: Velocity

A standalone Fabric performance optimization mod is researched separately (first hypothesis: repeated dropped-item model preparation in `ItemEntityRenderer.extractRenderState` / `ItemModelResolver.updateForNonLiving`). It is not implemented here. Control may later expose an optional integration API; neither mod will require the other.

## Version support

Current target is 1.21.11 only. A 26.x port is out of scope for this milestone; the code isolates Minecraft-facing code in the client source set and mixins to make a future port smaller.
