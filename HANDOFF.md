# Handoff — Control

Updated: 2026-12-15 by Freebuff

## Objective

Deliver the Control 0.1.0-alpha utility suite for Minecraft 1.21.11 (Fabric, Java 21): Input Scope technical prototype, Control Home, Inspector, Quick Actions, resilient config persistence and tests, then record truthful status and next steps.

## Completed work

- Milestone A: Fabric 1.21.11 project scaffold with Gradle wrapper 9.8.2, Loom 1.17.21 (`fabric-loom-remap`), Loader 0.20.1, Fabric API 0.141.7+1.21.11, official Mojang mappings; baseline build passed.
- Milestone B: Input Scope prototype — pure-Java bounded trace service, 3 non-canceling client mixins, Fabric screen/HUD events, minimal overlay; 14 unit tests; disabled by default and marked experimental.
- Milestone C: Control Home native UI (Modules, Inspector, Quick Actions, Settings, About), Inspector (previous screen, widgets, source mod, keybind overlaps), Quick Actions palette (vanilla screens, keybind/mod search, local actions, Mod Menu optional integration), config persistence/recovery and hotkey rebinding; unit tests for config/inspector/actions/module logic.
- Milestone D: Production JAR built, dev client reached title screen without mixin/Control errors, documentation set and CI workflow added.

## Changed files

- Build/docs: `build.gradle`, `settings.gradle`, `gradle.properties`, `gradlew`, `gradlew.bat`, `gradle/wrapper/*`, `.gitignore`, `.gitattributes`, `LICENSE`, `.github/workflows/build.yml`, `README.md`, `AGENTS.md`, `ROADMAP.md`, `ARCHITECTURE.md`, `DEVELOPMENT.md`, `TESTING.md`, `COMPATIBILITY.md`, `SECURITY.md`, `CHANGELOG.md`, `BACKLOG.md`, `THIRD_PARTY_NOTICES.md`, `HANDOFF.md`.
- Main pure Java: `src/main/java/com/gingewe/control/{config,module,input,inspector,actions}/*`.
- Client: `src/client/java/com/gingewe/control/client/*` and `client/mixin/{KeyboardHandlerMixin,KeyMappingMixin,KeyboardInputMixin}.java`, `src/client/resources/control.client.mixins.json`.
- Resources: `src/main/resources/fabric.mod.json`, `src/main/resources/assets/control/lang/en_us.json`.
- Tests: `src/test/java/com/gingewe/control/{config/ConfigStoreTest,input/InputScopeServiceTest,inspector/KeybindInspectorTest,actions/QuickActionRegistryTest,module/ModuleRegistryTest}.java`.

## Decisions

- Target Minecraft 1.21.11 with Loom 1.17.21 (reversible with effort). Reason: only JDK 21 is installed; Loom 1.18+ requires Java 25 for the Gradle JVM.
- Official Mojang mappings, client-only entrypoint in client source set, pure logic in main source set (reversible).
- Input Scope tracing stays experimental and disabled by default until manual runtime verification passes (required by directive).
- Mod Menu integration via narrow reflection over its public API (reversible, avoids compile/mapping coupling).
- Gson 2.13.2 explicit dependency to match Minecraft and support unit tests (reversible).

## Git state

- Branch: `dev`
- Last commit: local checkpoint `feat: initialize Control 0.1.0-alpha for Minecraft 1.21.11` on `dev` (see `git log -1`)
- Remote: `origin` = `https://github.com/gingewe/control.git`; remote is still empty because push was rejected by GitHub GH007 (repository author email is marked private). `main` untouched.
- Manual step to push: make the email public or allow the private email on GitHub (https://github.com/settings/emails), or set the repository-local `user.email` to the GitHub noreply address, then run `git push -u origin dev`.
- Working tree: clean after commit; local memory/caches ignored.

## Build and test results

- Build: `./gradlew build --console=plain` → BUILD SUCCESSFUL, exit 0.
- Tests: `./gradlew test` → 28 tests, 0 failures, 0 errors, 0 skipped.
- Client: `./gradlew runClient --console=plain` → reached title screen (`Sound engine started`, resource reload includes `control`, `control 0.1.0-alpha` in mod list); no Control/mixin errors; only expected offline dev auth Realms 401 errors. Process stopped after check.
- JAR: `build/libs/control-0.1.0-alpha.jar` (90 KB); mixin annotations verified remapped to intermediary in JAR strings.
- Checks not run: manual in-world Input Scope gameplay/inventory routes, text-entry privacy live test, Control Home visual inspection/keyboard/mouse, Inspector/Quick Actions in game, config persistence restart in game, resource reload, world join/disconnect, Sodium/Iris/ImmediatelyFast/ModMenu/OneClient compatibility (all pending).

## Open problems

- Manual runtime/visual/compatibility verification not performed; Input Scope experimental gate open.
- `KeyboardInputMixin` target class loads only on world join; title-screen startup did not exercise it.
- OneClient mod id assumed `oneclient`; verify before claiming detection.
- Mod Menu reflective bridge untested against a real Mod Menu 17.x install.
- Offline dev client logs show Realms/auth 401 errors (expected in dev without credentials; unrelated to Control).

## Next steps

1. Run the manual checklist in `TESTING.md` in a disposable world; fix any defects found.
2. Review Control Home visually at multiple GUI scales/window sizes and capture screenshots.
3. Test Sodium, Iris, ImmediatelyFast, Mod Menu and OneClient compatibility; update `COMPATIBILITY.md` and `TESTING.md` truthfully.
4. Only after live route verification passes, decide whether to change Input Scope default enablement (keep experimental label until confidence).

## Notes and memory pointers

- Project memory: `.agents/memory/MEMORY.md` (local, untracked)
- Relevant skills: `minecraft-fabric-mod`, `minecraft-perf`, `rtk-token-efficiency`
- Build/test commands: `./gradlew build`, `./gradlew test`, `./gradlew runClient`, `./gradlew genSources`
