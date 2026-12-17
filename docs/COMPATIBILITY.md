# Compatibility

## Verified build environment (2026-12-17, 0.4.0-alpha)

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
| `GameRendererMixin` | `GameRenderer.render(DeltaTracker, boolean)` at HEAD | Calls `ControlClient.onRenderFrame()` once per rendered frame for Performance Lab; returns immediately when Performance Lab is inactive. Never cancels. |
| `KeyboardHandlerMixin` | `KeyboardHandler.keyPress(long, int, KeyEvent)` at HEAD | Reads key code and current screen while Input Scope is armed and press action == 1. Never cancels. |
| `KeyMappingMixin` | `KeyMapping.set(InputConstants.Key, boolean)` at HEAD | Reads key code when state is set down while no screen is open and Input Scope is armed. Never cancels. |
| `KeyboardInputMixin` | `KeyboardInput.tick()` at HEAD | Reads `options.keyJump.isDown()` for a gameplay Space trace. Never cancels. |

Everything else uses documented Fabric APIs: `KeyBindingHelper`, `ClientTickEvents`, `ClientLifecycleEvents`, `ScreenEvents`, `ScreenKeyboardEvents`, `HudElementRegistry`, `ClientCommandRegistrationCallback`, `ResourceManagerHelper`.

No rendering pipeline, model, shader, chunk or entity code is modified; `GameRenderer` is only observed at HEAD for frame timing. The UI uses simple `GuiGraphics` fills, scissors and text plus `NativeImage`/`DynamicTexture` previews registered through the vanilla `TextureManager`; no framebuffer passes, blur effects or continuous idle animations are added.

## Compatibility test results (2026-12-17, 0.4.0-alpha)

Method: isolated Fabric Client GameTest instance (`./gradlew runClientGameTest -PcontrolCompatMods`, run directory `build/run/clientGameTest`, never the personal client). Screenshots are in local `artifacts/phase4/compat-screenshots/`.

