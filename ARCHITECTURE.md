# Architecture

Control is a client-only Fabric mod built for Minecraft 1.21.11 with official Mojang mappings. Code is split so that pure logic can be tested without starting Minecraft.

## Source sets

```
src/main/java/com/gingewe/control/     Pure Java logic (no Minecraft classes)
  config/    ControlConfig, ConfigStore, KeyNames
  module/    ControlModule lifecycle + ModuleRegistry
  input/     SupportedKey, InputStage, InputTrace, RouteStep, InputScopeService
  inspector/ KeybindEntry, KeybindConflict, KeybindInspector
  actions/   ActionSpec, QuickActionRegistry

src/client/java/com/gingewe/control/client/   Minecraft/Fabric client integration
  ControlClient          entry point, events, hotkeys, modules, actions, config wiring
  ControlHomeScreen      native-rendered UI (Modules, Inspector, Quick Actions, Settings, About)
  ControlPage            sidebar pages
  InputScopeOverlayRenderer  bounded HUD/screen overlay
  TextEntryGuard         conservative text-entry screen detection
  ScreenInspector        previous-screen and widget inspection
  ModSourceResolver      class location -> mod origin matching
  KeybindCollector       KeyMapping list -> KeybindEntry list
  ModMenuIntegration     optional reflective bridge to Mod Menu's public API
  PackXrayService        experimental Pack X-Ray backend prototype (simple vanilla blocks)
  UiDraw                 small drawing/text helpers (no UI framework)
  ToggleableModule       ControlModule implementation backed by a listener

src/gametest/java/com/gingewe/control/gametest/
  ControlClientGameTest  Fabric Client GameTest suite (isolated flat test world, clean + compat)
src/gametest/resources/fabric.mod.json              test mod id control-test

src/client/java/com/gingewe/control/client/mixin/
  KeyboardHandlerMixin   observes keyPress(long, int, KeyEvent) at HEAD
  KeyMappingMixin        observes KeyMapping.set(Key, boolean) at HEAD when down == true
  KeyboardInputMixin     observes KeyboardInput.tick() at HEAD (reads key.jump state)

src/client/resources/control.client.mixins.json   client mixin config
src/main/resources/fabric.mod.json, assets/control/lang/en_us.json
src/test/java/com/gingewe/control/...              JUnit 6 tests for pure logic
```

## Module lifecycle

`ControlModule` holds id, name, description, experimental flag and enabled state. `setEnabled` calls `onEnabledChanged` only when the state actually changes. `ToggleableModule` forwards that callback to a listener:

- Input Scope: listener calls `InputScopeService.setActive(enabled)`; disabling clears armed state and the last trace.
- Inspector and Quick Actions: passive flags checked by the UI.

Disabled modules do no background work. The only always-on hooks are cheap volatile/boolean checks at the top of event handlers and mixins, plus the HUD element registration that returns immediately when Input Scope is inactive.

## Input Scope

Version-specific facts verified from Loom-generated 1.21.11 sources:

- `KeyboardHandler.keyPress(long, int action, KeyEvent)` is private and runs on the client thread through `Minecraft.execute`.
- When `minecraft.screen != null`, key presses go to `Screen.keyPressed(KeyEvent)`. Fabric's `ScreenKeyboardEvents.beforeKeyPress(screen)` exposes this with a documented event, so no Screen mixin is needed.
- When `minecraft.screen == null`, Minecraft calls `KeyMapping.set(key, true)` and `KeyMapping.click(key)`, then processes bindings in `Minecraft.handleKeybinds()` on the next tick (E opens `InventoryScreen`).
- Jump is not a click binding: `KeyboardInput.tick()` reads `options.keyJump.isDown()`.

Observed stages:

| Stage | Source | When recorded |
| --- | --- | --- |
| `KEYBOARD_HANDLER` | `KeyboardHandlerMixin` | key press (action == 1) while armed |
| `GAMEPLAY_KEYMAP` | `KeyMappingMixin` | `KeyMapping.set(key, true)` while no screen is open |
| `SCREEN_INPUT` | `ScreenEvents.AFTER_INIT` + `ScreenKeyboardEvents.beforeKeyPress` | supported key reaches an open screen |
| `JUMP_INPUT` | `KeyboardInputMixin` | `options.keyJump.isDown()` in gameplay input tick |
| `INVENTORY_OPENED` | `ScreenEvents.AFTER_INIT` | `InventoryScreen` opens after a gameplay E trace |

