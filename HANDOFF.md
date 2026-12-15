# Handoff — Control

Updated: 2026-12-15 by Freebuff (0.1.1-alpha startup packaging fix)

## Objective

Resolve the reported OneClient 1.21.11 startup crash while preserving the existing Phase 2 checkpoint: verify the packaged production JAR, mixin configuration, remapping, class visibility and early initialization; test the actual remapped production JAR in an isolated client; investigate compatibility with AsyncLogger and Polydium; apply the smallest verified fix, add regression tests, produce Control `0.1.1-alpha`, update the handoff and commit locally. Do not remove required functionality or force-disable other mods.

## Completed work (0.1.1-alpha startup fix)

- **Root cause found and reproduced**: the reported crash occurs when `build/libs/control-0.1.0-alpha-sources.jar` is installed. That sources JAR contained `fabric.mod.json`, `control.client.mixins.json`, assets and `.java` sources, but **no `.class` files**. Fabric Loader registered it as mod `control` with literal `${version}`, and Mixin failed during `PREPARE` with `InvalidMixinException: The specified mixin 'com.gingewe.control.client.mixin.KeyboardHandlerMixin' was not found` / `FAILED during PREPARE`. Reproduced exactly with the old sources JAR in an isolated Fabric Loader 0.20.1 production launch, both clean and with the full OneClient `v2.0.682` 1.21.11 mod set. The old production JAR `control-0.1.0-alpha.jar` started normally in the same environment.
- **Packaged JAR verified**: the production JAR contains `KeyboardHandlerMixin.class`, `KeyboardInputMixin.class`, `KeyMappingMixin.class`, `control.client.mixins.json` and `fabric.mod.json`; all three mixins are listed in `control.client.mixins.json` (`required: true`, `JAVA_21`); manifest has `Fabric-Jar-Type: classes`, `Fabric-Mapping-Namespace: intermediary`, `Fabric-Loom-Mixin-Remap-Type: static`, `Fabric-Loom-Client-Only-Entries` listing client classes/mixin config, `Fabric-Loom-Version: 1.17.21`, `Fabric-Loader-Version: 0.20.1`. No class-loading, remapping, visibility, or early-init defect was found in the production artifact.
- **AsyncLogger and Polydium compatibility investigated**: source/load-order review found no Control conflict or need to disable either mod. In the isolated production launch with the full OneClient mod set, AsyncLogger `2.2.3` configured its context (`Successfully configured async logger context`) and Polydium `1.4.43` loaded; the client reached `Sound engine started` with no Control mixin errors. The reported secondary errors (AsyncLogger, Sodium, LWJGL `MemoryStack`/`WindowsLibrary`, Polydium `EarlyVulkanPreLaunch`) did not appear in these isolated runs and are not explained by Control's production JAR; if they persist on the user's machine after replacing the JAR, investigate separately with that machine's log.
- **Smallest fix**: removed `java.withSourcesJar()` from `build.gradle` and added a comment explaining why. `build/libs` now contains only the installable remapped production JAR; no `-sources.jar` is produced. No client/gameplay code changed, no features removed, no mods force-disabled.
- **Regression tests**: added `src/test/java/com/gingewe/control/packaging/ProductionJarPackagingTest.java` (3 tests) and made Gradle `test` depend on `remapJar` with `control.productionJar`/`control.expectedVersion` system properties. Tests inspect the real remapped JAR for expanded `fabric.mod.json` version and client entrypoint class, all declared mixin classes present (3 mixins), no `.java` entries, and no `-sources.jar` or `-dev.jar` in `build/libs`. `./gradlew build` runs them.
- **Version and docs**: bumped `gradle.properties` to `0.1.1-alpha` (`fabric.mod.json` expands to `0.1.1-alpha`); updated `README.md`, `CHANGELOG.md`, `TESTING.md`, `COMPATIBILITY.md`, `ARCHITECTURE.md`, `DEVELOPMENT.md`, `AGENTS.md`, `ROADMAP.md`, this handoff and local `.agents/memory/MEMORY.md`.

## Build and test results

- **Unit/build**: `./gradlew build --console=plain` → **exit 0, BUILD SUCCESSFUL**; **33 tests, 0 failures, 0 errors, 0 skipped** (`ConfigStoreTest` 7, `InputScopeServiceTest` 15, `KeybindInspectorTest` 4, `QuickActionRegistryTest` 2, `ModuleRegistryTest` 2, new `ProductionJarPackagingTest` 3).
- **Production JAR**: `build/libs/control-0.1.1-alpha.jar` (97,264 bytes); `build/libs` contains only this JAR. `jar tf` shows all three mixin classes and `control.client.mixins.json`; no `.java` entries (62 entries total). `build/devlibs/control-0.1.1-alpha-dev.jar` exists as a Gradle dev artifact only; do not install it.
- **Isolated production launch — clean**: real remapped `control-0.1.1-alpha.jar` + Fabric API `0.141.7+1.21.11` in an isolated Fabric Loader 0.20.1 `KnotClient` launch with official Minecraft 1.21.11 client + intermediary mappings → **STARTUP_OK**, 49 loaded mods, `Sound engine started`, no Control mixin errors.
- **Isolated production launch — full OneClient `v2.0.682` 1.21.11 mod set**: 147 Modrinth mods downloaded (including Polydium `1.4.43`, AsyncLogger `2.2.3`, Sodium `0.8.15`, Iris `1.10.8`, OneConfig `1.12.0`, fabric-language-kotlin `1.14.4`) + `control-0.1.1-alpha.jar` → **STARTUP_OK**, 408 loaded mods (including nested Fabric API modules), AsyncLogger configured, `Sound engine started`, no `InvalidMixinException`/`Mixin prepare for mod control failed`/`FAILED during PREPARE`/`MixinApplyError`. OneClient's own log reported `External mods (2): ... control 0.1.1-alpha (control-0.1.1-alpha.jar)`, confirming Control loaded through OneClient's external-mod path; the modpack had no overrides.
- **Old sources JAR reproduction**: `control-0.1.0-alpha-sources.jar` → exact reported crash in both clean (49 mods) and full OneClient (408 mods) setups. Local logs (contain local Windows paths; untracked) are under `artifacts/phase3/logs/`.
- **Phase 2 Fabric Client GameTest**: clean 218 checks / compat 221 checks (56 screenshots in `artifacts/phase2/`) remain the recorded Phase 2 results. They were **not rerun** for 0.1.1-alpha because no client/gameplay code changed; production JAR startup was verified directly instead.

