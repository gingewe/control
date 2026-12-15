# Testing

A successful build is not proof that a feature works in game. Results below separate what actually ran from what is still manual.

## Automated checks (run 2026-12-15)

Commands (Git Bash, Windows 11):

```bash
./gradlew build --console=plain
./gradlew test compileGametestJava --console=plain
./gradlew runClientGameTest --console=plain
./gradlew runClientGameTest --console=plain -PcontrolCompatMods
```

### Unit tests — 33 tests, 0 failures, 0 errors, 0 skipped

Run by `./gradlew test`. Pure Java only; no Minecraft classes are loaded. `test` depends on `remapJar`, and `ProductionJarPackagingTest` inspects the real remapped production JAR.

| Test class | Tests | Coverage |
| --- | --- | --- |
| `ConfigStoreTest` | 7 | defaults on missing file, save/load round trip, atomic temp cleanup, malformed and empty file recovery with `.corrupt` backup, newer config version recovery, invalid hotkey sanitization, missing fields |
| `InputScopeServiceTest` | 15 | inactive/disabled behavior, gameplay Space route, gameplay E → inventory route, inventory/screen route difference, 5 s auto-disarm, expiry edge, unsupported keys, text-entry disarm + trace drop even after armed window, bounded last-test-only events, matching key filter, grace window completion, clear and re-arm |
| `KeybindInspectorTest` | 4 | overlap detection, unbound exclusion, Debug/Spectator context-only exclusion, query filtering |
| `QuickActionRegistryTest` | 2 | register/filter/run, duplicate id rejection |
| `ModuleRegistryTest` | 2 | toggle callback only on change, duplicate rejection and filtering |
| `ProductionJarPackagingTest` | 3 | remapped JAR has expanded `fabric.mod.json` version and client entrypoint class; every declared mixin class exists in the JAR (3 mixins); no `.java` entries; `build/libs` has no `-sources.jar` or `-dev.jar` |

### Production JAR isolated launch — 0.1.1-alpha (run 2026-12-15)

Method: launched the real remapped JAR with `KnotClient` (Fabric Loader 0.20.1) in isolated run directories under `build/run/productionTest/`, using the official Minecraft 1.21.11 client JAR, intermediary mappings, Fabric API `0.141.7+1.21.11` and downloaded Modrinth production mods. The dev classes/resources were removed from the Loom run classpath. The personal OneClient installation and normal `run/` client were not touched. Local logs (with local Windows paths, not tracked) are in `artifacts/phase3/logs/`.

| Setup | Mods | Result |
| --- | --- | --- |
| `control-0.1.1-alpha.jar` + Fabric API | 49 loaded mods (incl. nested Fabric API modules) | **STARTUP_OK**: reached `Sound engine started`; no Control mixin errors |
| `control-0.1.1-alpha.jar` + full OneClient `v2.0.682` 1.21.11 mod set (147 Modrinth JARs, including Polydium `1.4.43`, AsyncLogger `2.2.3`, Sodium `0.8.15`, Iris `1.10.8`, OneConfig `1.12.0`, fabric-language-kotlin `1.14.4`) | 408 loaded mods (incl. nested Fabric API modules) | **STARTUP_OK**: AsyncLogger configured (`Successfully configured async logger context`), reached `Sound engine started`; OneClient log listed `External mods (2): ... control 0.1.1-alpha (control-0.1.1-alpha.jar)`; no `InvalidMixinException`, `Mixin prepare for mod control failed`, `FAILED during PREPARE` or `MixinApplyError` |
| Older `control-0.1.0-alpha-sources.jar` (contained `fabric.mod.json`, mixin config and `.java` sources only; no `.class` files) + Fabric API | 49 loaded mods, mod `control ${version}` | **Reproduced reported crash**: `Mixin prepare for mod control failed preparing KeyboardHandlerMixin in control.client.mixins.json: InvalidMixinException The specified mixin 'com.gingewe.control.client.mixin.KeyboardHandlerMixin' was not found` / `FAILED during PREPARE` |
| Older `control-0.1.0-alpha-sources.jar` + full OneClient mod set | 408 loaded mods, mod `control ${version}` | **Same reported crash** in the full OneClient mod set |