Route rules in `InputTrace.route()`:

- Gameplay context: `KEYBOARD_HANDLER -> GAMEPLAY_KEYMAP -> JUMP_INPUT` (Space) or `INVENTORY_OPENED` (E).
- Screen context: `KEYBOARD_HANDLER -> SCREEN_INPUT`.

A stage is shown as observed only if a matching event was recorded. Missing stages show the literal detail `not observed`. No intermediate stage is added without a direct observation.

Bounds and privacy:

- Arming lasts 5 seconds (`ARM_DURATION_MS`), expired by `InputScopeService.tick` and on key press.
- A trace started inside the armed window may collect follow-up stages for at most 1 second (`TRACE_GRACE_MS`).
- Only the last test is held, in memory, capped at 32 events (`MAX_EVENTS`); duplicate stages are stored once.
- Supported keys only: GLFW codes 32 (Space) and 69 (E).
- Text-entry screens (`TextEntryGuard`: ChatScreen, InBedChatScreen, sign/book edit screens, a screen containing EditBox/AbstractTextAreaWidget, or focused RecipeBookComponent for the nested inventory recipe-book search) disarm tracing and clear a pending trace. `InputScopeService` also disarms and clears even if the armed window ended between focusing the field and the next key.
- `charTyped` is never hooked. No character strings, chat, passwords or OS-wide input are read.

## Control Home UI

Native `GuiGraphics` rendering only: no browser, Electron, PolyCompose or extra UI library.

- Background: flat dark gradient; panels use a 2-step rounded corner helper (`UiDraw`).
- Sidebar: page list, version, `MC <version>` label, experimental label.
- Content header: page title/subtitle and a native `EditBox` search field on searchable pages. A custom placeholder is drawn only while the search field is empty and unfocused so it never overlaps the vanilla caret.
- Layout adapts to logical resolution (427x240 common at 854x480 scale 2 and 1280x720 automatic scale 3): lower two-column thresholds, bottom-up Modules detail controls, badge wrapping, compact Settings/About text and dynamic footer hint.
- Lists support mouse click, mouse wheel, keyboard Up/Down, Enter activation and automatic scroll-to-selection.
- `ControlHomeScreen` rebuilds its caches only on open, page switch, search change, toggle or rebind, not every frame.
- Rebinding captures the next key press in `keyPressed`, applies it to the matching `KeyMapping`, calls `KeyMapping.resetMapping()` so vanilla click dispatch uses the new key, and saves config.
- External hotkey changes made in vanilla Controls are detected on tick and copied back to `control.json`.

The screen captures `previousScreen` (the screen open before Control Home) for Inspector. Control Home itself disarms Input Scope.

## Inspector

- `ScreenInspector` walks `screen.children()` (bounded depth 4, max 64 widgets) and collects `AbstractWidget` type, label and bounds.
- `ModSourceResolver` maps a class file URL (jar or directory) to a Fabric mod origin path; unmatched classes are reported honestly as not matched.
- `KeybindCollector` reads `options.keyMappings` and builds `KeybindEntry` records with name, category, category id, bound key name and display text.
- `KeybindInspector` groups bound, non-context-only mappings by key name and reports groups with two or more entries; it also provides case-insensitive filtering. Context-only categories (`minecraft:debug` requiring F3, `minecraft:spectator`) are excluded because the same key is not active in normal gameplay. The Inspector computes conflicts from the filtered visible list so a search does not show stale counts.

## Fabric Client GameTest

