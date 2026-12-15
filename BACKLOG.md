# Backlog

## Pending verification (highest priority)

- Run the manual checklist in `TESTING.md` in a disposable world: Input Scope gameplay/inventory routes, text-entry privacy, auto-disarm, overlay visibility, unchanged input behavior.
- Check Control Home visually at multiple GUI scales and window sizes; fix layout/overflow issues and capture screenshots.
- Verify `KeyboardInputMixin` applies after joining a world (title screen does not load `KeyboardInput`).
- Test clean Fabric, Sodium, Iris, ImmediatelyFast, Mod Menu and OneClient.
- Test world join/disconnect, resource reload, and config persistence across restarts in game.
- Verify Quick Actions vanilla screens and feedback messages, and Mod Menu config screen opening.

## Known limitations / follow-ups

- Inspector inspects only the screen open before Control Home, not arbitrary HUD elements. Universal HUD inspection remains a research task.
- Inspector widget list is bounded to 64 widgets and depth 4; deeply nested custom containers may show fewer entries.
- Mod source resolution reports "Not matched to an installed mod" when a class file is not inside a mod origin path (for example some dev/classpath setups or generated classes).
- OneClient detection uses mod id `oneclient`; confirm the real mod id and API before advertising it.
- Input Scope supports only Space (jump) and E (inventory). More actions need verified observation points and tests.
- Mod Menu integration relies on public methods discovered by name via reflection; verify against the installed Mod Menu 17.x build and add graceful messaging if signatures differ.
- Quick Actions palette lists keybind/mod search results capped at 8 each; add pagination only if needed.
- Hotkey rebinding captures keyboard keys only; rebinding to mouse buttons from Control Home is not supported (vanilla Controls can still assign them and Control will sync the binding on tick).
- No localization beyond `en_us.json`.
- Dev auth Realms errors appear in offline `runClient` logs; expected and unrelated to Control.

## Deferred scope (not this milestone)

- Pack X-Ray, Performance Lab, Placement Spotlight, String Lens, Sound Lab, Pin, Profiles.
- Velocity optimizer research/implementation.
- Minecraft 26.x port.
