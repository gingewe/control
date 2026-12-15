# Compatibility

## Verified build environment (2026-12-15)

| Component | Version | Status |
| --- | --- | --- |
| Minecraft Java Edition | 1.21.11 | Builds; client runs in Fabric Client GameTest world and reaches title screen |
| Fabric Loader | 0.20.1 | Loads Control in dev and isolated test client |
| Fabric API | 0.141.7+1.21.11 | Event/keybinding/gametest APIs used and verified in game |
| Java | 21 (Temurin 21.0.13.1) | Compile, unit tests and client runtime |
| Gradle | 9.8.2 (wrapper) | Build, tests and game test tasks |
| Fabric Loom | 1.17.21 (`fabric-loom-remap`) | Build, run and client game test |
| Mappings | Official Mojang mappings | Source generation and build |
| Mixin | 0.8.7 (Fabric bundle 0.17.5+mixin.0.8.7) | No apply errors in clean/compat runs |
| Fabric Client GameTest API | fabric-client-gametest-api-v1 4.3.5+bfe9fcf43e | `./gradlew runClientGameTest` |

Loom 1.18+ needs a Java 25 Gradle JVM; Control stays on Loom 1.17.21 for Java 21 compatibility. Minecraft 26.x ports are not implemented; 1.21.11 mods do not run on 26.1+ without recompilation.

## How Control touches Minecraft

Narrow, client-only, non-canceling mixins:

| Mixin | Target (Mojang name) | Behavior |
| --- | --- | --- |
| `KeyboardHandlerMixin` | `KeyboardHandler.keyPress(long, int, KeyEvent)` at HEAD | Reads key code and current screen while Input Scope is armed and press action == 1. Never cancels. |
| `KeyMappingMixin` | `KeyMapping.set(InputConstants.Key, boolean)` at HEAD | Reads key code when state is set down while no screen is open and Input Scope is armed. Never cancels. |
| `KeyboardInputMixin` | `KeyboardInput.tick()` at HEAD | Reads `options.keyJump.isDown()` for a gameplay Space trace. Never cancels. |

Everything else uses documented Fabric APIs: `KeyBindingHelper`, `ClientTickEvents`, `ClientLifecycleEvents`, `ScreenEvents`, `ScreenKeyboardEvents`, `HudElementRegistry`.

No rendering pipeline, model, shader, chunk or entity code is touched, which keeps Sodium/Iris/ImmediatelyFast interaction minimal by design.

## Compatibility test results (2026-12-15)

Method: isolated Fabric Client GameTest instance (`./gradlew runClientGameTest -PcontrolCompatMods`, run directory `build/run/clientGameTest`, never the personal client). Screenshots are in `artifacts/phase2/compat-screenshots/`.

| Component | Version tested | Result |
| --- | --- | --- |
| Clean Fabric 1.21.11 | Control only (plus its Fabric API dependency) | **218 checks passed**; 28 screenshots reviewed |
| Sodium | `0.8.15+mc1.21.11` (release) | **221 checks passed** together with the mods below; rendering, resource reload, screenshots and keybind list work; no conflict |
| Iris | `1.10.8+mc1.21.11` (release) | Loaded with Sodium; resource reload and UI work. Found default hotkey conflict `O` with "Shaderpack Selection Screen"; Control Home default changed to `H`, overlap count now 0. Iris config screen detected through Mod Menu bridge |
| ImmediatelyFast | `1.14.4+1.21.11` (release) | Loaded with Iris compatibility initialized; 221 checks passed. Needs Reflect library on the dev classpath (see note below) |
| Mod Menu | `17.0.1` (release) + Text Placeholder API `2.8.2+1.21.10` | Detected; bridge `available()` true; configurable mods list resolves; `createModsScreen(parent)` creates a screen object; unknown id rejected; Mods screen/config screen not opened interactively in the test |
| OneClient | Not installed / not tested | Personal installation untouched; mod id `oneclient` still unverified |

Additional runtime modifications observed in the compatibility run: Iris update check skipped (no update index), Mod Menu update checker ran, ImmediatelyFast detected Iris and enabled compatibility, Sodium applied NVIDIA driver workarounds (environment-specific, no Control involvement). No Control mixin errors or Control exceptions were logged in either run.

Dev-run note: ImmediatelyFast nests `net.lenni0451:Reflect:1.6.2` as a jar-in-jar; the Fabric dev classpath did not expose it, so the optional Gradle compat configuration adds `runtimeOnly "net.lenni0451:Reflect:1.6.2"`. Control does not bundle, compile against or require Reflect, Sodium, Iris, ImmediatelyFast or Mod Menu.

## Optional integrations

| Mod | Detection | Integration | Status |
| --- | --- | --- | --- |
| Mod Menu (`modmenu`) | `FabricLoader.isModLoaded("modmenu")` | Reflective calls to documented public API: `ModMenuApi.createModsScreen(Screen)`, `ModMenu.hasConfigScreen(String)`, `ModMenu.getConfigScreen(String, Screen)` | Implemented and runtime-tested against Mod Menu 17.0.1 (bridge calls + configurable list + screen creation); interactive opening remains manual |
| Sodium | Mod list detection in About | None needed | Runtime-tested in isolated instance |
| Iris | Mod list detection in About | None needed; default hotkey conflict avoided by changing Control Home default to `H` | Runtime-tested in isolated instance |
| ImmediatelyFast | Mod list detection in About | None needed | Runtime-tested in isolated instance |
| OneClient | Mod list detection in About (id `oneclient`) | None yet | Not tested; confirm actual mod id before claiming detection |

Optional mods are never required.

## Optional compatibility Gradle run

`./gradlew runClientGameTest -PcontrolCompatMods` enables a conditional block in `build.gradle` that adds the verified Modrinth artifacts (and the Reflect dev-classpath runtime library) only for that run. Normal builds and the normal game test do not download or load those mods.

## Known limits

- Automated compatibility coverage is a real in-game client run but not a full renderer benchmark; no FPS or shader-pack performance claims are made.
- GUI scale changes and resource reload are covered automatically in the isolated test; interactive resizing and mouse interaction remain manual follow-ups (see `TESTING.md`).
