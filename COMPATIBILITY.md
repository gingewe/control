# Compatibility

## Verified build environment (2026-12-15)

| Component | Version | Status |
| --- | --- | --- |
| Minecraft Java Edition | 1.21.11 | Builds; dev client reached title screen |
| Fabric Loader | 0.20.1 | Loaded Control at title screen |
| Fabric API | 0.141.7+1.21.11 | Loaded at title screen |
| Java | 21 (Temurin 21.0.13.1) | Compile, tests and client runtime |
| Gradle | 9.8.2 (wrapper) | Build + tests |
| Fabric Loom | 1.17.21 (`fabric-loom-remap`) | Build + client run |
| Mappings | Official Mojang mappings | Source generation and build |
| Mixin | 0.8.7 (Fabric bundle 0.17.5+mixin.0.8.7) | No apply errors at startup |

Loom 1.18+ needs a Java 25 Gradle JVM; Control stays on Loom 1.17.21 for Java 21 compatibility. Minecraft 26.x ports are not implemented; 1.21.11 mods do not run on 26.1+ without recompilation.

## How Control touches Minecraft

Narrow, client-only, non-canceling mixins:

| Mixin | Target (Mojang name) | Behavior |
| --- | --- | --- |
| `KeyboardHandlerMixin` | `KeyboardHandler.keyPress(long, int, KeyEvent)` at HEAD | Reads key code and current screen while Input Scope is armed and press action == 1. Never cancels. |
| `KeyMappingMixin` | `KeyMapping.set(InputConstants.Key, boolean)` at HEAD | Reads key code when state is set down while no screen is open and Input Scope is armed. Never cancels. |
| `KeyboardInputMixin` | `KeyboardInput.tick()` at HEAD | Reads `options.keyJump.isDown()` for a gameplay Space trace. Never cancels. |

Everything else uses documented Fabric APIs:

- `KeyBindingHelper` for hotkeys.
- `ClientTickEvents`, `ClientLifecycleEvents`.
- `ScreenEvents.AFTER_INIT`, `ScreenKeyboardEvents.beforeKeyPress`, `ScreenEvents.afterRender`.
- `HudElementRegistry.addLast` for the Input Scope overlay.

No rendering pipeline, model, shader, chunk or entity code is touched, which keeps Sodium/Iris/ImmediatelyFast interaction minimal by design. Runtime testing with those mods is still pending.

## Optional integrations

| Mod | Detection | Integration | Status |
| --- | --- | --- | --- |
| Mod Menu (`modmenu`) | `FabricLoader.isModLoaded("modmenu")` | Reflective calls to documented public API: `ModMenuApi.createModsScreen(Screen)`, `ModMenu.hasConfigScreen(String)`, `ModMenu.getConfigScreen(String, Screen)` | Implemented, untested at runtime |
| Sodium | Mod list detection in About | None (no overlap expected) | Untested |
| Iris | Mod list detection in About | None (no overlap expected) | Untested |
| ImmediatelyFast | Mod list detection in About | None (no overlap expected) | Untested |
| OneClient | Mod list detection in About (id `oneclient`) | None yet | Untested; confirm actual mod id before claiming detection |

Optional mods are never required.

## Compatibility test matrix — all pending

- Clean Fabric 1.21.11: pending (title screen only checked).
- Sodium: pending.
- Iris: pending.
- ImmediatelyFast: pending.
- Mod Menu: pending.
- OneClient: pending.
- Resource reload, world join/disconnect, GUI scale changes: pending.

See `TESTING.md` for the full checklist.
