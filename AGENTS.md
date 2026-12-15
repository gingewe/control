# Control — Project Instructions

Control: standalone Minecraft Java Edition utility suite (Fabric) inspired by PowerToys, OneConfig and Hotwire.
Target: Minecraft 1.21.11 (obfuscated release) with Fabric, Java 21, official Mojang mappings. Future 26.1+ support uses unobfuscated releases (Loom plugin `net.fabricmc.fabric-loom`, no mappings, `implementation` not `modImplementation`); do not implement a port prematurely. Details: `~/.agents/memory/research/2026-12-15-fabric-versioning.md`.

## State (2026-12-15)

- Alpha `0.1.0-alpha` implemented: Input Scope prototype (experimental, disabled by default), Control Home, Inspector, Quick Actions, config persistence, optional Mod Menu integration, tests and docs.
- Build/test commands (verified):
  - Git Bash: `./gradlew build`, `./gradlew test`, `./gradlew runClient`, `./gradlew genSources`
  - Windows cmd/PowerShell: `gradlew.bat build`, `gradlew.bat test`, `gradlew.bat runClient`
- Build stack: Gradle wrapper 9.8.2, Loom 1.17.21 (`net.fabricmc.fabric-loom-remap`), Loader 0.20.1, Fabric API 0.141.7+1.21.11, JUnit Jupiter 6.1.3. Loom 1.18+ needs a Java 25 Gradle JVM; keep Loom 1.17.21 with Java 21 unless Java 25 is adopted.
- JAR output: `build/libs/control-0.1.0-alpha.jar`.
- Runtime status: dev client reaches title screen without mixin errors; Input Scope gameplay/inventory routes, UI visuals and mod compatibility checks are still PENDING manual verification (see `TESTING.md`).

## Rules

- Read `HANDOFF.md` first if it exists, then `.agents/memory/MEMORY.md`.
- Load skills only when relevant: `minecraft-fabric-mod`, `minecraft-perf`, `minecraft-testing` for mod work.
- Verify Minecraft/Fabric/Mixin APIs against the project's mappings and generated 1.21.11 sources. Never guess. 1.21.11 input uses `KeyEvent`/`MouseButtonEvent` records and `Screen.keyPressed(KeyEvent)`.
- Client-only code stays in the client source set (`src/client/java`). Pure Java logic stays in `src/main/java` with no Minecraft imports and gets unit tests in `src/test/java`.
- Keep features modular and toggleable. Disabled modules must not do background work. Preserve Sodium/Iris compatibility; use Fabric events before mixins.
- Mixins must stay narrow and non-canceling unless explicitly justified; check target descriptors against generated sources and confirm production JAR remapping to intermediary.
- Input Scope privacy rules are non-negotiable: trace only while explicitly armed, auto-disarm after 5 s, last test only and bounded, text-entry screens disarm and drop pending traces, never record characters/chat/passwords/OS-wide input, never cancel/remap/duplicate input.
- Keep Input Scope experimental and disabled by default until the manual runtime gate in `TESTING.md` passes live.
- Verify changes: `./gradlew build` (compiles and runs tests), `runClient` log check for mixin errors when client behavior changes.
- Do not run commands that publish (Modrinth) or deploy without the user's approval.
- Git: development on branch `dev`; push verified checkpoints only to the authorized remote `origin` (`https://github.com/gingewe/control.git`) on `dev`. Never push to `main`, force-push, or commit local memory/caches (`.agents/memory/`, `.serena/`, `run/`, build outputs are ignored).
- After meaningful work: update `.agents/memory/MEMORY.md` (local, untracked) and `HANDOFF.md`, plus truthful docs (`TESTING.md`, `COMPATIBILITY.md`, `CHANGELOG.md`).
- Follow the global rules in `~/.AGENTS.md`.
