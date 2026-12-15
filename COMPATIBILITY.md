# Compatibility

## Verified build environment (2026-12-15)

| Component | Version | Status |
| --- | --- | --- |
| Minecraft Java Edition | 1.21.11 | Builds; client runs in Fabric Client GameTest world and isolated production launches |
| Fabric Loader | 0.20.1 | Loads Control in dev, isolated test client and production launches |
| Fabric API | 0.141.7+1.21.11 | Event/keybinding/gametest/resource APIs used and verified; only additional required dependency |
| Java | 21 (Temurin 21.0.13.1) | Compile, unit tests and client runtime |
| Gradle | 9.8.2 (wrapper) | Build, tests and game test tasks |
| Fabric Loom | 1.17.21 (`fabric-loom-remap`) | Build, run and client game test |
| Mappings | Official Mojang mappings | Source generation and build |
| Mixin | 0.8.7 (Fabric bundle 0.17.5+mixin.0.8.7) | No Control apply errors in clean/compat/production runs |
| Fabric Client GameTest API | fabric-client-gametest-api-v1 4.3.5+bfe9fcf43e | `./gradlew runClientGameTest` |

Loom 1.18+ needs a Java 25 Gradle JVM; Control stays on Loom 1.17.21 for Java 21 compatibility. Minecraft 26.x ports are not implemented.

## How Control touches Minecraft

Narrow, client-only, non-canceling mixins:

| Mixin | Target (Mojang name) | Behavior |
| --- | --- | --- |
| `KeyboardHandlerMixin` | `KeyboardHandler.keyPress(long, int, KeyEvent)` at HEAD | Reads key code and current screen while Input Scope is armed and press action == 1. Never cancels. |
| `KeyMappingMixin` | `KeyMapping.set(InputConstants.Key, boolean)` at HEAD | Reads key code when state is set down while no screen is open and Input Scope is armed. Never cancels. |
| `KeyboardInputMixin` | `KeyboardInput.tick()` at HEAD | Reads `options.keyJump.isDown()` for a gameplay Space trace. Never cancels. |

Everything else uses documented Fabric APIs: `KeyBindingHelper`, `ClientTickEvents`, `ClientLifecycleEvents`, `ScreenEvents`, `ScreenKeyboardEvents`, `HudElementRegistry`, `ClientCommandRegistrationCallback`, `ResourceManagerHelper`.

No rendering pipeline, model, shader, chunk or entity code is touched. The 0.2.0 UI uses simple `GuiGraphics` fills, scissors and text plus `NativeImage`/`DynamicTexture` previews registered through the vanilla `TextureManager`; no framebuffer passes, blur effects or continuous idle animations are added.

## Compatibility test results (2026-12-15, 0.2.0-alpha)

Method: isolated Fabric Client GameTest instance (`./gradlew runClientGameTest -PcontrolCompatMods`, run directory `build/run/clientGameTest`, never the personal client). Screenshots are in local `artifacts/phase4/compat-screenshots/`.

| Component | Version tested | Result |
| --- | --- | --- |
| Clean Fabric 1.21.11 | Control only (plus its Fabric API dependency) | **285 checks passed**; 38 screenshots reviewed under `artifacts/phase4/screenshots/` |
| Sodium | `0.8.15+mc1.21.11` (release) | **288 checks passed** together with the mods below; rendering, resource reload, screenshots, Pack X-Ray previews, Performance Lab and keybind list work; no conflict |
| Iris | `1.10.8+mc1.21.11` (release) | Loaded with Sodium; resource reload and UI work; Iris config screen detected through Mod Menu bridge. Owner feedback noted H conflicted with Hotwire (not Iris); Control Home default is now `F10`, no default confirmed overlaps in clean/compat runs |
| ImmediatelyFast | `1.14.4+1.21.11` (release) | Loaded with Iris compatibility initialized; 288 checks passed. Needs Reflect library on the dev classpath (see note below) |
| Mod Menu | `17.0.1` (release) + Text Placeholder API `2.8.2+1.21.10` | Detected; bridge `available()` true; configurable mods list resolves (`[iris]`); `createModsScreen(parent)` creates a screen object; unknown id rejected; Mods screen/config screen not opened interactively in the test |
| Hotwire | `0.9.8.1-beta.2+mc1.21.1-1.21.11` | Loaded in the isolated full OneClient production launch with `control-0.2.0-alpha.jar`; startup reached `Sound engine started`, no Control mixin errors. Owner's reported H conflict addressed by F10 default + `/control` fallback; in-game Hotwire rebind interaction remains manual |
| OneConfig | `1.12.0` | Loaded in the isolated full OneClient production launch with `control-0.2.0-alpha.jar`; startup reached `Sound engine started`, no Control mixin errors. Optional integration remains guarded; no hard dependency |
| OneClient `v2.0.682` 1.21.11 mod set | 147 Modrinth mods (408 loaded mods incl. nested Fabric API modules) | **Production JAR startup verified**: `control-0.2.0-alpha.jar` loaded with Polydium `1.4.43`, AsyncLogger `2.2.3`, Sodium `0.8.15`, Iris `1.10.8`, OneConfig `1.12.0`, Hotwire `0.9.8.1-beta.2`, fabric-language-kotlin `1.14.4` and the rest of the mod set; AsyncLogger configured, reached `Sound engine started`; no Control mixin errors. Personal installation untouched; interactive gameplay remains unverified |
| Vulkan environment | Not available | Not tested; no compatibility claim made |