| Component | Version tested | Result |
| --- | --- | --- |
| Clean Fabric 1.21.11 | Control only (plus its Fabric API dependency) | **539 checks passed**; 72 screenshots in `artifacts/phase4/screenshots/`; 127 unit tests pass |
| Sodium | `0.8.15+mc1.21.11` (release) | **551 checks passed** together with the mods below; rendering, resource reload, screenshots, Pack X-Ray override four-color rendered preview pixels, Sound Inspector event resolution/mixer persistence/override-pack checks, Tools/Diagnostics navigation, shortcut-limit feedback and keyboard-scroll checks, Performance Lab full-session stats/honest window labels/responsive comparison/scrollbars, FPS parity and keybind list work; no conflict |
| Iris | `1.10.8+mc1.21.11` (release) | Loaded with Sodium; resource reload/UI work; real Iris config screen `net.irisshaders.iris.gui.screen.ShaderPackScreen` opened through Control Quick Actions → `Open config: Iris` and closed with Esc back to Control Home; no default confirmed keybind overlaps |
| ImmediatelyFast | `1.14.4+1.21.11` (release) | Loaded with Iris compatibility initialized; 551 checks passed. Needs Reflect library on the dev classpath (see note below) |
| Mod Menu | `17.0.1` (release) + Text Placeholder API `2.8.2+1.21.10` | Detected; bridge `available()` true; configurable mods list includes `iris`; real `com.terraformersmc.modmenu.gui.ModsScreen` opened through Quick Actions and closed with Esc back to Control Home; unknown id and missing config path rejected with feedback |
| Hotwire | `0.9.8.1-beta.2+mc1.21.1-1.21.11` | Dev classpath limitation: nested `hotwire-core.jar` language adapter `hotwire_part` (`dev.moon.hotwire.fabric.EarlyPart`) is not exposed on the Loom dev classpath and the nested jar is intermediary-mapped, so it is not in the Gradle compat run. Loaded in isolated full OneClient production launch with `control-0.3.3-alpha.jar`; logged `H or /hotwire opens it`, startup reached `Sound engine started`, no Control mixin errors. Synthetic GameTest checks confirm Control `H` vs Hotwire `H` is a confirmed conflict and Control `F10` vs Hotwire `H` is clean; in-game rebind interaction remains manual |
| OneConfig | `1.12.0` | Loaded in the isolated full OneClient production launch with `control-0.3.3-alpha.jar`; startup reached `Sound engine started`, no Control mixin errors. In the isolated VulkanMod + Polydium run, OneConfig downloaded sound assets from GitHub at startup (third-party behavior; Control adds no networking). Optional integration remains guarded; no hard dependency |
| Polydium | `1.4.43` isolated / `1.4.45` owner | Added to the diagnostic optimization mod list (`OptimizationModCatalog`, unit tested). Loaded in the isolated full OneClient production launch with `control-0.3.3-alpha.jar`; startup reached `Sound engine started`. Isolated Polydium `1.4.43` Vulkan lite parity (0.3.3): capped 30 → Minecraft 30, Control 30.07; uncapped 260 → Minecraft 260, Control 260.0004; uncapped 1500 → Minecraft 5346, Control 5058.57 after settling. Isolated `0.3.4` Polydium `1.4.43` lite Vulkan A/B/A overhead runs completed with no measurable overhead beyond noise; a final `0.4.0` JAR re-check also showed no measurable difference beyond run-to-run noise. **Owner manual pass on personal OneClient `1.4.45` + Polydium + Vulkan with `control-0.3.3-alpha.jar` passed** Mod Health (145 JARs / 405 mods / 0 errors / 0 warnings / 3 INFO overlaps), Pack X-Ray, Change Receipt, benchmark recording, A/B comparison and diagnostics. **Polydium declares a conflict with any version of VulkanMod**; isolated VulkanMod + Polydium startup failed (see VulkanMod row) |
| OneClient `v2.0.682` 1.21.11 mod set and owner OneClient `1.4.45` | 147 Modrinth mods (408 loaded mods incl. nested Fabric API modules); owner install 145 JARs / 405 mods | **Production JAR startup verified (0.3.3)**: `control-0.3.3-alpha.jar` loaded with Polydium `1.4.43`, AsyncLogger `2.2.3`, Sodium `0.8.15`, Iris `1.10.8`, OneConfig `1.12.0`, Hotwire `0.9.8.1-beta.2`, fabric-language-kotlin `1.14.4` and the rest of the mod set; AsyncLogger configured, reached `Sound engine started`; no Control mixin errors. Isolated health probe: 149 JARs installed, 407 mods loaded, 0 errors, 0 warnings, 2 INFO resource overlaps. **Owner manual pass (`control-0.3.3-alpha.jar`, OneClient `1.4.45` + Polydium + Vulkan)**: Mod Health 145 JARs / 405 mods / 0 errors / 0 warnings / 3 INFO overlaps; Pack X-Ray, Change Receipt, benchmark recording, A/B comparison and diagnostic export passed. Personal installation untouched by automated runs; 0.3.6/0.3.5/0.4.0 owner manual passes remain open |
| VulkanMod | `0.6.8+1.21.11` (SHA-512 verified from Modrinth) | **Isolated production startup verified** with Fabric API + Control: 63 loaded mods including `control 0.3.2-alpha` and `vulkanmod 0.6.8+1.21.11`, reached `Sound engine started`, no Control mixin errors. **Interactive VulkanMod UI/gameplay rendering is not verified.** Research: Sodium/Iris are documented incompatible with VulkanMod; mods calling OpenGL directly may break. Control's `EnvironmentCompatibility` reports verified startup and unverified interactive UI |
| VulkanMod + Polydium | VulkanMod `0.6.8+1.21.11` + Polydium `1.4.43` (+ OneConfig `1.12.0`, fabric-language-kotlin `1.14.4`, Polycompose `3.2.1`, AsyncLogger `2.2.3`) | **FAILED**: Fabric Loader warned that Polydium conflicts with any version of VulkanMod; startup crashed inside VulkanMod `Device.getUnsupportedExtensions` with `OutOfMemoryError: Out of stack space` (173 loaded mods). Not a Control mixin failure. Do not combine VulkanMod + Polydium; `EnvironmentCompatibility` reports the conflict/failure |