## Changed files (main areas)

- Build/version: `build.gradle` (sources JAR disabled; test depends on `remapJar` and passes production JAR properties), `gradle.properties` (`version=0.1.1-alpha`).
- Tests: new `src/test/java/com/gingewe/control/packaging/ProductionJarPackagingTest.java`.
- Docs: `HANDOFF.md`, `CHANGELOG.md`, `TESTING.md`, `COMPATIBILITY.md`, `README.md`, `DEVELOPMENT.md`, `ARCHITECTURE.md`, `AGENTS.md`, `ROADMAP.md`; local `.agents/memory/MEMORY.md`.
- Pre-existing unrelated local files preserved and not committed: unstaged `.gitignore` modification and untracked `tools/`.

## Decisions

- Only `build/libs/control-0.1.1-alpha.jar` is installable. `withSourcesJar()` stays disabled to prevent accidentally loading a sources JAR as a broken mod; `ProductionJarPackagingTest` guards the packaging contract.
- Do not disable AsyncLogger, Polydium, Sodium, Iris or any OneClient mod to hide errors; the production JAR already starts with the full OneClient mod set.
- Phase 2 functionality, Input Scope experimental/disabled-by-default status and hotkeys (`H` Control Home, `I` Input Scope arm) are unchanged.

## Git state

- Branch: `dev`; remote `origin` = `https://github.com/gingewe/control.git`. Rewritten clean history: the two original development commits (`b07e30f`, `6ac6024`), one consolidated documentation commit (`fc79a2c`), and the rewritten `0.1.1-alpha` fix commit (current `dev` tip). An approved force-with-lease push replaces old `origin/dev` (`e20f374`) with this clean history.
- Repository-local Git identity: `gingewe <298371868+gingewe@users.noreply.github.com>`; global Git settings unchanged.
- The private email disclosure was removed from reachable `dev` history by consolidating the three documentation commits after `6ac6024` into `fc79a2c`; verified all commits reachable from `dev` contain no unexpected email addresses. Old `996d2c2` is not reachable from the rewritten branch; never print the private address.
- Generated `artifacts/phase2/` and `artifacts/phase3/` evidence is local only (excluded via `.git/info/exclude`); logs contain local Windows paths and are not committed.
- Pre-existing `.gitignore` modification and untracked `tools/` files were not staged.

## Remaining limitations / open problems

- User must install `build/libs/control-0.1.1-alpha.jar` in OneClient and remove any `control-*-sources.jar` from the `mods` folder. The personal OneClient installation, OneClient launcher/account features and interactive gameplay in OneClient were not tested.
- Reported secondary errors (AsyncLogger/Sodium/LWJGL WindowsLibrary/Polydium EarlyVulkanPreLaunch) were not reproduced in isolated runs; if they persist after replacing the JAR, collect that machine's log and investigate separately.
- Manual/human follow-up checks listed in `TESTING.md` (normal-client visual/interactive pass, opening Mod Menu Mods screen / Iris config screen from Quick Actions, malformed config recovery UI in a live client, mouse interactions, About `oneclient` mod-id detection).
- Input Scope supports only Space and E; expanded keys remain future work.
- Inspector only inspects the screen open before Control Home; widget list bounded (64, depth 4); Mod source matching can report unmatched for dev/classpath classes.
- Pack X-Ray prototype handles only simple block path convention and direct model textures; no UI yet. Performance Lab not implemented; no performance claims made.
- No localization beyond `en_us.json`.

## Next steps

1. User: replace old `-sources.jar` with `build/libs/control-0.1.1-alpha.jar` in OneClient; confirm startup. If secondary non-Control errors persist, inspect the OneClient log separately.
2. Human review of `artifacts/phase2/` screenshots and the manual checklist in `TESTING.md`; try the built JAR in a separate normal test instance.
3. Manually open Mod Menu's Mods screen and Iris config screen from Quick Actions; test real OneClient interactive gameplay and confirm About mod-id detection.
4. Decide whether Input Scope stays disabled by default after human confirmation.
5. After Pack X-Ray research follow-up: resolve models through the client model loader, add resource-pack override test and caching, then design UI. Start Performance Lab only after finalizing the design in `PERFORMANCE_LAB.md`.

## Notes and memory pointers

- Project memory: `.agents/memory/MEMORY.md` (local, untracked).
- Artifacts/evidence index: `artifacts/phase2/README.md`; 0.1.1-alpha production launch logs in `artifacts/phase3/logs/`.
- Build/test commands: `./gradlew build`, `./gradlew test`, `./gradlew runClientGameTest`, `./gradlew runClientGameTest -PcontrolCompatMods`, `./gradlew runClient`, `./gradlew genSources`.
- Relevant skills: `minecraft-fabric-mod`, `minecraft-perf`, `rtk-token-efficiency`.
