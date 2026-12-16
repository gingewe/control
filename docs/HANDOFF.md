# Handoff — Control

Updated: 2026-12-16 by Freebuff (repository documentation cleanup)

## Current checkpoint after documentation cleanup

- Control `0.2.1-alpha` code and JAR are unchanged and preserved for owner testing (latest feature/test commit `dce20b5` on `dev`).
- Development docs moved from the repository root into `docs/`; added `docs/README.md` index and `docs/research/README.md` research summary. Root now holds the user-facing `README.md`, `LICENSE`, `CHANGELOG.md`, `SECURITY.md`, `THIRD_PARTY_NOTICES.md` and agent rules `AGENTS.md`.
- `.github/workflows/build.yml` now has read-only permissions, timeout/concurrency, an explicit production JAR packaging verification step and a named single-JAR artifact upload. Packaging check verified locally against the existing 0.2.1 JAR; successful 0.2.1 tests were not rerun for a docs-only change.
- Licensing reviewed: MIT for original Control code/assets, `LICENSE_control` packaged in the JAR, no third-party code/assets bundled, OneConfig/OneClient/Hotwire/PowerToys inspiration-only, no NoxPhone+ reuse.
- Remaining work is owner manual testing listed in `TESTING.md`; do not add a major feature before that feedback.

## Objective

Deliver Control `0.2.1-alpha` from checkpoint `4b0ac3e` on `dev` for Minecraft 1.21.11 (Fabric, Java 21): research competitors/APIs/renderers, audit and fix correctness/performance/security/UI issues, verify isolated automated tests and production startup, write separate Lens/Swift research docs, update docs/memory/handoff, scan for secrets and push normally to `dev`. Subsequent documentation cleanup organizes public docs under `docs/` and verifies CI packaging without changing the mod. No public release; owner's personal OneClient/Minecraft untouched.

## Completed work (0.2.1-alpha)

### Fixes and improvements

- **Hotkey preference and origins**: new `HotkeyPreference` makes a custom binding already saved in vanilla `options.txt` win at startup over a stale `config/control.json` value; legacy bindings preserved. New `KeybindOriginRules` keeps unknown `key.<modid>.*` keys from being mislabeled as vanilla. `KeybindOriginResolver` caches labels/sorted ids until resource reload.
- **Config/Baseline safety**: `ConfigStore` enforces a 256 KB cap (copy to `.corrupt`, defaults). `BaselineStore` rejects malformed/empty/oversized (1 MB)/future-schema files, backs up rejected files to `.corrupt`, never rewrites future files; `ChangeReceiptService` rolls back in-memory baseline if save fails and shows a recovery notice in UI until a new baseline saves.
- **Pack X-Ray**: file/folder pack labels use `pack.mcmeta` description instead of directory title; winner chosen by matching `getResource` source pack id (stack is lowest-priority first); `PackXrayTextureCache` now 24-entry access-order LRU, 512 px display cap enforced by PNG IHDR check before decode, 4 MB file cap, cleanup only failed registration/eviction/reload/shutdown; derived wrapped lines/notes cached per report/width; dynamic Notes/Model/Textures card heights; complex `oak_fence`/`oak_log` and real custom override pack verified.
- **Performance Lab**: `BenchmarkComparison` normalizes spike comparison to spikes per minute so session lengths are comparable; `PerformanceLabService` skips screen-open/non-gameplay transitions (`onFrameSkipped`/`onTickSkipped`) instead of recording multi-second pause frames/ticks; live snapshot throttled 500 ms; UI comparison columns dynamic widths, diagnostics card dynamic height.
- **Compatibility notes**: pure `EnvironmentCompatibility` adds local caution notes (VulkanMod with Sodium/Iris, mismatched Sodium+Iris versions, old ImmediatelyFast on VulkanMod) from loaded mod metadata; `EnvironmentInfo` adds Hotwire component and compatibility notes; renderer info cached per screen.
- **UI screenshot-review fixes**: bounded 160-entry `wrapCache`; search placeholder shown whenever empty (muted while focused); sidebar `F10 or /control` + exact-fit nav; compact Inspector routes; module short subtitles; recovery notice dynamic height (3rd line visible); Performance comparison column collision fixed; diagnostic export text no longer clipped; receipt screenshot/notice improvements; scrolled `11a` comparison screenshot added.
- **Input Scope**: `InputScopeOverlayRenderer` uses fixed static line arrays (no per-frame list allocation); shorter armed line; nested recipe-book focus change disarms tracing and drops pending trace (verified).
- **Tests**: 71 unit tests pass (0 failures/errors/skipped), including new `HotkeyPreferenceTest`, `KeybindOriginRulesTest`, `EnvironmentCompatibilityTest`, and expanded ConfigStore/ModelResolver/PerformanceStats/ReceiptDiff. Clean Client GameTest **333 checks, 46 screenshots**; compat GameTest (Sodium/Iris/ImmediatelyFast/ModMenu) **345 checks, 48 screenshots**; both `BUILD SUCCESSFUL`. Final logs in local `artifacts/phase4/`.
- **GameTest additions**: custom override resource pack (format 75 with min/max_format; stone/grass override with description label; win then restore vanilla after removal/reload), `oak_fence`/`oak_log` complex models, Change Receipt on-disk/reload/synthetic added-removed-updated mod diff/recovery `.corrupt` file, real Mod Menu `ModsScreen` and Iris `ShaderPackScreen` open/Esc return, synthetic Hotwire conflicts (`H` vs `H` confirmed, `F10` vs `H` clean), Input Scope nested focus change, pause test, scrolled screenshots.
- **Build**: `build.gradle` optional compat deps include Sodium/Iris/ImmediatelyFast/ModMenu/PlaceholderAPI/Reflect; Hotwire removed from Gradle compat block with comment (nested `hotwire-core.jar` adapter unavailable/intermediary-mapped on Loom dev classpath). Production JAR packaging guard still passes.
- **Output**: `gradle.properties` version `0.2.1-alpha`; `build/libs` contains only `control-0.2.1-alpha.jar` (0.2.0 JAR/screenshots/logs archived locally in ignored `artifacts/phase4-0.2.0/`).
- **Production startup** (`control-0.2.1-alpha.jar`, isolated official 1.21.11 + Fabric Loader 0.20.1 + Fabric API 0.141.7): clean 49 mods STARTUP_OK; full OneClient v2.0.682 full mod set 408 loaded mods STARTUP_OK incl. Hotwire 0.9.8.1-beta.2 (logged `H or /hotwire opens it`), OneConfig 1.12.0, Polydium 1.4.43, AsyncLogger 2.2.3, Sodium 0.8.15, Iris 1.10.8; reached `Sound engine started`, no Control mixin errors. Logs local: `artifacts/phase4/prod-clean.log`, `prod-oneclient-full.log`; runner local `build/tmp/prodtest/run-client.mjs`.