`build.gradle` configures `fabricApi.configureTests` with `createSourceSet = true`, `modId = "control-test"`, `enableGameTests = false`, `enableClientGameTests = true`, `eula = true`, `clearRunDirectory = true`, `username = "Player0"`. `ControlClientGameTest.runTest` creates isolated flat worlds through Fabric's test world builder, drives real input via `TestInput`, inspects live client state through `runOnClient`/`computeOnClient`, and saves screenshots with `TestScreenshotOptions` outside the cleared run directory (`artifacts/phase2/screenshots` or `artifacts/phase2/compat-screenshots` when optional mods are loaded). `clearGameTestConfig` (a Gradle `Delete` task) removes stale test `config/control.json` before each run without touching the normal client. The optional `-PcontrolCompatMods` property adds verified Modrinth mods only for compatibility runs.

## Pack X-Ray prototype

`PackXrayService` is an on-demand backend prototype: `inspectResource` combines `ResourceManager.getResource` (winner) with `getResourceStack` (all candidates) and maps pack ids to `PackRepository` titles; `inspectBlock` checks `BuiltInRegistries.BLOCK`, derives `models/block/<path>.json`, reads the winning model JSON and resolves referenced `textures/<path>.png` stacks. No UI, no render/tick calls. Details and limitations: `PACK_XRAY.md`. Performance Lab architecture is design-only in `PERFORMANCE_LAB.md`.

## Quick Actions

`QuickActionRegistry` stores explicitly registered `ActionSpec` + `Runnable` entries with unique ids. Handlers close over client screens only (vanilla options screens, Control pages, clipboard copy, trace clear, optional Mod Menu config screens). The palette also searches keybinds and installed mod metadata as read-only results, capped at 8 per group.

## Optional Mod Menu integration

`ModMenuIntegration` checks `FabricLoader.isModLoaded("modmenu")` and, only then, resolves three public methods of Mod Menu 17.x via reflection:

- `ModMenuApi.createModsScreen(Screen)`
- `ModMenu.hasConfigScreen(String)`
- `ModMenu.getConfigScreen(String, Screen)`

This keeps Control independent of any specific Mod Menu or mapping version and avoids adding a runtime dependency.

## Configuration persistence

- Path: `<Fabric config dir>/control.json`.
- `ControlConfig.CURRENT_VERSION = 1`; fields: hotkeys (defaults Control Home `key.keyboard.h`, Input Scope arm `key.keyboard.i`), module flags (`inputScopeEnabled=false`, `inspectorEnabled=true`, `quickActionsEnabled=true`). Existing files keep their stored hotkeys; Control Home default changed from `O` to avoid Iris's default `O`.
- `ConfigStore.load` returns defaults when missing, repairs invalid field values, and recovers from malformed JSON, empty files or newer config versions by copying the original to `control.json.corrupt` and returning defaults.
- `ConfigStore.save` writes to `control.json.tmp` then moves with `ATOMIC_MOVE` when supported, falling back to a normal replace move. Saves run after each change and on client stop.

## Build and version notes

- Loom plugin `net.fabricmc.fabric-loom-remap` 1.17.21 (1.21.11 is obfuscated). Loom 1.18+ requires a Java 25 Gradle JVM, so 1.17.21 is the newest line that runs on Java 21.
- Gradle wrapper 9.8.2, Fabric Loader 0.20.1, Fabric API 0.141.7+1.21.11, official Mojang mappings via `loom.officialMojangMappings()`.
- `splitEnvironmentSourceSets()` is used: only the client entrypoint exists; `fabric.mod.json` declares `environment: client`.
- Loom 1.17 remaps mixin annotations directly in the production JAR. Verified in `control-0.1.1-alpha.jar` (same client code as 0.1.0-alpha): `KeyboardHandlerMixin` targets `net/minecraft/class_309` / `method_1466`, `KeyMappingMixin` targets `net/minecraft/class_3675$class_306` / `method_1416`.
- `withSourcesJar()` is intentionally disabled. A sources JAR contains `fabric.mod.json` and mixin configs but no compiled classes, so Fabric Loader registers it as a broken mod and crashes during Mixin `PREPARE`. Only `build/libs/control-<version>.jar` (the remapped production JAR) is installable. `ProductionJarPackagingTest` (3 unit tests, run after `remapJar`) verifies the JAR contains all declared mixin classes, has an expanded version and client entrypoint, contains no `.java` files, and that `build/libs` contains no `-sources.jar` or `-dev.jar`.
