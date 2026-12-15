# Handoff — Control

Updated: 2026-12-15 by Freebuff (Phase 2)

## Objective

Continue Control 0.1.0-alpha from checkpoint `082cbb5` on branch `dev`: automate in-game verification with Fabric Client GameTest, review and fix code/compatibility issues, polish the UI with reviewed screenshots, prepare next features only after tests pass, and update docs/build/Git checkpoints.

## Completed work (Phase 2)

- **Priority 1 — Automated in-game tests**: Fabric Client GameTest set up via `fabricApi.configureTests` (`src/gametest`, test mod `control-test`, entrypoint `fabric-client-gametest`, isolated run directory `build/run/clientGameTest`, EULA accepted for isolated server, test config cleared before each run). Suite covers world load, `KeyboardInputMixin` jump observation, defaults/hotkeys, unchanged W/Space input, Control Home open/close/navigation/search, module toggles with on-disk config, Inspector (previous `OptionsScreen`, source, widgets, keybind count, default overlaps 0, injected overlap + restore), Quick Actions (filtering, Enter, return with query, mod metadata search, keybind search → Inspector, disabled state, copy version, all 9 vanilla screens), Settings hotkey rebind/restore + feedback, About, layout screenshots at five GUI/window configurations, Input Scope enable/rebind/gameplay Space + E routes/inventory screen routes/overlay, vanilla E closes inventory, recipe-book nested text-entry privacy, chat disarm/drop/no typed text, auto-disarm after 5 s real time, clear trace action, module disable/re-enable, resource reload (with Control Home open and in gameplay), title-screen cleanup, disconnect/reconnect with config persistence and route re-verification, and Pack X-Ray prototype checks.
- **Priority 2 — Code quality and compatibility**: fixed text-entry state clearing in `InputScopeService`; cleared Input Scope state when leaving a world and guarded tracing/overlay outside a world; throttled external hotkey sync; made recipe-book nested focus count as text entry; excluded Debug (F3 modifier) and Spectator context-only categories from keybind overlap reporting and computed conflicts from the filtered visible list; guarded/cached Mod Menu reflection; removed per-frame `String.format` in overlay; UI/alloc fixes in Control Home; changed Control Home default hotkey `O` → `H` after compat test revealed Iris default `O` conflict; fixed hardcoded initial `KeyMapping` default; added conditional `-PcontrolCompatMods` Gradle run and tested Sodium 0.8.15, Iris 1.10.8, ImmediatelyFast 1.14.4, Mod Menu 17.0.1 in an isolated instance.
- **Priority 3 — Interface polish**: reviewed generated screenshots and fixed all observed issues: duplicate search placeholder/caret overlap (placeholder now hidden while focused, aligned to EditBox text origin), Modules detail overflow at 427x240 (two-column threshold lowered, list width tuned, bottom-up control layout, badge moves to its own line when needed, list badge hidden on narrow rows, shorter Input Scope description), Settings/About compaction to fit at 427x240, dynamic compact footer hint, shorter sidebar labels/subtitles, ellipsized conflicts/detail text, clean feedback-free layout screenshots. 28 clean and 28 compatibility screenshots saved under `artifacts/phase2/`.
- **Priority 4 — Next feature preparation (only after tests passed)**: researched 1.21.11 resource APIs (`ResourceManager.getResource/getResourceStack/listResourceStacks`, `Resource.sourcePackId`, `PackRepository`/`Pack`, `BuiltInRegistries.BLOCK`) and implemented a small experimental backend prototype `PackXrayService` for simple vanilla blocks (validated by 5 game-test checks; no UI). Designed Performance Lab measurement architecture and benchmarking protocol in `PERFORMANCE_LAB.md`; no unfinished module added and Velocity not started.
- **Priority 5 — Documentation and packaging**: updated docs listed below, rebuilt JAR, local checkpoint on `dev` (not pushed).

## Build and test results

- Unit tests: **30 tests, 0 failures, 0 errors, 0 skipped** (`./gradlew test`).
  - `ConfigStoreTest` 7, `InputScopeServiceTest` 15, `KeybindInspectorTest` 4, `QuickActionRegistryTest` 2, `ModuleRegistryTest` 2.
