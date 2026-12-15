# Testing

A successful build is not proof that a feature works in game. Results below separate what ran from what is still pending.

## Automated checks (run 2026-12-15)

Command: `./gradlew build --console=plain` → **BUILD SUCCESSFUL**, exit code 0.

Unit tests: **28 tests, 0 failures, 0 errors, 0 skipped** (`./gradlew test`).

| Test class | Tests | Coverage |
| --- | --- | --- |
| `ConfigStoreTest` | 7 | defaults on missing file, save/load round trip, atomic temp cleanup, malformed and empty file recovery with `.corrupt` backup, newer config version recovery, invalid hotkey sanitization, missing fields |
| `InputScopeServiceTest` | 14 | inactive/disabled behavior, gameplay Space route, gameplay E → inventory route, inventory/screen route difference, 5 s auto-disarm, expiry edge, unsupported keys, text-entry disarm + trace drop, bounded last-test-only events, matching key filter, grace window completion, clear and re-arm |
| `KeybindInspectorTest` | 3 | overlap detection, unbound exclusion, query filtering |
| `QuickActionRegistryTest` | 2 | register/filter/run, duplicate id rejection |
| `ModuleRegistryTest` | 2 | toggle callback only on change, duplicate rejection and filtering |

Pure logic is tested in `src/test/java`. Minecraft client classes are not executed by unit tests.

## Development client startup check (run 2026-12-15)

Command: `./gradlew runClient --console=plain` → client reached the title screen (`Sound engine started`, resource reload includes `control`, `control 0.1.0-alpha` in the mod list), then the process was stopped.

Observed in `run/logs/latest.log`:

- Control 0.1.0-alpha loaded as a client mod.
- No mixin apply errors and no Control warnings or exceptions.
- Expected offline dev errors only: dev auth Realms/user-properties 401 (`InvalidCredentialsException`), which are unrelated to Control.
- Production JAR mixin annotations verified remapped to intermediary targets (`class_309` / `method_1466`, `class_3675$class_306` / `method_1416`).

Not shown by this check: world startup, gameplay input paths, Control Home rendering/interaction, Inspector and Quick Actions in game. `KeyboardInputMixin` targets a class that loads when entering a world and was not exercised at the title screen.

## Manual tests — PENDING

All items below must be performed in a disposable development instance/world. None are claimed as passed.

| Test | Status |
| --- | --- |
| Clean Fabric 1.21.11 instance, no extra mods | Pending |
| Control hotkey opens Control Home in gameplay | Pending |
| Control Home layout at multiple GUI scales and window sizes (screenshots reviewed) | Pending |
| Control Home mouse + keyboard navigation (search, Up/Down, Enter, Tab, Esc) | Pending |
| Module enable/disable toggles persist and Input Scope disabled by default | Pending |
| Input Scope armed in gameplay, press Space → route shows keyboard handler, gameplay key mapping, jump input observed | Pending |
| Input Scope armed in gameplay, press E → inventory opened observed | Pending |
| Input Scope armed in inventory, press Space/E → screen input route differs, gameplay stages not observed | Pending |
| Input Scope auto-disarms after 5 seconds and ignores later keys | Pending |
| Input Scope disabled → hotkey and overlay inactive | Pending |
| Text-entry privacy: open chat, sign, book or anvil while armed → disarms, records nothing | Pending |
| Input Scope overlay visible over gameplay HUD and inventory screen | Pending |
| Input behavior unchanged (jump, inventory, movement, no duplicated keys) | Pending |
| Keybind conflict detection in Inspector matches vanilla Controls | Pending |
| Hotkey rebind in Settings persists after restart and appears in vanilla Controls | Pending |
| Config persistence after restart; malformed config recovery backs up `.corrupt` in game | Pending |
| Quick Actions: vanilla screens open and return to Control Home; keybind/mod search; copy version/clear trace feedback | Pending |
| Inspector previous-screen class, widget list and source mod for vanilla and modded screens | Pending |
| Minecraft resource reload while Control Home / Input Scope usage active | Pending |
| World join and disconnect: Input Scope disarms, no stale overlay | Pending |
| Sodium compatibility | Pending |
| Iris compatibility | Pending |
| ImmediatelyFast compatibility | Pending |
| Mod Menu integration: open mod list, open a mod config screen from Quick Actions/Inspector | Pending |
| OneClient compatibility | Pending |

## Notes for the runtime gate

Input Scope stays experimental and disabled by default until the gameplay and inventory routes are observed live in a world and the text-entry privacy test passes. Do not mark the gate passed based on compilation or unit tests.
