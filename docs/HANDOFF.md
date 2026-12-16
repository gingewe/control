# Handoff — Control

Updated: 2026-12-16 by Freebuff (`0.3.1-alpha` candidate from `0.3.0-alpha`, commit `ada72eb`)

## Current checkpoint

- Branch `dev`; candidate is **`0.3.1-alpha`** for owner testing. No public release.
- Verified `0.3.0-alpha` JAR preserved locally at `artifacts/phase4-0.3.0/control-0.3.0-alpha.jar` (SHA-256 `575391b10bd22e50d0d41f3e78b0c5b5b2f2513fc2689a9bf7f47d3cd2c0d476`). Candidate JAR: `build/libs/control-0.3.1-alpha.jar` (SHA-256 `0f217b6f017427c5f2115f9b217d62b8e32d8fc6d408dd475ad884dd02e417b2`), only JAR in `build/libs`.
- Do not start Lens or Swift implementation; those remain separate future projects. No networking, telemetry or AI was added. Owner's personal OneClient installation was not touched.

## Completed work (0.3.1-alpha)

### Branding and design

- Replaced the Windows-like four-square mark with an original Minecraft-inspired **Core Cube**: isometric voxel cube, inset dark core disc and bold power glyph. Three original concepts were created in `docs/branding/concepts/`:
  - **A. Core Cube** (selected): isometric voxel cube + inset core + power glyph; clear at 16–22 px, tintable by accent.
  - **B. Power Prism**: isometric split-facet cube with lightning bolt; energetic but less legible small.
  - **C. Mech Block**: front-facing beveled technical block with vents/rivets/core; strongest tiny-size read but less voxel-like.
- Production assets: `docs/branding/control-logo.svg`, `control-logo-{64,128,256,512}.png`, `control-logo-lockup.svg`, `control-icon-128.png`; mod icon `src/main/resources/assets/control/icon.png` declared in `fabric.mod.json`; in-game `UiDraw.brand(...)` 16×16 mask in sidebar/About; Overview icon changed to a three-panel dashboard layout. `docs/BRANDING.md` documents concepts, rationale and assets.
- Figma was not connected; concepts were generated with a deterministic local pixel/vector generator (local evidence `artifacts/phase5/branding/generate_logos.py`) and assembled in a Freebuff design board (artifact id `01a27ee9-8a29-7f81-8ef5-85276beee2ec`, two boards: three concepts and selected usage). The board was created and checked via artifact read; live render was unavailable because no Freebuff tab answered. No proprietary logos or textures were copied.

### Focused audit fixes

- **Pack X-Ray**: `PackXrayTextureCache` requires a valid PNG signature/IHDR before decode (`Texture preview requires a PNG file.`) and caches only successful previews; malformed non-PNG files cannot allocate before rejection and failed previews cannot evict usable ones.
- **Config recovery**: `ConfigStore` skips `.corrupt` backup copies above 1 MB (`Backup skipped because the file exceeds 1 MB.`); regression `ConfigStoreTest.veryLargeConfigSkipsUnboundedBackupCopy`.
- **Performance Lab**: `PerformanceLabService.startSession` returns false while a recording is active instead of clearing it.
- **Control Home render path**: static labels/nav arrays, cached performance tick line/card values, static `PAGES`, nested wrap cache keyed by text/width; no per-frame composite keys or array allocations on the performance page. Only affects the open screen, not gameplay HUD or frame sampling.
- **VulkanMod/Polydium notes**: `EnvironmentCompatibility` reports verified isolated VulkanMod startup with interactive UI unverified; VulkanMod + Polydium reports that Polydium declares a conflict with VulkanMod and that startup with the pair failed in an isolated harness. `EnvironmentCompatibilityTest` updated.
- Full findings and non-defect observations: `docs/AUDIT_2026-12-16.md`.

### CI, dependencies and repository hygiene

- `.github/workflows/build.yml`: actions pinned to full commit SHAs with version comments (`actions/checkout` v6, `gradle/actions/wrapper-validation` v6, `actions/setup-java` v5, `actions/upload-artifact` v7); `persist-credentials: false`; packaging check requires `assets/control/icon.png`; new repository-hygiene step scans tracked files for local user paths and credential patterns.
- Added `.github/dependabot.yml` (weekly GitHub Actions and Gradle updates).
- `ProductionJarPackagingTest` checks the icon entry and exactly one JAR in `build/libs`.

### Research and tooling

- `docs/research/2026-12-16-competitive-and-vulkan.md`: competitor gaps (local mod-folder health audit is the best non-overlap candidate; local crash triage, per-mod attribution and resource-pack validation assessed; avoid config rollback/FPS HUD/packet profiling) and VulkanMod `0.6.8+1.21.11` status/sources.
- `docs/TOOLING.md`: local skills, RTK 1.3.0 usage, Serena (activated for Control but Java LSP inactive: `Active language servers: []`), MCP servers present (no Figma), Freebuff capabilities and practical workflow.
- `docs/BRANDING.md`, `docs/AUDIT_2026-12-16.md`, `docs/TOOLING.md` added; `docs/README.md` index updated.

