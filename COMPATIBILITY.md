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
| OneClient `v2.0.682` 1.21.11 mod set | 147 Modrinth mods (408 loaded mods incl. nested Fabric API modules) | **Production JAR startup verified**: `control-0.1.1-alpha.jar` loaded with Polydium `1.4.43`, AsyncLogger `2.2.3`, Sodium `0.8.15`, Iris `1.10.8`, OneConfig `1.12.0`, fabric-language-kotlin `1.14.4` and the rest of the mod set; AsyncLogger configured, reached `Sound engine started`; no Control mixin errors. Old `control-0.1.0-alpha-sources.jar` reproduced the exact `KeyboardHandlerMixin` `PREPARE` crash in the same setup. Personal installation untouched; interactive gameplay and About mod id `oneclient` detection remain unverified |

Additional runtime modifications observed in the compatibility run: Iris update check skipped (no update index), Mod Menu update checker ran, ImmediatelyFast detected Iris and enabled compatibility, Sodium applied NVIDIA driver workarounds (environment-specific, no Control involvement). No Control mixin errors or Control exceptions were logged in either run.

Dev-run note: ImmediatelyFast nests `net.lenni0451:Reflect:1.6.2` as a jar-in-jar; the Fabric dev classpath did not expose it, so the optional Gradle compat configuration adds `runtimeOnly "net.lenni0451:Reflect:1.6.2"`. Control does not bundle, compile against or require Reflect, Sodium, Iris, ImmediatelyFast or Mod Menu.

## Production JAR startup verification (2026-12-15)

- Root cause of the reported OneClient startup crash: the installed artifact was the old `-sources.jar` (`control-0.1.0-alpha-sources.jar`), not the production JAR. The sources JAR contained `fabric.mod.json` and `control.client.mixins.json` but only `.java` files and no `.class` files, so Fabric Loader registered it as mod `control` and Mixin failed during `PREPARE` with `InvalidMixinException: com.gingewe.control.client.mixin.KeyboardHandlerMixin was not found`. Reproduced exactly with the old sources JAR in an isolated Fabric Loader 0.20.1 launch (49 mods clean; 408 mods with the full OneClient mod set).
- Production JAR `control-0.1.0-alpha.jar` and the new `control-0.1.1-alpha.jar` both started normally in the same isolated production environment (official Minecraft 1.21.11 client + intermediary, Fabric API `0.141.7+1.21.11`). `0.1.1-alpha` reached `Sound engine started` with 49 loaded mods clean and with 408 loaded mods in the full OneClient `v2.0.682` 1.21.11 mod set, including Polydium `1.4.43`, AsyncLogger `2.2.3`, Sodium `0.8.15` and Iris `1.10.8`; no Control mixin errors or `MixinApplyError` occurred. OneClient's own log reported `External mods (2): ... control 0.1.1-alpha (control-0.1.1-alpha.jar)`, confirming Control loaded through OneClient's external-mod path; the modpack had no overrides.
- AsyncLogger compatibility: AsyncLogger `2.2.3` configured its context normally (`Successfully configured async logger context`) and Control loaded; no AsyncLogger-related Control error appeared. Polydium compatibility: Polydium `1.4.43` loaded and the client reached the title screen; no Polydium `EarlyVulkanPreLaunch` or LWJGL `MemoryStack`/`WindowsLibrary` error appeared in these runs, so those reported secondary errors were not reproduced and are not explained by Control's production JAR. No mods were disabled and no Control functionality was removed.
- Packaging fix: `withSourcesJar()` is disabled, so `build/libs` contains only `control-0.1.1-alpha.jar`; `ProductionJarPackagingTest` (3 unit tests) checks the remapped JAR has all declared mixin classes, an expanded version, no `.java` entries and no sources/dev JAR in `build/libs`. Local logs (not tracked; contain local paths) are in `artifacts/phase3/logs/`.

## Optional integrations

| Mod | Detection | Integration | Status |
| --- | --- | --- | --- |
| Mod Menu (`modmenu`) | `FabricLoader.isModLoaded("modmenu")` | Reflective calls to documented public API: `ModMenuApi.createModsScreen(Screen)`, `ModMenu.hasConfigScreen(String)`, `ModMenu.getConfigScreen(String, Screen)` | Implemented and runtime-tested against Mod Menu 17.0.1 (bridge calls + configurable list + screen creation); interactive opening remains manual |
| Sodium | Mod list detection in About | None needed | Runtime-tested in isolated instance |
| Iris | Mod list detection in About | None needed; default hotkey conflict avoided by changing Control Home default to `H` | Runtime-tested in isolated instance |
| ImmediatelyFast | Mod list detection in About | None needed | Runtime-tested in isolated instance |
| OneClient | Mod list detection in About (id `oneclient`) | None yet | Modpack startup verified in an isolated production launch; About mod-id detection not tested; confirm actual mod id before claiming detection |

Optional mods are never required.

## Optional compatibility Gradle run

`./gradlew runClientGameTest -PcontrolCompatMods` enables a conditional block in `build.gradle` that adds the verified Modrinth artifacts (and the Reflect dev-classpath runtime library) only for that run. Normal builds and the normal game test do not download or load those mods.

## Known limits

- Automated compatibility coverage is a real in-game client run but not a full renderer benchmark; no FPS or shader-pack performance claims are made.
- GUI scale changes and resource reload are covered automatically in the isolated test; interactive resizing and mouse interaction remain manual follow-ups (see `TESTING.md`).
