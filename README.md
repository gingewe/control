# Control

Control is a standalone, client-side Minecraft Java Edition utility suite for Fabric, inspired by Microsoft PowerToys, OneConfig and Hotwire. It gives players a single, fast place to toggle and configure small utilities without replacing the game client.

- Mod ID: `control`
- Version: `0.2.0-alpha`
- Java package: `com.gingewe.control`
- Target: Minecraft `1.21.11` (Fabric), Java 21, official Mojang mappings
- License: MIT
- Environment: client only, no server installation required

## Alpha features

Control Home is a native Minecraft-rendered, dark dashboard with an icon sidebar, global search, keyboard command palette, rounded panels, scroll indicators, custom accent colors and a reduced-motion option.

Pages: **Overview**, **Modules**, **Inspector**, **Quick Actions**, **Pack X-Ray**, **Performance Lab**, **Change Receipt**, **Settings**, **About**.

Default hotkey: `F10` opens Control Home in gameplay (rebindable). `/control` is always available as a client fallback command. Existing `config/control.json` files keep their stored hotkey; the old default `H` conflicted with Hotwire in the owner's OneClient setup and is no longer used as a default. Change it in Settings or use `/control` if your saved config still uses a conflicting key.

### Overview and global search

- Dashboard cards for modules, keybinds, environment and Performance Lab state.
- Global search from Overview (modules, actions, keybinds) with keyboard selection.
- Quick links to Inspector, Pack X-Ray, Performance Lab and Command Palette.

### Input Scope (experimental, disabled by default)

Input Scope shows where a key press is observed to travel in Minecraft 1.21.11.

- Default hotkey: `I` arms tracing for 5 seconds.
- Observed keys/actions: `Space` (Jump) and `E` (Inventory); `F` and `Q` are listed as action-only, not instrumented.
- Shows a bounded overlay with observed stages and explicit "not observed" stages.
- Admits different observed routes in gameplay and in the inventory screen.
- Text-entry screens (including nested recipe-book focus) immediately disarm tracing and drop a pending trace.
- Records only key labels, screen class names and stage facts. It never records characters, chat, passwords or OS-wide input.
- Never cancels, remaps, duplicates or synthesizes input.

### Inspector

- Shows the previous screen: title, class, reliably resolved source mod and supported standard widgets.
- Lists registered key mappings with confirmed conflicts, potential conflicts and context-separated bindings kept separate. Vanilla debug (F3) and spectator-only bindings are context-marked; debug/spectator keys sharing a normal key are potential, not confirmed.
- Resolves originating mod names from reliable metadata when available, otherwise displays Unknown.
- Search by name, category, key, category id or origin; filter All / Conflicts / Potential / Context.
- Direct rebind of one selected binding, plus suggested free keys; suggestions never change other mods' bindings automatically.
- Improved Input Scope route summary in the side panel.

### Quick Actions

A searchable command palette for:

- Control pages and local utility actions (copy version info, copy support report, copy performance diagnostics, clear Input Scope trace).
- Vanilla settings screens (Options, Video, Sound, Controls, Key Binds, Mouse, Accessibility, Chat, Skin Customization).
- Registered keybinds (opens Inspector filtered to the match).
- Installed mod metadata; opens a mod's config screen through Mod Menu when available.

It cannot run shell commands or arbitrary server commands.

### Pack X-Ray

Resource-pack inspection for the block under your crosshair (never hidden world data):

- Resolves blockstate variants (including multipart selection), model parent chains and texture variables.
- Shows winning and overridden pack candidates for blockstate, model and texture resources, with pack names.
- Loads bounded texture previews via `NativeImage` + `DynamicTexture`, released on eviction, reload and shutdown.
- Caches reports and invalidates them on resource reload (`cacheGeneration()`).
- Labels complex, missing or unsupported resources honestly in Notes; handles simple blocks first (verified with vanilla stone and grass block).

### Performance Lab (opt-in, disabled by default)

- Bounded frame-time and client-tick sampling only while enabled; disabled means no sampling.
- Current FPS, average FPS, 1% low (p99 frame time) and 5% low (p95 frame time), spike highlighting, JVM memory, and frame-time graph.
- Manual benchmark sessions with labels, local persistence (`config/control-benchmarks.json`), A/B selection and before/after comparison.
- Safe renderer/hardware info and detected optimization mods; no automatic graphics-setting changes.
- Local, privacy-reviewed diagnostic copy (aggregate timing, environment, optimization mod names and sessions; no player, server, world, chat, token or path data).

