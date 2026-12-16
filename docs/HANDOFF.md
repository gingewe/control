# Handoff — Control

Updated: 2026-12-16 by Freebuff (`0.3.2-alpha` candidate from `0.3.1-alpha`, commit `2d539b0`)

## Current checkpoint

- Branch `dev`; candidate is **`0.3.2-alpha`** for owner testing. No public release.
- Preserved JARs (local, ignored): `artifacts/phase5-0.3.1/control-0.3.1-alpha.jar` (SHA-256 `0f217b6f017427c5f2115f9b217d62b8e32d8fc6d408dd475ad884dd02e417b2`) and `artifacts/phase4-0.3.0/control-0.3.0-alpha.jar` (SHA-256 `575391b10bd22e50d0d41f3e78b0c5b5b2f2513fc2689a9bf7f47d3cd2c0d476`). Candidate JAR: `build/libs/control-0.3.2-alpha.jar` (SHA-256 `b913bb1ceb65e120c501ed137089a79271b1b7af14214c20c405fb0263cc8a7f`), only JAR in `build/libs`.
- Do not start Lens or Swift implementation; those remain separate future projects. No networking, telemetry or AI was added. Owner's personal OneClient installation was not touched.

## Completed work (0.3.2-alpha)

### Read-only mod folder health (new, inside Change Receipt)

- Added pure-Java `com.gingewe.control.health`: `ModHealthIssue`, `ModHealthReport`, `ModHealthScanner`; client `ModHealthService` resolves `<game dir>/mods`.
- No new sidebar page or module. The existing **Change Receipt** page now has a **Mod folder health** card with **Scan mods folder** and **Copy health report** buttons, summary line and up to six issue lines.
- On-demand `ZipFile` scan of top-level `.jar` files only; never loads mods, executes code, changes files or uses the network. Checks: unreadable/non-ZIP JARs; missing/malformed/non-object/oversized/id-less `fabric.mod.json`; missing version; duplicate mod IDs; missing required dependencies (built-ins `minecraft`/`java`/`fabricloader` ignored; `provides` satisfies); declared `breaks`/`conflicts` against present mods; server-only mods in client folder; missing declared mixin configs/access wideners; duplicate `assets/`/`data/` resource paths between JARs; notes nested jars without scanning them.
- Bounds: 512 JARs, 256 KB metadata per JAR, 20,000 entries/JAR, 50,000 resource paths, 200 issues, 40 resource-overlap issues; truncation reported. Report is sanitized (no absolute paths, player/server/world/chat/token data).
- Version ranges are not evaluated; findings are structural hints, not crash diagnoses. Details: `docs/MOD_HEALTH.md`.

### Final audit fixes

- `BaselineStore.reject` now skips the `.corrupt` copy above 1 MB (same defect already fixed in `ConfigStore`); regression `ReceiptDiffTest.veryLargeBaselineSkipsUnboundedBackupCopy`.
- `PackXrayService.readJson` caps reads at 1 MB instead of unbounded `JsonParser.parseReader`.
- `UiDraw.Icon.GEAR` now draws a proper ring with transparent center; `UiDraw.wrapParagraph` measures words incrementally instead of building a candidate string per word.
- `ControlPage.fromKey` cleanup (aliases outside enum loop, stray space removed); Change Receipt subtitle mentions folder health.
- `ControlHomeScreen.drawHeader` reads reduced motion once; removed redundant Overview search ternary; health summary uses singular/plural wording.

### CI, dependencies and repository hygiene

- Verified GitHub Actions `build` workflow on `2d539b0` (`dev`): run `49804001006`, job `153443189227`, conclusion **success**; and on `3b81f9a` (`dev`): run `49927636156`, conclusion **success**.
- Open Dependabot PRs (owner decision, left open): #1 actions group (checkout 6.1.0→7.0.1, setup-java 5.7.0→6.3.0), #2 Reflect 1.6.2→1.6.4, #3 gson 2.13.2→2.15.0, #4 gradle-wrapper 9.8.2→9.9.4; all `MERGEABLE`; PR #4 build runs succeeded. Do not bump Gson to 2.15.0: 2.13.2 matches Minecraft 1.21.11. Do not download Gradle 9.9.4 locally without need.
- Dependabot `github_actions` update run `49804017735` succeeded; `gradle` update run `49804018669` failed with a generic annotation after opening PRs #2–#4; the exact failing dependency is not visible in available logs.
- `GITHUB_LIST_REPOSITORY_DEPENDABOT_ALERTS` returned 403: **Dependabot alerts are disabled for this repository**. Owner must enable them in GitHub repository settings; CI cannot.
- CI workflow remains SHA-pinned with `persist-credentials: false`, wrapper validation, packaging check (single JAR, required entries incl. icon, no `.java`), and tracked-file local-path/credential hygiene scan.

### Tests and docs

