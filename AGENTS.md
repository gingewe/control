# Control — Project Instructions

Control: standalone Minecraft Java Edition utility suite (Fabric) inspired by PowerToys, OneConfig and Hotwire.
Target: Minecraft 1.21.11 (obfuscated release) with Fabric, Java 21, official Mojang mappings. Future 26.1+ support uses unobfuscated releases (Loom plugin `net.fabricmc.fabric-loom`, no mappings, `implementation` not `modImplementation`); do not implement a port prematurely. Details: `~/.agents/memory/research/2026-12-15-fabric-versioning.md`.

## State (2026-12-15, Phase 2)

- Alpha `0.1.0-alpha` implemented: Input Scope prototype (experimental, disabled by default), Control Home, Inspector, Quick Actions, config persistence, optional Mod Menu integration, tests and docs.
- Build/test commands (verified):
  - Git Bash: `./gradlew build`, `./gradlew test`, `./gradlew runClient`, `./gradlew runClientGameTest`, `./gradlew runClientGameTest -PcontrolCompatMods`, `./gradlew genSources`
  - Windows cmd/PowerShell: `gradlew.bat build`, `gradlew.bat test`, `gradlew.bat runClient`
- Build stack: Gradle wrapper 9.8.2, Loom 1.17.21 (`net.fabricmc.fabric-loom-remap`), Loader 0.20.1, Fabric API 0.141.7+1.21.11, JUnit Jupiter 6.1.3, Fabric Client GameTest API 4.3.5. Loom 1.18+ needs a Java 25 Gradle JVM; keep Loom 1.17.21 with Java 21 unless Java 25 is adopted.
- JAR output: `build/libs/control-0.1.0-alpha.jar`.
- Runtime status: **verified by automated Fabric Client GameTest** in an isolated world — clean run 218 checks, compatibility run (Sodium 0.8.15, Iris 1.10.8, ImmediatelyFast 1.14.4, Mod Menu 17.0.1) 221 checks; 30 unit tests pass; 56 local review screenshots under `artifacts/phase2/` (generated evidence, not tracked in Git).
- Manual follow-up still open: human normal-client visual/interactive pass, opening Mod Menu Mods/Iris config screens from Quick Actions, OneClient compatibility (mod id unverified), malformed config recovery UI in live client. See `TESTING.md`.
- Input Scope remains experimental and disabled by default even though automated checks pass (human manual pass/product decision pending).
- Default Control Home hotkey is `H` (Input Scope arm `I`); changed from `O` to avoid Iris's default `O`.

## Rules

- Read `HANDOFF.md` first if it exists, then `.agents/memory/MEMORY.md`.
- Load skills only when relevant: `minecraft-fabric-mod`, `minecraft-perf`, `minecraft-testing` for mod work.
- Verify Minecraft/Fabric/Mixin APIs against the project's mappings and generated 1.21.11 sources. Never guess. 1.21.11 input uses `KeyEvent`/`MouseButtonEvent` records and `Screen.keyPressed(KeyEvent)`.
- Client-only code stays in the client source set (`src/client/java`). Pure Java logic stays in `src/main/java` with no Minecraft imports and gets unit tests in `src/test/java`. Automated in-game checks live in `src/gametest` (`control-test` mod, only run through `runClientGameTest` in the isolated test world; never automate inputs against a normal client or personal installation).
- Keep features modular and toggleable. Disabled modules must not do background work. Preserve Sodium/Iris compatibility; use Fabric events before mixins.
- Mixins must stay narrow and non-canceling unless explicitly justified; check target descriptors against generated sources and confirm production JAR remapping to intermediary.
- Input Scope privacy rules are non-negotiable: trace only while explicitly armed, auto-disarm after 5 s, last test only and bounded, text-entry screens (including nested recipe-book focus) disarm and drop pending traces, never record characters/chat/passwords/OS-wide input, never cancel/remap/duplicate input.
- Keep Input Scope experimental and disabled by default until the manual human runtime pass and explicit decision; automated tests are necessary evidence but do not alone change the default.
- Verify changes: `./gradlew build` (compiles and runs tests) and `./gradlew runClientGameTest` (clean) plus `-PcontrolCompatMods` when compatibility/build/config/hotkey/UI behavior changes. Never report unperformed checks as passed.
- Do not run commands that publish (Modrinth) or deploy without the user's approval.
- Git: development on branch `dev`; push verified checkpoints only to the authorized remote `origin` (`https://github.com/gingewe/control.git`) on `dev`. Never push to `main` or force-push. Repository-local identity is `gingewe <298371868+gingewe@users.noreply.github.com>`; use it for commits and do not change global Git settings or GitHub privacy settings. Do not commit local memory/caches/generated evidence (`.agents/memory/`, `.serena/`, `run/`, `build/`, `artifacts/`; excluded locally). Committed logs must not contain local user paths or private information.
- After meaningful work: update `.agents/memory/MEMORY.md` (local, untracked) and `HANDOFF.md`, plus truthful docs (`TESTING.md`, `COMPATIBILITY.md`, `CHANGELOG.md`).
- Follow the global rules in `~/.AGENTS.md`.