Additional runtime modifications observed in compatibility/production runs: Iris update check skipped (no update index), Mod Menu update checker ran, ImmediatelyFast detected Iris and enabled compatibility, Sodium applied NVIDIA driver workarounds (environment-specific, no Control involvement). In the full OneClient set, StackDeobfuscator fetched yarn mappings; in the VulkanMod + Polydium run, OneConfig downloaded sound assets. These are third-party mod behaviors; Control itself adds no networking. No Control mixin errors or Control exceptions were logged in clean, compat or production runs.

Dev-run notes: ImmediatelyFast nests `net.lenni0451:Reflect:1.6.2` as a jar-in-jar; the Fabric dev classpath did not expose it, so the optional Gradle compat configuration adds `runtimeOnly \"net.lenni0451:Reflect:1.6.2\"`. Hotwire is intentionally not in that configuration (see table). Control does not bundle, compile against or require Reflect, Sodium, Iris, ImmediatelyFast, Mod Menu, Hotwire, OneConfig, Polydium, Kotlin, Polycompose, AsyncLogger or VulkanMod.

## Research findings relevant to compatibility (2026-12-15 and 2026-12-16)

- Fabric API 1.21.11 has no public contextual-conflict API comparable to 26.4's `KeyMappingContext`; Inspector's confirmed/potential/context labels are honest heuristics.
- Vanilla hidden mod packs appear as "Fabric Mods"; Pack X-Ray identifies the winning provider and shadowed candidates from the resource stack.
- Sodium + Iris versions must be paired; Control shows compatibility notes when both are loaded (without claiming to test every pairing).
- VulkanMod + Sodium/Iris are documented incompatible upstream; Control never changes renderer or graphics settings and only adds caution notes.
- Polydium `1.4.43` declares a conflict with any version of VulkanMod; isolated startup with both failed in VulkanMod device enumeration. Treat the pair as unsupported.
- VulkanMod `0.6.8+1.21.11` is the current 1.21.11 release at research time; it replaces the renderer and may conflict with mods making direct OpenGL calls or renderer mixins. Control uses standard `GuiGraphics`/`Screen` APIs and narrow non-rendering mixins, but interactive VulkanMod UI rendering is still unverified.
- ImmediatelyFast + VulkanMod compatibility is version-dependent upstream; VulkanMod wiki is dated 2024 and needs fresh runtime testing.
- Popular clients (Lunar, Dawn/Feather, custom launchers) have no authoritative arbitrary-mod compatibility list; Control makes no claim. See `docs/research/2026-12-15-competitive-landscape.md` and `docs/research/2026-12-16-competitive-and-vulkan.md`.

## Production JAR startup verification (2026-12-17, 0.4.0-alpha)