- Clean Fabric Client GameTest: `./gradlew runClientGameTest --console=plain` → **exit 0, 218 checks passed**; screenshots in `artifacts/phase2/screenshots/` (28 PNGs). Log: `artifacts/phase2/logs/clean-gametest.log`.
- Compatibility Client GameTest: `./gradlew runClientGameTest --console=plain -PcontrolCompatMods` → **exit 0, 221 checks passed**; screenshots in `artifacts/phase2/compat-screenshots/` (28 PNGs). Log: `artifacts/phase2/logs/compat-gametest.log`. Verified mods: Sodium `0.8.15+mc1.21.11`, Iris `1.10.8+mc1.21.11`, ImmediatelyFast `1.14.4+1.21.11`, Mod Menu `17.0.1` (+ Text Placeholder API `2.8.2+1.21.10`; Reflect `1.6.2` added to dev runtime classpath only for ImmediatelyFast's nested jar).
- Production JAR: `build/libs/control-0.1.0-alpha.jar` (rebuilt by `./gradlew build`).
- Only expected noisy log lines in dev: offline Realms auth failures and vanilla `Illegal option value 0 for Anisotropic Filtering`. No Control mixin errors or Control exceptions in clean or compat runs.

## Changed files (main areas)

- Build: `build.gradle` (Fabric Client GameTest config, optional compat mods block, `clearGameTestConfig` task).
- GameTest mod: `src/gametest/java/com/gingewe/control/gametest/ControlClientGameTest.java`, `src/gametest/resources/fabric.mod.json`.
- Main pure Java: `src/main/java/com/gingewe/control/{config/ControlConfig.java,input/InputScopeService.java,inspector/KeybindEntry.java,inspector/KeybindInspector.java}`.
- Client: `ControlClient`, `ControlHomeScreen`, `ControlPage`, `InputScopeOverlayRenderer`, `KeybindCollector`, `ModMenuIntegration`, `TextEntryGuard`, `UiDraw`, new `PackXrayService`.
- Tests: `src/test/java/com/gingewe/control/{config/ConfigStoreTest,input/InputScopeServiceTest,inspector/KeybindInspectorTest}.java`.
- Docs: `TESTING.md`, `COMPATIBILITY.md`, `CHANGELOG.md`, `ROADMAP.md`, `BACKLOG.md`, `AGENTS.md`, `README.md`, `DEVELOPMENT.md`, `ARCHITECTURE.md`, `SECURITY.md`, `HANDOFF.md`, `.agents/memory/MEMORY.md` (local), new `PACK_XRAY.md`, `PERFORMANCE_LAB.md`, and `artifacts/phase2/README.md`.
- Pre-existing unrelated local files were preserved and not committed: `tools/runpod/*` and the local `.gitignore` modification.

## Decisions

- Target Minecraft 1.21.11, Loom 1.17.21, Java 21 (no Loom 1.18+ because Java 25 is not installed).
- Keep Input Scope **experimental and disabled by default** even though automated in-game tests pass; a human manual pass/product decision is still recommended before changing default enablement.
- Control Home default hotkey changed from `O` to `H` to avoid Iris's default `O` (Shaderpack Selection Screen). Existing `config/control.json` files keep their stored hotkey; users can rebind in Settings or delete the file for the new default. Input Scope arm default remains `I`.
- Compatibility mods are opt-in through `-PcontrolCompatMods`; Control has no new runtime/compile dependencies.
- Pack X-Ray prototype is backend-only and uses actual 1.21.11 resource APIs; no UI yet. Performance Lab is design/research only.

## Git state

- Branch: `dev`.
- Previous checkpoint: `082cbb5 feat: initialize Control 0.1.0-alpha for Minecraft 1.21.11`.
- Phase 2 checkpoint: new local commit on `dev` after this work (see `git log --oneline -3`). Local commits only; **not pushed** because GitHub still rejects the author email (GH007 private email). Do not change GitHub privacy settings or Git identity without the owner's decision.
- To push when resolved: fix the email/privacy issue or repository-local `user.email`, then `git push -u origin dev` (never force-push, never push `main`).
- Pre-existing unrelated changes (`tools/runpod/*`, `.gitignore`) were not staged.

## Remaining limitations / open problems

- Manual/human follow-up checks listed in `TESTING.md` (normal-client visual/interactive pass, opening Mod Menu Mods screen / Iris config screen from Quick Actions, OneClient compatibility and actual mod id, malformed config recovery UI in a live client, mouse interactions).
- Input Scope supports only Space and E; expanded keys remain future work.
- Inspector only inspects the screen open before Control Home; widget list bounded (64, depth 4); Mod source matching can report unmatched for dev/classpath classes.
- Pack X-Ray prototype handles only simple block path convention and direct model textures; no model-parent/blockstate resolution, caching, overlays labelling or UI.
- Performance Lab not implemented; no performance claims are made.
- No localization beyond `en_us.json`.
- Dev auth Realms errors and vanilla Anisotropic Filtering log noise appear in offline dev runs; unrelated to Control.

## Next steps

1. Human review of `artifacts/phase2/screenshots/` and `artifacts/phase2/compat-screenshots/`; try the built JAR in a separate test instance and run the manual checklist in `TESTING.md`.
2. Manually open Mod Menu's Mods screen and Iris config screen from Control's Quick Actions; test OneClient once its real mod id/API is confirmed.
3. Decide whether Input Scope should stay disabled by default after human confirmation.
4. After Pack X-Ray research follow-up: resolve models through the client model loader, add resource-pack override test and caching, then design UI.
5. Start Performance Lab implementation only after finalizing the sampler design in `PERFORMANCE_LAB.md`.

## Notes and memory pointers

- Project memory: `.agents/memory/MEMORY.md` (local, untracked).
- Artifacts/evidence index: `artifacts/phase2/README.md`.
- Build/test commands: `./gradlew build`, `./gradlew test`, `./gradlew runClientGameTest`, `./gradlew runClientGameTest -PcontrolCompatMods`, `./gradlew runClient`, `./gradlew genSources`.
- Relevant skills: `minecraft-fabric-mod`, `minecraft-perf`, `rtk-token-efficiency`.