- Added `ModHealthScannerTest` (6 tests) and `ReceiptDiffTest.veryLargeBaselineSkipsUnboundedBackupCopy`; GameTest health checks with synthetic JARs and screenshot `12d-home-receipt-health.png`.
- Updated `CHANGELOG.md`, `README.md`, `AGENTS.md`, `docs/HANDOFF.md`, `docs/TESTING.md`, `docs/COMPATIBILITY.md`, `docs/ARCHITECTURE.md`, `docs/DEVELOPMENT.md`, `docs/BACKLOG.md`, `docs/ROADMAP.md`, `docs/README.md`, `SECURITY.md`, `docs/AUDIT_2026-12-16.md`, `docs/MOD_HEALTH.md`, `docs/research/2026-12-16-competitive-and-vulkan.md`, `docs/research/README.md`, local `.agents/memory/MEMORY.md`.

## Decisions

- Implement the researched read-only mod health inspector as a compact addition inside Change Receipt, not a new module/page; keep it on-demand and bounded.
- Keep Control's no-network/no-telemetry model; no new mixins, no new required dependencies, no new major features before owner feedback.
- Treat VulkanMod startup as verified in isolation only; do not claim interactive Vulkan UI rendering. Treat VulkanMod + Polydium as unsupported/conflicting.
- Preserve 0.3.1-alpha and 0.3.0-alpha JARs for owner testing; produce 0.3.2-alpha as a separate candidate.
- Leave Dependabot PRs open for owner decision; do not bump Gson or Gradle wrapper without a verified need.

## Measured vs hypothesis vs manual

- **Measured/verified (2026-12-16, final candidate)**: `./gradlew build --console=plain` → **83 unit tests, 0 failures/errors/skipped**; only `control-0.3.2-alpha.jar` in `build/libs`; clean GameTest exit 0 (**377 checks, 50 screenshots**); compat GameTest exit 0 (**389 checks, 52 screenshots**); isolated production startup with `control-0.3.2-alpha.jar`: clean 49 mods `STARTUP_OK`, VulkanMod `0.6.8+1.21.11` 63 mods `STARTUP_OK`, full OneClient `v2.0.682` set 408 mods `STARTUP_OK`; no Control mixin errors. Screenshot `12d-home-receipt-health.png` reviewed: health card, summary and issue lines visible after partial scroll.
- **Measured failure (third-party)**: VulkanMod + Polydium `1.4.43` (with OneConfig `1.12.0`, Kotlin `1.14.4`, Polycompose `3.2.1`, AsyncLogger `2.2.3`) — Fabric Loader warned Polydium conflicts with any VulkanMod version; startup crashed in VulkanMod `Device.getUnsupportedExtensions` with `OutOfMemoryError: Out of stack space`. OneConfig downloaded sound assets from GitHub during the isolated run. Neither is a Control failure; Control adds no networking.
- **Not verified**: interactive VulkanMod UI/gameplay rendering; owner manual OneClient pass with 0.3.2; real gameplay benchmark noise floor/FPS gains; owner personal installation; live Hotwire rebind/voice overlay; manual Input Scope product decision; Figma workflow; Serena Java LSP symbols. Screenshots are programmatic isolated client captures reviewed by the assistant, not owner visual confirmation.
- **Hypothesis/research only**: per-mod attribution, Swift bottleneck candidates, NoxPhone+ reuse limits.

## Next steps

1. Owner manual pass with **only `build/libs/control-0.3.2-alpha.jar`** (remove old Control JARs, especially `-sources.jar`): check Core Cube mark/icon, the new Mod folder health card on Change Receipt with a real mods folder, Pack X-Ray previews, Performance Lab FPS parity and paused/full-session numbers, search focus, graphite pages/accents, F10 + `/control` alongside Hotwire. Test VulkanMod alone or Polydium without VulkanMod; do not combine VulkanMod + Polydium.
2. Run human checks in `docs/TESTING.md`; real benchmark sessions before any performance claim.
3. Owner decisions: enable Dependabot alerts and review PRs #1–#4; decide whether to publish a release (requires explicit approval) or continue backlog/separate projects.

## Working tree / Git notes

- Branch `dev`; remote `origin` = `https://github.com/gingewe/control.git`; repo-local identity `gingewe <298371868+gingewe@users.noreply.github.com>`. Commit on `dev` and push normally (no force-push, no main/public release/deploy).
- Preserve pre-existing local `M .gitignore` and untracked `tools/` outside the commit (also do not stage `artifacts/`, `build/`, `.agents/memory/`). Stage only intended source/test/docs changes. Scan staged files for secrets/local paths before commit.
- Local 0.3.1 JAR archived at ignored `artifacts/phase5-0.3.1/control-0.3.1-alpha.jar`; 0.3.0 at `artifacts/phase4-0.3.0/control-0.3.0-alpha.jar`; `build/libs` holds only `control-0.3.2-alpha.jar`. Local production runner `build/tmp/prodtest/run-client.mjs` is untracked; pass `CONTROL_JAR=build/libs/control-0.3.2-alpha.jar` because its default path still names 0.3.1.