### Research (docs only; no implementation in Control)

- `docs/research/2026-12-15-competitive-landscape.md`: OneConfig, Hotwire, Control Freak, Input Tweaks, GUI Inspector, ConfigGuard, Scope Launcher, established optimizers/clients, Fabric 1.21.11 API support, renderer/optimizer compatibility (Sodium/Iris/ImmediatelyFast/VulkanMod/Polydium/OneClient), honest limits and opportunities.
- `docs/research/2026-12-15-lens-research.md`: original clean-room smart-glasses AR HUD architecture; NoxPhone+ repo/license review found no verified sufficient reuse license → no NoxPhone+ code/assets reused; separate project.
- `docs/research/2026-12-15-swift-research.md`: independent optimizer opportunities, coverage by existing optimizers, reproducible experiment protocol; no confirmed unaddressed 1.21.11 bottleneck found; separate project.

### Documentation updated

`CHANGELOG.md` (0.2.1 section, history intact), `TESTING.md`, `COMPATIBILITY.md`, `PACK_XRAY.md`, `PERFORMANCE_LAB.md`, `README.md`, `SECURITY.md`, `ARCHITECTURE.md`, `DEVELOPMENT.md`, `ROADMAP.md`, `BACKLOG.md`, `THIRD_PARTY_NOTICES.md`, `AGENTS.md`, this `HANDOFF.md`, local `.agents/memory/MEMORY.md`, plus new `docs/research/*.md`.

## Decisions

- Keep Control a read-only-first diagnostic suite: no duplicate keybind remapper, config snapshot or optimizer; research identified no feature worth adding redundantly.
- Hotwire not part of Gradle compat GameTest due to Loom dev-classpath limitation for nested `hotwire-core.jar`; verified via isolated production startup + synthetic conflict checks. Real interactive rebind remains manual.
- Lens/NoxPhone+: clean-room only because no verified sufficient reuse license; Swift: separate project, profile established optimizers first.
- VulkanMod/Polydium runtime unavailable; only research cautions and isolated OneClient startup presence (Polydium); no runtime compatibility claim for VulkanMod.
- Preserve pre-existing local `M .gitignore` and untracked `tools/` out of this commit.

## Measured vs hypothesis vs manual

- **Measured/verified**: 71 unit tests; 333 clean / 345 compat GameTest checks; 46/48 screenshots; production startup clean/full OneClient; Hotwire production log; real Mod Menu/Iris navigation; custom resource override and complex models; Change Receipt recovery/synthetic diff; Input Scope nested focus change; pause skip.
- **Hypothesis/research only**: VulkanMod/Polydium coexistence caveats; Swift bottleneck candidates; performance characteristics without manual benchmarks; NoxPhone+ reuse limitations.
- **Awaiting human**: normal-client visual/interactive pass, external voice overlay/sidebar overlap, real OneClient gameplay with Hotwire and rebind interaction, real performance benchmark sessions/noise floor, Vulkan runtime checks, Input Scope default decision.

## Next steps

1. Owner manual pass in personal OneClient with only `control-0.2.1-alpha.jar` (remove old Control JARs, especially any `-sources.jar`): F10 + `/control` alongside Hotwire, pages, Inspector, voice overlay.
2. Human checks listed in `TESTING.md`; real benchmarks before any performance claim.
3. Future separate projects: Lens (smart glasses) and Swift (optimizer); no Control implementation planned.

## Working tree / Git notes

- Branch `dev`, authorized remote `origin` = `https://github.com/gingewe/control.git`; repo-local identity preserved. Commit this checkpoint on `dev` and push normally (no force-push, no main/public release/deploy).
- Do not stage pre-existing `M .gitignore`, untracked `tools/`, `artifacts/`, `build/`, `.agents/memory/`. Stage only intended source/docs/new `docs/research` files. Secret/local-path scan before commit; no secrets or local paths in committed files.
