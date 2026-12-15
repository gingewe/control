# Control

Control is a standalone, client-side Minecraft Java Edition utility suite for Fabric, inspired by Microsoft PowerToys, OneConfig and Hotwire. It gives players a single, fast place to toggle and configure small utilities without replacing the game client.

- Mod ID: `control`
- Version: `0.1.0-alpha`
- Java package: `com.gingewe.control`
- Target: Minecraft `1.21.11` (Fabric), Java 21, official Mojang mappings
- License: MIT
- Environment: client only, no server installation required

## Alpha features

### Control Home

A native Minecraft-rendered, dark, compact interface with a sidebar, search, module list, descriptions, enable/disable controls and keyboard navigation.

Pages: **Modules**, **Inspector**, **Quick Actions**, **Settings**, **About**.

Default hotkey: `O` opens Control Home in gameplay (rebindable).

### Input Scope (experimental, disabled by default)

Input Scope shows where a key press is observed to travel in Minecraft 1.21.11.

- Default hotkey: `I` arms tracing for 5 seconds.
- Supported keys/actions: `Space` (Jump) and `E` (Inventory).
- Shows a bounded overlay with observed stages and explicit "not observed" stages.
- Admits different observed routes in gameplay and in the inventory screen.
- Text-entry screens immediately disarm tracing and drop a pending trace.
- Records only key labels, screen class names and stage facts. It never records characters, chat, passwords or OS-wide input.
- Never cancels, remaps, duplicates or synthesizes input.

**Status:** compiles and is covered by pure-Java tests. Manual runtime verification in a world is still pending, so tracing stays disabled by default and is labelled Experimental. See `TESTING.md`.

### Inspector

- Shows the screen that was open before Control Home: title, class, reliably resolved source mod and supported standard widgets.
- Lists registered key mappings and highlights overlapping keybinds.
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
./gradlew runClient
```

The Gradle runtime must be a Java 21 JVM. The built mod targets Java 21.

The alpha JAR is written to `build/libs/control-0.1.0-alpha.jar`.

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
- `TESTING.md` — automated results and pending manual checks
- `COMPATIBILITY.md` — verified versions and mod compatibility status
- `SECURITY.md` — privacy and safety model
- `ROADMAP.md`, `BACKLOG.md` — planned work and known gaps
- `CHANGELOG.md` — milestone history
- `THIRD_PARTY_NOTICES.md` — dependencies and licenses
- `AGENTS.md` — instructions for coding agents
- `HANDOFF.md` — current state for the next session