- `build/libs/control-0.4.0-alpha.jar` is the only JAR in `build/libs` (SHA-256 `ef26b5c7e4a32912a480d1482dc28f456076c78f997ce8384f740492b152b387`); build and clean/compat GameTests pass and the production packaging test passes. The verified `0.3.6-alpha` candidate is archived at `artifacts/phase5-0.3.6/control-0.3.6-alpha.jar` (SHA-256 `30f1baf6b1a50d14ea7020e89f30d9e3309f4e7cbccab2c01fedaee3a3f716bf`). No isolated production launch has been run with the `0.4.0-alpha`, `0.3.6-alpha` or `0.3.5-alpha` JAR yet; those changes are client-only navigation/UI, Sound Inspector UI/service and shared pure-Java model code on the same startup path, while isolated production runs below were verified with `0.3.4` runtime code and the `0.3.3-alpha` JAR. A `0.3.5-alpha` archive rebuilt from commit `b1dc1f2` is at `artifacts/phase5-0.3.5/control-0.3.5-alpha.jar` (SHA-256 `4849681c69dcf5c0dffb5de2f1bd308beabb8fe9bb643438aa3ec1ad3135774b`); a `0.3.4-alpha` archive rebuilt from commit `9b65da3` is at `artifacts/phase5-0.3.4/control-0.3.4-alpha.jar` (SHA-256 `71cf71ca1a56a225344b933a9b9ee34e45659abd0f2b001fb3879be37ff1b99f`).
- `control-0.3.3-alpha.jar` (preserved at `artifacts/phase5-0.3.3/control-0.3.3-alpha.jar`, SHA-256 `9bd546d6fe1bc880d0d4328d2c6e2edf0fc3f45d5d3754c34abcb568dd27db40`) reached `Sound engine started` with:
  - 49 loaded mods in clean Fabric API setup;
  - 63 loaded mods with VulkanMod `0.6.8+1.21.11` + Fabric API;
  - 408 loaded mods in the full OneClient `v2.0.682` 1.21.11 mod set (including `control 0.3.3-alpha`, Hotwire `0.9.8.1-beta.2`, OneConfig `1.12.0`, Polydium `1.4.43`, AsyncLogger `2.2.3`, Sodium `0.8.15`, Iris `1.10.8`, fabric-language-kotlin `1.14.4`). Hotwire logged `H or /hotwire opens it`; AsyncLogger configured. Isolated health probe with Control `0.3.3-alpha` + temporary probe: 149 JARs installed, 407 mods loaded, 0 errors, 0 warnings, 2 INFO resource overlaps; Vulkan confirmed on NVIDIA GTX 1660 SUPER.
- VulkanMod + Polydium failed as described above; no Control mixin error occurred. OneConfig downloaded sound assets from GitHub during that run.
- No `InvalidMixinException`, `Mixin prepare for mod control failed`, `FAILED during PREPARE` or `MixinApplyError` for Control occurred in any run.
- Packaging guard: `withSourcesJar()` is disabled and `ProductionJarPackagingTest` (3 unit tests) verifies the production JAR contains all declared mixin classes (including `GameRendererMixin`), expanded version/client entrypoint, icon entry `assets/control/icon.png`, no `.java` entries, and exactly one JAR in `build/libs` (no `-sources.jar`/`-dev.jar`). `build/libs` contains only `control-0.4.0-alpha.jar` locally.
- Preserved 0.3.3 JAR: `artifacts/phase5-0.3.3/control-0.3.3-alpha.jar` (SHA-256 `9bd546d6fe1bc880d0d4328d2c6e2edf0fc3f45d5d3754c34abcb568dd27db40`). Preserved 0.3.1 JAR: `artifacts/phase5-0.3.1/control-0.3.1-alpha.jar` (SHA-256 `0f217b6f017427c5f2115f9b217d62b8e32d8fc6d408dd475ad884dd02e417b2`). Preserved 0.3.0 JAR: `artifacts/phase4-0.3.0/control-0.3.0-alpha.jar` (SHA-256 `575391b10bd22e50d0d41f3e78b0c5b5b2f2513fc2689a9bf7f47d3cd2c0d476`). Historical 0.1.1-alpha root cause: the reported OneClient startup crash was caused by installing `control-0.1.0-alpha-sources.jar` (no compiled classes); fixed by disabling sources JAR output.
- Local logs (not tracked; contain local paths) are under `build/run/productionTest/*/logs/latest.log` and `build/tmp/prod-*.out` for 0.3.2; earlier 0.3.1 logs are under `artifacts/phase5/`.

