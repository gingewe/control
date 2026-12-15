# Security and Privacy

Control is a client-side utility mod with no accounts, no telemetry, no backend and no paid APIs. It does not collect or transmit data.

## Input Scope privacy model

Input Scope is the only feature that observes input. Its safeguards are enforced in `InputScopeService` (pure Java) and `TextEntryGuard` (client):

- Tracing only starts after the user explicitly arms it with the hotkey.
- Arming expires automatically after 5 seconds; later keys are ignored.
- Only two supported keys are observed: Space (GLFW 32) and E (GLFW 69). Other keys are ignored and not stored.
- Text-entry screens stop tracing immediately and clear a pending trace, including when a nested text field (inventory recipe-book search) receives focus. Detection is conservative: chat, bed chat, sign edit, book edit, book sign, any screen containing an `EditBox` or `AbstractTextAreaWidget`, or a focused `RecipeBookComponent`.
- `charTyped` is never hooked. Character strings, chat messages, passwords, clipboard content and OS-wide keyboard input are never read or stored.
- Stored memory is the last test only, in RAM, capped at 32 events; there is no file persistence of traces.
- Observed stages contain only key labels, stage names, screen class simple names and short fixed details.
- Input is never cancelled, remapped, duplicated or synthesized. Mixins do not cancel callbacks.

## Other data handling

- Configuration is stored locally at `<config dir>/control.json`. It contains only hotkey names, module toggles and a config version.
- Malformed or unsupported config files are copied to `control.json.corrupt` locally and replaced with safe defaults.
- Clipboard use is limited to the explicit "Copy Control version info" Quick Action, which copies versions only.
- Installed mod metadata is read locally through Fabric Loader for display/search only.
- Pack X-Ray prototype reads local resource files (model JSON candidates, texture stacks, pack ids/titles) on demand in memory only; it performs no network access and never writes resource contents to disk.

## Command execution limits

- Quick Actions cannot execute shell commands, server commands or arbitrary code. Only explicitly registered local handlers run.
- Mod config screens are opened only through Mod Menu's public methods when Mod Menu is installed. If the call fails, Control shows a message and changes nothing.

## Reflection and dependencies

- One narrow reflective bridge exists in `ModMenuIntegration`, limited to three public Mod Menu methods and only attempted when Mod Menu is loaded. This avoids compile-time coupling to a specific Mod Menu or mapping version.
- No dependencies beyond Fabric Loader, Fabric API, Gson (already shipped with Minecraft, version matched) and test-only JUnit are required. Mod Menu is optional and not bundled.

## Reporting

This is a local alpha project. Report security or privacy issues to the repository owner privately before public disclosure.
