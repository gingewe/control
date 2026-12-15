# Control

Control is a standalone, client-side Minecraft Java Edition utility suite for Fabric, inspired by Microsoft PowerToys, OneConfig and Hotwire. It gives players a single, fast place to toggle and configure small utilities without replacing the game client.

- Mod ID: `control`
- Version: `0.1.1-alpha`
- Java package: `com.gingewe.control`
- Target: Minecraft `1.21.11` (Fabric), Java 21, official Mojang mappings
- License: MIT
- Environment: client only, no server installation required

## Alpha features

### Control Home

A native Minecraft-rendered, dark, compact interface with a sidebar, search, module list, descriptions, enable/disable controls and keyboard navigation.

Pages: **Modules**, **Inspector**, **Quick Actions**, **Settings**, **About**.

Default hotkey: `H` opens Control Home in gameplay (rebindable). `H` replaces the earlier `O` default to avoid a clash with Iris's default Shaderpack Selection Screen key. Existing `config/control.json` files keep their stored hotkey; change it in Settings or delete the file to get the new default.

### Input Scope (experimental, disabled by default)

Input Scope shows where a key press is observed to travel in Minecraft 1.21.11.

- Default hotkey: `I` arms tracing for 5 seconds.
- Supported keys/actions: `Space` (Jump) and `E` (Inventory).
- Shows a bounded overlay with observed stages and explicit "not observed" stages.
- Admits different observed routes in gameplay and in the inventory screen.
- Text-entry screens (including nested recipe-book focus) immediately disarm tracing and drop a pending trace.
- Records only key labels, screen class names and stage facts. It never records characters, chat, passwords or OS-wide input.
- Never cancels, remaps, duplicates or synthesizes input.

**Status:** covered by pure-Java unit tests (15) and verified in-game by Fabric Client GameTest checks on 2026-12-15 (clean Fabric and compatibility runs). Tracing stays disabled by default and labelled Experimental until a human manual pass and product decision. See `TESTING.md`.

### Inspector

- Shows the screen that was open before Control Home: title, class, reliably resolved source mod and supported standard widgets.
- Lists registered key mappings and highlights overlapping keybinds. Vanilla debug (F3) and spectator-only bindings are not counted as gameplay conflicts.
- Opens Mod Menu's mod list through Mod Menu's documented API when Mod Menu is installed.
- Source ownership is resolved by matching class file locations to mod origins, never by guessing from package names or identifier prefixes.

### Quick Actions

A searchable command palette for:

- Control pages and local utility actions (copy version info, clear Input Scope trace).
- Vanilla settings screens (Options, Video, Sound, Controls, Key Binds, Mouse, Accessibility, Chat, Skin Customization).
- Registered keybinds (opens Inspector filtered to the match).
- Installed mod metadata; opens a mod's config screen through Mod Menu when available.

It cannot run shell commands or arbitrary server commands.

### Configuration

- Local config file: `config/control.json` in the Fabric config directory.
- Config versioning, safe defaults, atomic save where supported.
- Malformed or newer files are backed up as `control.json.corrupt` and replaced with defaults.
- Rebindable Control Home and Input Scope hotkeys.

## Build and run

Windows PowerShell or cmd:

```bat
gradlew.bat build
gradlew.bat runClient
```

Git Bash:

```bash
./gradlew build
./gradlew test
./gradlew runClientGameTest
./gradlew runClientGameTest -PcontrolCompatMods
./gradlew runClient
```

The Gradle runtime must be a Java 21 JVM. The built mod targets Java 21.

The alpha JAR is written to `build/libs/control-0.1.1-alpha.jar`. Install only this file in your Minecraft `mods` folder. The build no longer produces a `-sources.jar`: earlier `-sources.jar` files contain `fabric.mod.json` and mixin configs without compiled classes, so Fabric Loader treats them as a broken mod and crashes during Mixin `PREPARE` (`KeyboardHandlerMixin ... was not found`).

`./gradlew test` runs 33 unit tests, including `ProductionJarPackagingTest`, which checks the real remapped production JAR for all declared mixin classes, an expanded version, no `.java` entries and no `-sources.jar` or `-dev.jar` in `build/libs`.

`runClientGameTest` runs the real client in an isolated flat test world (`build/run/clientGameTest`) with 218 automated checks in clean Fabric. `-PcontrolCompatMods` enables an optional isolated compatibility run with Sodium, Iris, ImmediatelyFast and Mod Menu (221 checks). Both write screenshots to `artifacts/phase2/` (local test evidence, not tracked in Git). No client/gameplay code changed in 0.1.1-alpha; see `TESTING.md` for the separate isolated production JAR startup verification against the full OneClient 1.21.11 mod set.

## Keyboard controls in Control Home

- Type to search the current page.
- `Tab` switches focus between search and the list.
- `Up` / `Down` moves the selection.
- `Enter` toggles the selected module or runs the selected action.
- `Left` / `Right` switches sidebar pages when the list has focus.
- `Esc` closes Control Home (or cancels a hotkey rebind).

## Documentation

- `ARCHITECTURE.md` — code layout and technical contracts
- `DEVELOPMENT.md` — environment, commands and workflow
- `TESTING.md` — automated results and remaining manual checks
- `COMPATIBILITY.md` — verified versions and mod compatibility results
- `SECURITY.md` — privacy and safety model
- `PACK_XRAY.md` — Pack X-Ray research and experimental prototype
- `PERFORMANCE_LAB.md` — Performance Lab measurement architecture design
- `ROADMAP.md`, `BACKLOG.md` — planned work and known gaps
- `CHANGELOG.md` — milestone history
- `THIRD_PARTY_NOTICES.md` — dependencies and licenses
- `AGENTS.md` — instructions for coding agents
- `HANDOFF.md` — current state for the next session
- `artifacts/phase2/README.md` — local screenshots, logs and evidence index (generated by GameTest runs; not tracked in Git)