The production JAR's `fabric.mod.json` contains `version: 0.1.1-alpha`, the client entrypoint class and all three declared mixin classes (`KeyboardHandlerMixin`, `KeyboardInputMixin`, `KeyMappingMixin`) plus `control.client.mixins.json`. `build/libs` contains only `control-0.1.1-alpha.jar` (no sources JAR). The reported secondary errors (AsyncLogger, Sodium, LWJGL `MemoryStack`/`WindowsLibrary`, Polydium `EarlyVulkanPreLaunch`) did not appear in these isolated runs; AsyncLogger and Polydium loaded and configured normally. This verifies startup only, not interactive gameplay inside OneClient.

Phase 2 Fabric Client GameTest results below (218 clean / 221 compat checks) were not rerun for 0.1.1-alpha because no client/gameplay code changed; they remain results from the 0.1.0-alpha client code base.

### Fabric Client GameTest — clean Fabric 1.21.11 instance

Command: `./gradlew runClientGameTest --console=plain` → exit code 0, **218 checks passed**, **28 screenshots** in `artifacts/phase2/screenshots/`.

The test runs the real Minecraft client in an isolated flat test world under `build/run/clientGameTest` (EULA accepted for the isolated integrated server, `clearRunDirectory = true`, test username `Player0`, test config deleted before each run). It never touches the normal `run/` client, personal worlds or a OneClient installation. Input is sent only to this isolated in-process test client through Fabric's `TestInput`.

Covered checks:

- World loads with player and level; `KeyboardInputMixin` observed in gameplay (`JUMP_INPUT` stage on Space).
- Default config and modules (Input Scope off, Inspector and Quick Actions on); Control key mappings registered (`H` Control Home, `I` Input Scope arm); default keybinds report no overlaps.
- Unchanged vanilla input: W moves the player, Space jumps.
- Control Home opens with hotkey, closes with Esc, search typing/backspace filters Modules, Tab moves focus, Up/Down selects, Enter toggles and persists Inspector, Left/Right switches pages when search is not focused.
- Inspector: previous `OptionsScreen` title/class/source/widgets, keybind count matches all registered mappings, no default overlaps, injected duplicate binding (Attack set to Use key) detected and shown, original binding restored.
- Quick Actions: default palette, search "video" → Video Settings, Enter opens it, Esc returns to Control Home with query, installed mod metadata search, keybind search → Inspector filtered by Jump, disabling module empties palette and persists, copy version action copies exact version summary to clipboard, all 9 vanilla screen actions open and return.
- Settings and About: hotkey rebind updates KeyMapping and config, feedback shown, restore persists; About page and config notice.
- Layout captures and visual inspection: 854x480 at GUI scale 1 and 2, 1280x720 at automatic scale (3× → 427x240 logical) and scale 1, 640x360 automatic (1×). Screenshots reviewed for clipping, alignment, spacing, search, lists and detail panels; issues found and fixed are listed in `CHANGELOG.md`.
- Input Scope enabled through Control Home keyboard navigation, persisted, active; arm hotkey rebind honored (old key ignored, new key arms); gameplay Space trace stages `KEYBOARD_HANDLER → GAMEPLAY_KEYMAP → JUMP_INPUT`; gameplay E trace stages `KEYBOARD_HANDLER → GAMEPLAY_KEYMAP → INVENTORY_OPENED`; overlay visible over gameplay and inventory (screenshots 12–14); inventory screen Space/E traces use `KEYBOARD_HANDLER → SCREEN_INPUT` with no gameplay stages and differ from the gameplay route; E closes inventory in vanilla and reopens it.
- Text-entry privacy: focusing the inventory recipe book (nested text field) is classified as text entry, blocks arming and records no trace; clearing focus restores normal inventory handling; opening chat via real gameplay T disarms, drops the pending trace, clears overlay; typing `testtext` goes only to the vanilla chat field and nothing is stored; a pending gameplay trace is dropped immediately when chat opens.
- Auto-disarm after 5 seconds of real time; later Space is ignored with no trace; clear-trace local action works; disabling Input Scope clears armed/trace/overlay and ignores the hotkey; re-enabling saves and activates.
- Resource reload with Control Home open and in gameplay: reload completes, Control remains loaded, Home still handled, Input Scope stays enabled, Control hotkey still opens Home after reload.
- World disconnect/title screen: returns to TitleScreen, armed state/trace/overlay cleared, title cannot arm Input Scope, screenshot 16; on-disk config verified. Reconnect in a new world: config persistence (Input Scope enabled, hotkeys restored), Input Scope arm hotkey works, E inventory route still observed, Esc returns to gameplay.
- Experimental Pack X-Ray backend prototype (`PackXrayService`): registered vanilla stone resolves model and texture candidates with one winning vanilla resource; unknown block and missing resource return empty reports.