Additional runtime modifications observed in the compatibility run: Iris update check skipped (no update index), Mod Menu update checker ran, ImmediatelyFast detected Iris and enabled compatibility, Sodium applied NVIDIA driver workarounds (environment-specific, no Control involvement). No Control mixin errors or Control exceptions were logged in clean, compat or production runs.

Dev-run note: ImmediatelyFast nests `net.lenni0451:Reflect:1.6.2` as a jar-in-jar; the Fabric dev classpath did not expose it, so the optional Gradle compat configuration adds `runtimeOnly "net.lenni0451:Reflect:1.6.2"`. Control does not bundle, compile against or require Reflect, Sodium, Iris, ImmediatelyFast, Mod Menu, Hotwire, OneConfig, Polydium or Kotlin.

## Production JAR startup verification (2026-12-15, 0.2.0-alpha)

- `control-0.2.0-alpha.jar` reached `Sound engine started` with 49 loaded mods in clean Fabric API setup and with 408 loaded mods in the full OneClient `v2.0.682` 1.21.11 mod set (including `control 0.2.0-alpha`, Hotwire `0.9.8.1-beta.2`, OneConfig `1.12.0`, Polydium `1.4.43`, AsyncLogger `2.2.3`, Sodium `0.8.15`, Iris `1.10.8`, fabric-language-kotlin `1.14.4`). No `InvalidMixinException`, `Mixin prepare for mod control failed`, `FAILED during PREPARE` or `MixinApplyError` for Control occurred.
- Packaging guard remains: `withSourcesJar()` is disabled and `ProductionJarPackagingTest` (3 unit tests) verifies the production JAR contains all declared mixin classes, expanded version/client entrypoint, no `.java` entries, and `build/libs` contains no `-sources.jar` or `-dev.jar`. `build/libs` contains only `control-0.2.0-alpha.jar` locally.
- Historical 0.1.1-alpha root cause: the reported OneClient startup crash was caused by installing `control-0.1.0-alpha-sources.jar` (no compiled classes). That crash was reproduced in isolated launches and fixed by disabling sources JAR output. `control-0.1.1-alpha.jar` and `control-0.2.0-alpha.jar` both start normally in the same isolated production environment.
- Local logs (not tracked; contain local paths) are in `artifacts/phase4/prod-clean.log` and `artifacts/phase4/prod-oneclient-full.log`.

## Optional integrations

| Mod | Detection | Integration | Status |
| --- | --- | --- | --- |
| Mod Menu (`modmenu`) | `FabricLoader.isModLoaded("modmenu")` | Reflective calls to documented public API: `ModMenuApi.createModsScreen(Screen)`, `ModMenu.hasConfigScreen(String)`, `ModMenu.getConfigScreen(String, Screen)` | Implemented and runtime-tested against Mod Menu 17.0.1 (bridge calls + configurable list + screen creation); interactive opening remains manual |
| Sodium | Component detection in About/Overview and optimization mod list | None needed | Runtime-tested in isolated instance |
| Iris | Component detection in About/Overview | None needed | Runtime-tested in isolated instance |
| ImmediatelyFast | Component detection in About/Overview and optimization mod list | None needed | Runtime-tested in isolated instance |
| Hotwire | Component detection in About | None needed; Control does not assume its keybinds; default F10 + `/control` fallback avoids the reported H conflict | Loaded and startup-verified in isolated full OneClient set; in-game interaction manual |
| OneConfig | Component detection in About | None needed | Loaded and startup-verified in isolated full OneClient set |
| Polydium | Component detection in About | None needed | Loaded and startup-verified in isolated full OneClient set |
| OneClient | Launcher/modpack shown as Unknown (Fabric does not expose reliable metadata); **no assumed `oneclient` mod id** | None | Full modpack startup verified in isolated production launch; About no longer claims OneClient is missing or installed |

Optional mods are never required. About lists each optional component separately with detected version or "not detected (optional)"; Fabric API is shown as the required dependency. Launcher and modpack identity display Unknown because Fabric does not expose them reliably; Control does not guess modpack identity from mod list contents.

## Optional compatibility Gradle run

`./gradlew runClientGameTest -PcontrolCompatMods` enables a conditional block in `build.gradle` that adds the verified Modrinth artifacts (and the Reflect dev-classpath runtime library) only for that run. Normal builds and the normal game test do not download or load those mods.

## Known limits

- Automated compatibility coverage is a real in-game client run but not a full renderer benchmark; no FPS or shader-pack performance claims are made.
- GUI scale changes and resource reload are covered automatically in the isolated test; interactive resizing, external voice overlays and mouse interaction remain manual follow-ups (see `TESTING.md`).
- Vulkan was not available for testing; no compatibility claim is made.
- Owner personal OneClient installation was not launched; production startup was tested in an isolated instance with the full mod set.