### Change Receipt

- Save a local baseline of installed mods, versions, supported Minecraft settings and environment labels (`config/control-baseline.json`).
- Compare current mods and supported settings; show added, removed, updated mods and changed settings.
- Preview and copy a sanitized support report that states observed differences without claiming a mod or setting caused a crash.
- Never installs, deletes or rolls back mods.

### Configuration

- Local config file: `config/control.json` in the Fabric config directory.
- Config versioning, safe defaults, atomic save where supported.
- Malformed or newer files are backed up as `control.json.corrupt` and replaced with defaults.
- Rebindable Control Home and Input Scope hotkeys, accent color (blue/violet/teal/amber/rose), reduced motion, and module flags (Performance Lab off by default).
- `Fabric API` remains the only additional required runtime dependency; OneConfig, PolyCompose, Kotlin, Polydium, Hotwire and Mod Menu stay optional and guarded.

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

The alpha JAR is written to `build/libs/control-0.2.0-alpha.jar`. Install only this file in your Minecraft `mods` folder. The build does not produce a `-sources.jar`: earlier `-sources.jar` files contain `fabric.mod.json` and mixin configs without compiled classes, so Fabric Loader treats them as a broken mod and crashes during Mixin `PREPARE`.

`./gradlew test` runs 52 unit tests, including `ProductionJarPackagingTest`, which checks the real remapped production JAR for all declared mixin classes, an expanded version, no `.java` entries and no `-sources.jar` or `-dev.jar` in `build/libs`.

`runClientGameTest` runs the real client in an isolated flat test world (`build/run/clientGameTest`) with 285 automated checks in clean Fabric. `-PcontrolCompatMods` enables an optional isolated compatibility run with Sodium, Iris, ImmediatelyFast and Mod Menu (288 checks). Both write 38 screenshots to `artifacts/phase4/` (local test evidence, not tracked in Git). See `TESTING.md` for isolated production JAR results, including the full OneClient 1.21.11 mod set (408 loaded mods, including Hotwire and OneConfig).

## Keyboard controls in Control Home

- Type to search the current page or global Overview search.
- `Ctrl+K` opens Quick Actions (command palette) from any page.
- `Tab` switches focus between search and the list.
- `Up` / `Down` moves the selection or scrolls scrollable pages when search is not focused.
- `Enter` activates the selected module/action or rebinds a selected keybind.
- `Left` / `Right` switches sidebar pages when search is not focused.
- `Esc` closes Control Home (or cancels a rebind / closes the palette).
- Mouse click, wheel scrolling and sidebar/page buttons are supported.

## Known limitations in 0.2.0-alpha

- Pack X-Ray is resource-pack inspection only. It cannot show final atlas stitching, animated `.mcmeta` frames, shader pack overrides or rendered output. Multipart/complex model selection is conservative and labeled.
- Performance Lab numbers are local observations only. No optimization, FPS claim or graphics-setting change is performed automatically.
- Change Receipt compares supported mod metadata and selected Minecraft options only; it does not diagnose crash causes.
- Launcher and modpack identity are shown as Unknown because Fabric does not expose reliable metadata; Control no longer guesses an OneClient mod id.
- Input Scope remains experimental and disabled by default. Only Space/E routes are instrumented; F/Q are action-only.
- Real resource-pack override tests with a custom pack and Vulkan environments were not available for this milestone.
- OneClient compatibility was verified by isolated production startup with the full mod set, not by launching the owner's personal installation.

## Documentation

- `ARCHITECTURE.md` — code layout and technical contracts
- `DEVELOPMENT.md` — environment, commands and workflow
- `TESTING.md` — automated results and remaining manual checks
- `COMPATIBILITY.md` — verified versions and mod compatibility results
- `SECURITY.md` — privacy and safety model
- `PACK_XRAY.md` — Pack X-Ray implementation and limits
- `PERFORMANCE_LAB.md` — Performance Lab architecture and status
- `ROADMAP.md`, `BACKLOG.md` — planned work and known gaps
- `CHANGELOG.md` — milestone history
- `THIRD_PARTY_NOTICES.md` — dependencies and licenses
- `AGENTS.md` — instructions for coding agents
- `HANDOFF.md` — current state for the next session