### Fabric Client GameTest — isolated compatibility run

Command: `./gradlew runClientGameTest --console=plain -PcontrolCompatMods` → exit code 0, **221 checks passed**, **28 screenshots** in `artifacts/phase2/compat-screenshots/` (separate directory chosen automatically because optional mods are loaded).

Verified mod versions (Modrinth, Minecraft 1.21.11 Fabric):

- Sodium `0.8.15+mc1.21.11`
- Iris `1.10.8+mc1.21.11`
- ImmediatelyFast `1.14.4+1.21.11`
- Mod Menu `17.0.1` with Text Placeholder API `2.8.2+1.21.10` (Mod Menu dependency)
- Dev-run classpath note: ImmediatelyFast nests `net.lenni0451:Reflect:1.6.2` as a jar-in-jar; the optional Gradle compat configuration adds `runtimeOnly "net.lenni0451:Reflect:1.6.2"` because the nested jar was not on the dev classpath. Control does not bundle or require Reflect.

All clean-run checks pass with these mods. Additional checks: all four mods detected in the run and shown on the About screenshot; default keybind overlaps with installed mods = 0; Mod Menu integration available, `ModMenuIntegration.configurableMods()` returns `[iris]`, `ModMenuIntegration.createModsScreen(parent)` creates the Mod Menus screen object, unknown mod id is rejected, and `hasConfigScreenSafe("iris")` is true. Compatibility run screenshots 01, 03, 05, 09, 10, 16 and layout captures reviewed (see `artifacts/phase2/compat-screenshots/`).

Compatibility defect found and fixed: the original Control Home default hotkey `O` overlapped Iris's default "Shaderpack Selection Screen" (`O`). Control Home default is now `H` (Input Scope arm stays `I`). Iris defaults `R`, `K`, `O`; Sodium, ImmediatelyFast and Mod Menu add no conflicting default bindings in this run. Existing config files that already contain `key.keyboard.o` keep that user setting; use Settings or delete `config/control.json` to get the new default.

## Not covered by automated tests (manual follow-up)

These were not performed by a human in a normal client and are not claimed as passed:

| Item | Status |
| --- | --- |
| Human visual review in a normal `runClient` window (layout screenshots were reviewed, but not interactive resizing with a mouse) | Manual follow-up |
| Opening Mod Menu's Mods screen and an actual mod config screen (Iris) through Control's Quick Actions, then closing it | Manual follow-up (bridge calls verified in isolation; screen not opened in game test) |
| OneClient real installation and real mod id detection | Startup of `control-0.1.1-alpha.jar` with the full OneClient `v2.0.682` 1.21.11 mod set was verified in an isolated instance (408 loaded mods, title screen); the user's actual OneClient installation, OneClient launcher/account features and About mod-id detection remain manual |
| Malformed config recovery UI message in a live client (unit-tested; game test covers normal on-disk config and no-notice state) | Manual follow-up |
| Mouse-only interactions in Control Home (click rows, scroll wheel, sidebar hover/click) beyond keyboard/automated screen calls | Manual follow-up |
| Real resource-pack override test for Pack X-Ray (no UI yet) | Future prototype test |

## Input Scope status

Input Scope stays **experimental and disabled by default**. The automated client game tests verify the original gate criteria inside the isolated Minecraft client (gameplay Space/E routes, inventory screen route, text-entry privacy, auto-disarm, unchanged input, clean startup log). A human manual pass in a normal instance and an explicit product decision are still recommended before changing the default enablement.
