# Development

## Environment

Verified on 2026-12-15 (Windows 11, Git Bash):

- JDK: Eclipse Temurin 21.0.13.1 (the Gradle JVM must be Java 21)
- Gradle wrapper: 9.8.2 (committed wrapper; no system Gradle needed)
- Fabric Loom: 1.17.21 via plugin `net.fabricmc.fabric-loom-remap`
- Minecraft: 1.21.11 (obfuscated release)
- Mappings: official Mojang mappings (`loom.officialMojangMappings()`)
- Fabric Loader: 0.20.1
- Fabric API: 0.141.7+1.21.11
- Tests: JUnit Jupiter 6.1.3, platform launcher 6.1.3
- Gson: 2.13.2 (matches the version shipped with Minecraft 1.21.11; declared explicitly for tests)

Loom 1.18 and newer require a Java 25 Gradle JVM. Loom 1.17.21 is the newest stable line compatible with Java 21 and Gradle 9.8.2. Do not bump Loom to 1.18+ without a Java 25 Gradle runtime.

## Commands

Windows PowerShell or cmd:

```bat
gradlew.bat build
gradlew.bat test
gradlew.bat runClient
gradlew.bat genSources
```

Git Bash on Windows:

```bash
./gradlew build
./gradlew test
./gradlew runClient
./gradlew genSources
```

- `build` compiles main + client source sets, runs unit tests and remaps the production JAR to `build/libs/control-0.1.0-alpha.jar`.
- `runClient` starts a disposable development client in `run/` (ignored by Git). Logs are written to `run/logs/latest.log`.
- `genSources` decompiles the mapped 1.21.11 sources into Loom cache source JARs. Use them to verify signatures before editing mixins.

## Version-specific API notes (1.21.11, verified from generated sources)

- Input events are records: `KeyEvent(key, scancode, modifiers)` and `MouseButtonEvent(x, y, buttonInfo)`.
- `Screen.keyPressed(KeyEvent)`, `GuiEventListener.mouseClicked(MouseButtonEvent, boolean)`, `mouseScrolled(double, double, double, double)`.
- `KeyboardHandler.keyPress(long, int action, KeyEvent)` is private; the mixin targets `keyPress(JILnet/minecraft/client/input/KeyEvent;)V`.
- `KeyMapping.Category` is a registered record category (`KeyMapping.Category.MISC`).
- `KeyMapping.setKey` updates only the instance key; call `KeyMapping.resetMapping()` after changing keys so `KeyMapping.set/click` dispatch uses the new mapping.
- HUD rendering uses Fabric `HudElementRegistry.addLast(Identifier, HudElement)`; `Identifier` is `net.minecraft.resources.Identifier`.
- `Util` is `net.minecraft.util.Util`.
- Button labels and widget messages are `Component`.
- Text entry shield covers `EditBox` and `AbstractTextAreaWidget` widgets plus chat/sign/book screens.

## Repository layout

See `ARCHITECTURE.md`. Keep pure logic in `src/main/java` (no Minecraft imports) so it stays unit-testable. Client-only code stays in `src/client/java`. Mixins stay in `src/client/java/com/gingewe/control/client/mixin` and must be narrow and non-canceling unless explicitly justified.

## Workflow

- Work on branch `dev`. Authorized remote: `https://github.com/gingewe/control.git` (push `dev` only; never publish or merge to `main` without approval).
- Keep local agent memory and caches out of Git: `.agents/memory/`, `.serena/`, `.cloud-attachments/`, `.freebuff/` and `run/` are ignored.
- After meaningful work: run `./gradlew build`, check `run/logs/latest.log` when client behavior changed, update `.agents/memory/MEMORY.md` (local), `HANDOFF.md`, and the relevant docs.
- Do not commit generated JARs; they live in `build/libs/`.

## Milestone log

- 2026-12-15: Milestone A — Fabric 1.21.11 scaffold, Gradle wrapper 9.8.2, Loom 1.17.21, baseline build passed.
- 2026-12-15: Milestone B — Input Scope prototype implemented from verified 1.21.11 sources with non-canceling mixins, Fabric screen/HUD events, bounded trace logic and 14 unit tests.
- 2026-12-15: Milestone C — Control Home UI, Inspector, Quick Actions, config persistence, hotkey rebinding and unit tests completed.
- 2026-12-15: Milestone D — Production JAR built, dev client reached title screen without mixin errors, compatibility/docs updated. Manual runtime and compatibility checks remain pending (see `TESTING.md`).