## Optional integrations

| Mod | Detection | Integration | Status |
| --- | --- | --- | --- |
| Mod Menu (`modmenu`) | `FabricLoader.isModLoaded(\"modmenu\")` | Reflective calls to documented public API: `ModMenuApi.createModsScreen(Screen)`, `ModMenu.hasConfigScreen(String)`, `ModMenu.getConfigScreen(String, Screen)` | Implemented and runtime-tested against Mod Menu 17.0.1; real Mods/Iris screen opening and Esc return verified in compat GameTest |
| Sodium | Component detection in About/Overview and optimization mod list | None needed | Runtime-tested in isolated compat instance |
| Iris | Component detection in About/Overview; Mod Menu config screen | None beyond Mod Menu public API | Runtime-tested in isolated compat instance; real config screen navigation verified |
| ImmediatelyFast | Component detection in About/Overview and optimization mod list | None needed | Runtime-tested in isolated compat instance |
| Hotwire | Component detection in About; optional Hotwire entry in optional components list | None needed; Control does not assume its keybinds; default F10 + `/control` fallback avoids the reported H conflict | Loaded and startup-verified in isolated full OneClient set; synthetic conflict checks; in-game interaction manual |
| OneConfig | Component detection in About | None needed | Loaded and startup-verified in isolated full OneClient set; downloads sound assets at startup (third-party behavior) |
| Polydium | Component detection in About and diagnostic optimization mod list (`OptimizationModCatalog`) | None needed | Listed in diagnostics via catalog unit test; loaded and startup-verified in isolated full OneClient set (0.3.3); isolated `1.4.43` Vulkan overhead runs (0.3.4); owner manual pass (`1.4.45`); declares conflict with VulkanMod |
| VulkanMod | Component detection in About; compatibility caution notes | None needed; no graphics changes | Startup verified in isolation with `0.6.8+1.21.11`; interactive UI rendering unverified; Polydium conflict noted |
| OneClient | Launcher/modpack shown as Unknown (Fabric does not expose reliable metadata); **no assumed `oneclient` mod id** | None | Full modpack startup verified in isolated production launch; About no longer claims OneClient is missing or installed |

Optional mods are never required. About lists each optional component separately with detected version or "not detected (optional)"; Fabric API is shown as the required dependency. Launcher and modpack identity display Unknown because Fabric does not expose them reliably; Control does not guess modpack identity from mod list contents.

## Optional compatibility Gradle run

`./gradlew runClientGameTest -PcontrolCompatMods` enables a conditional block in `build.gradle` that adds the verified Modrinth artifacts (and the Reflect dev-classpath runtime library) only for that run. It does not include Hotwire (dev classpath limitation explained above). Normal builds and the normal game test do not download or load those mods.

## Known limits

- Automated compatibility coverage is a real in-game client run but not a full renderer benchmark; no FPS or shader-pack performance claims are made.
- GUI scale changes and resource reload are covered automatically in the isolated test; interactive resizing, external voice overlays and mouse interaction remain manual follow-ups (see `TESTING.md`).
- VulkanMod startup is verified in isolation, but interactive VulkanMod UI/gameplay rendering is not. VulkanMod + Polydium is not supported (Polydium declares conflict; isolated startup failed).
- Owner personal OneClient installation was not launched by automated runs; the owner performed a manual pass on `0.3.3-alpha` with OneClient `1.4.45`/Vulkan. A `0.4.0-alpha` owner pass (plus retained `0.3.6-alpha` navigation and `0.3.5-alpha` Sound Inspector checks, including listening to preview and channel steps) remains open.
- Control overhead measurements cover only the isolated Polydium `1.4.43` lite Vulkan high-FPS scenario (0.3.4 runtime code and final 0.4.0 JAR); no claim is made for other GPUs, modpacks, scenes or the GUI-open state.