### Tests and docs

- Updated `EnvironmentCompatibility.java` + `EnvironmentCompatibilityTest`, `ConfigStoreTest`, `ProductionJarPackagingTest`; rebuilt candidate JAR.
- Updated `CHANGELOG.md`, `README.md`, `AGENTS.md`, `docs/HANDOFF.md`, `docs/TESTING.md`, `docs/COMPATIBILITY.md`, `docs/ARCHITECTURE.md`, `docs/DEVELOPMENT.md`, `docs/PACK_XRAY.md`, `docs/PERFORMANCE_LAB.md`, `docs/ROADMAP.md`, `docs/BACKLOG.md`, `docs/README.md`, `SECURITY.md`, `THIRD_PARTY_NOTICES.md`, `docs/research/README.md`, `docs/research/2026-12-16-competitive-and-vulkan.md`, `docs/AUDIT_2026-12-16.md`, local `.agents/memory/MEMORY.md`.

## Decisions

- Select Core Cube (A) for legibility at 16–22 px, accent tintability and block + control meaning; keep B/C as concept assets.
- Keep Control's no-network/no-telemetry model; no new mixins, no new required dependencies, no new major features before owner feedback.
- Treat VulkanMod startup as verified in isolation only; do not claim interactive Vulkan UI rendering. Treat VulkanMod + Polydium as unsupported/conflicting (Polydium declares conflict; isolated startup failed in VulkanMod device enumeration).
- Preserve 0.3.0-alpha JAR for owner testing; produce 0.3.1-alpha as a separate candidate.
- Do not add the researched mod-folder health audit or other speculative features yet; leave as a documented post-feedback option.

## Measured vs hypothesis vs manual

- **Measured/verified (2026-12-16, final candidate)**: `./gradlew build --console=plain` → **76 unit tests, 0 failures/errors/skipped**; only `control-0.3.1-alpha.jar` in `build/libs`; clean GameTest exit 0 (**368 checks, 49 screenshots**); compat GameTest exit 0 (**380 checks, 51 screenshots**); isolated production startup with `control-0.3.1-alpha.jar`: clean 49 mods `STARTUP_OK`, VulkanMod `0.6.8+1.21.11` 63 mods `STARTUP_OK` at `Sound engine started`, full OneClient `v2.0.682` set 408 mods `STARTUP_OK`; no Control mixin errors. Logs local under `artifacts/phase5/`.
- **Measured failure (third-party)**: VulkanMod + Polydium `1.4.43` (with OneConfig `1.12.0`, Kotlin `1.14.4`, Polycompose `3.2.1`, AsyncLogger `2.2.3`) — Fabric Loader warned Polydium conflicts with any VulkanMod version; startup crashed in VulkanMod `Device.getUnsupportedExtensions` with `OutOfMemoryError: Out of stack space`. OneConfig downloaded sound assets from GitHub during the isolated run. Neither is a Control failure; Control adds no networking.
- **Not verified**: interactive VulkanMod UI/gameplay rendering; owner manual OneClient pass; real gameplay benchmark noise floor/FPS gains; owner personal installation; live Hotwire rebind/voice overlay; manual Input Scope product decision; Figma workflow; Serena Java LSP symbols. Screenshots are programmatic isolated client captures reviewed by the assistant, not owner visual confirmation.
- **Hypothesis/research only**: mod-folder health audit value, per-mod attribution, Swift bottleneck candidates, NoxPhone+ reuse limits.

## Next steps

1. Owner manual pass with **only `build/libs/control-0.3.1-alpha.jar`** (remove old Control JARs, especially `-sources.jar`): check Core Cube mark/icon, Pack X-Ray previews, Performance Lab FPS parity and paused/full-session numbers, search focus, graphite pages/accents, F10 + `/control` alongside Hotwire. Test VulkanMod alone or Polydium without VulkanMod; do not combine VulkanMod + Polydium.
2. Run human checks in `docs/TESTING.md`; real benchmark sessions before any performance claim.
3. Decide after owner feedback whether to add a local mod-folder health audit, whether to publish a release (requires explicit approval), or continue backlog/separate projects.

## Working tree / Git notes

- Branch `dev`; remote `origin` = `https://github.com/gingewe/control.git`; repo-local identity `gingewe <298371868+gingewe@users.noreply.github.com>`. Commit on `dev` and push normally (no force-push, no main/public release/deploy).
- Preserve pre-existing local `M .gitignore` and untracked `tools/` outside the commit (also do not stage `artifacts/`, `build/`, `.agents/memory/`). Stage only intended source/test/docs/workflow changes. Scan staged files for secrets/local paths before commit.
- Local 0.3.0 JAR archived at ignored `artifacts/phase4-0.3.0/control-0.3.0-alpha.jar`; `build/libs` holds only `control-0.3.1-alpha.jar`. Local production runner `build/tmp/prodtest/run-client.mjs` updated locally for 0.3.1 (not tracked); `vulkan-polydium` variant needs OneConfig/Kotlin/Polycompose and still fails due to the upstream conflict.
