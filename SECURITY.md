# Security and Privacy

Control is a client-side utility mod with no accounts, no telemetry, no backend and no paid APIs. It does not collect or transmit data.

## Input Scope privacy model

Input Scope is the only feature that observes input. Its safeguards are enforced in `InputScopeService` (pure Java) and `TextEntryGuard` (client):

- Tracing only starts after the user explicitly arms it with the hotkey.
- Arming expires automatically after 5 seconds; later keys are ignored.
- Only two supported keys are observed: Space (GLFW 32) and E (GLFW 69). Other keys are ignored and not stored. `F` and `Q` are listed as action-only route steps, not instrumented.
- Text-entry screens stop tracing immediately and clear a pending trace, including when a nested text field (inventory recipe-book search) receives focus without another key event. Detection is conservative: chat, bed chat, sign edit, book edit, book sign, any screen containing an `EditBox` or `AbstractTextAreaWidget`, or a focused `RecipeBookComponent`.
- `charTyped` is never hooked. Character strings, chat messages, passwords, clipboard content and OS-wide keyboard input are never read or stored.
- Stored memory is the last test only, in RAM, capped at 32 events; there is no file persistence of traces.
- Observed stages contain only key labels, stage names, screen class simple names and short fixed details.
- Input is never cancelled, remapped, duplicated or synthesized. Mixins do not cancel callbacks.

## Other data handling

- Configuration is stored locally at `<config dir>/control.json`. It contains only hotkey names, module toggles, accent key, reduced-motion flag and config version. Malformed, empty, oversized (over 256 KB) or unsupported files are copied to `control.json.corrupt` locally and replaced with safe defaults. Saves use a validated atomic temp-file replace.
- `/control` is a local client command; it does not execute shell or server commands. Quick Actions cannot execute shell commands, server commands or arbitrary code; only explicitly registered local handlers run.
- Clipboard use is limited to explicit local actions: copy Control version info, copy support report, copy performance diagnostics. No clipboard content is read.
- Installed mod metadata (mod ids, names, versions) is read locally through Fabric Loader for display/search/comparison only.
- Pack X-Ray reads local resource-pack JSON/PNG files on demand in memory only. Texture previews are created through `NativeImage`/`DynamicTexture` with size limits (4 MB file / PNG IHDR dimension check before decode / 512 px display max) and a bounded 24-entry LRU cache, and are released on eviction, resource reload and client shutdown. It never reads world chunks beyond the block under the crosshair, never reveals hidden world information, performs no network access and writes no resource contents to disk.
- Performance Lab is opt-in and disabled by default. It records only local aggregate timing/memory samples in bounded buffers, local benchmark sessions (`config/control-benchmarks.json`, max 12, atomic), environment labels (renderer/backend/vendor/version, Java/OS/window/scale/graphics preset), detected optimization mod names/versions and local compatibility caution text. Diagnostic export includes aggregate timing, environment labels, optimization mod names and local sessions; it explicitly excludes player names, server addresses, world names, chat, tokens and filesystem paths. No upload happens.
- Change Receipt stores a local baseline (`config/control-baseline.json`, 1 MB cap and atomic save) of mod metadata, supported Minecraft client options and environment labels. Malformed, empty or future-schema baseline files are rejected, backed up as `.corrupt`, and never rewritten; the UI shows a recovery notice until a new baseline is saved. The support report is sanitized (no paths, player/server/world/chat/token data), makes no causal crash claim and is only copied to the clipboard when the user presses the copy button. Control never installs, deletes or rolls back mods.
- Launcher and modpack identity are shown as Unknown; Control does not guess a mod id or inspect launcher files.

## Command execution limits

- Quick Actions cannot execute shell commands, server commands or arbitrary code. Only explicitly registered local handlers run.
- Mod config screens are opened only through Mod Menu's public methods when Mod Menu is installed. If the call fails, Control shows a message and changes nothing. Verified with Mod Menu's Mods screen and Iris's config screen in an isolated compat test.
- Control never changes graphics settings automatically.

## Reflection and dependencies

- One narrow reflective bridge exists in `ModMenuIntegration`, limited to three public Mod Menu methods and only attempted when Mod Menu is loaded. This avoids compile-time coupling to a specific Mod Menu or mapping version.
- Fabric API remains the only additional required runtime dependency. Gson ships with Minecraft 1.21.11 (declared explicitly for tests/build) and test-only JUnit is not bundled. Mod Menu, Sodium, Iris, ImmediatelyFast, Hotwire, OneConfig, Polydium and Kotlin are optional; none are bundled or required. No native libraries or downloaded executable extensions are added.

## Reporting

This is a local alpha project. Report security or privacy issues to the repository owner privately before public disclosure.
