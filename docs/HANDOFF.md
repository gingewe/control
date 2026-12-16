# Handoff — Control

Updated: 2026-12-16 by Freebuff (`0.3.0-alpha` candidate from `0.2.1-alpha`)

## Current checkpoint

- Branch `dev`, base `0.2.1-alpha` preserved; working candidate is **`0.3.0-alpha`** for owner testing. No public release.
- Do not start Lens or Swift implementation; those remain separate future projects.
- Owner testing in OneClient with Vulkan and Polydium reported: Pack X-Ray solid-color previews, Performance Lab FPS mismatch (~1,405 vs ~58.8), truncated benchmark stats, unwanted search auto-focus and an overly blue/developer UI. All listed issues were addressed and verified in isolated tests; owner OneClient Vulkan/Polydium visual check with the new JAR remains open.

## Completed work (0.3.0-alpha)

### Functionality

- **Pack X-Ray preview fix**: confirmed `GuiGraphics.blit(Identifier, x1, y1, x2, y2, u0, u1, v0, v1)` on 1.21.11 takes the four floats as `(u0, u1, v0, v1)`. Old call `(0, 0, 1, 1)` produced a zero-width U column, so every texture drew a solid color despite correct resource/model resolution and successful texture registration. New `UiDraw.preview` passes `(0.0F, 1.0F, 0.0F, 1.0F)`.
- **Rendered pixel verification**: GameTest generates a 16×16 PNG with red/green/blue/yellow quadrants as the override texture, inspects the targeted block after reload, scrolls to the preview, captures `05c-home-pack-xray-override-details.png`, maps the recorded preview bounds (GUI → screenshot pixels), and asserts red, green, blue and yellow quadrant pixels plus four distinct quantized colors. Vanilla restore after pack removal still passes.
- **Performance Lab frame hook**: removed the Fabric HUD frame sampler and added narrow, non-canceling `GameRendererMixin` at `GameRenderer.render(DeltaTracker, boolean)` HEAD → `ControlClient.onRenderFrame()` once per rendered frame. Patch-time `Integer` allocation removed; hook exits immediately when Performance Lab is inactive. This avoids HUD callback throttling/caching that caused the owner’s FPS mismatch.
- **Whole-session statistics vs bounded live graph**: new pure Java `SampleAccumulator` (fixed histogram: 1 µs buckets below 100 ms, 100 µs up to 1 s; count/sum/max + buckets; ~872 KB for frame+tick accumulators only while recording; released on stop/disable). It feeds benchmark session stats over the entire recording; live cards/graph stay on the preallocated 600-frame/200-tick ring buffers. `BenchmarkSession.elapsedSeconds` stores wall-clock time separately from active `windowSeconds`; legacy files default `elapsedSeconds = windowSeconds`.
- **Accurate benchmark UI**: Performance Lab shows recording label, active/elapsed seconds, full-recording sample count, paused state (`Paused: a screen is open or no world is active. Paused time is not recorded.`), a full-recording vs live-window note, expanded measurement notes, and session rows with average/low1 FPS, duration, frame count and UTC time. Paused screens add no samples; wall-clock elapsed advances. Snapshots refresh immediately on recording/pause changes.
- **Search focus/spacing**: no auto-focus on page open, page switch or unrelated row click. `Tab` toggles focus; typing/backspace auto-focuses (intentional keyboard navigation preserved); clicking the field focuses, clicking elsewhere blurs. Search field widened; icon, placeholder and focused placeholder/caret spacing fixed.

### Graphite redesign

- Original premium graphite/charcoal palette with graphite-compatible accent tints; existing accent keys `blue`/`violet`/`teal`/`amber`/`rose`, default `blue`, config schema, data and existing functionality preserved.
- Improved typography hierarchy, original code-drawn icons (search, power, play/stop included), spacing, primary/secondary/secondary-danger buttons, cards, section titles and list markers.
- Removed bottom shortcut strip, cramped sidebar footer and unnecessary page counters; sidebar uses brand mark + version and compact labels at narrow widths.
- Disabled Inspector, Quick Actions, Pack X-Ray, Performance Lab and Change Receipt pages show direct `Enable <Module>` controls that enable/persist, refresh data and show feedback.
- Improved Inspector, Pack X-Ray and Performance Lab layouts; fixed module list subtitle truncation, detail overlap, Settings clipping, session-row ellipsis and Performance recording truncation found during screenshot review.
- Subtle reduced-motion-aware underline transition; no blur/framebuffer passes or continuous idle animation; no per-frame list allocations added.

### Tests, docs, packaging

- Added `SampleAccumulator`, `SampleAccumulatorTest` (4 tests), `GameRendererMixin`, `ControlClient.onRenderFrame()`; updated `control.client.mixins.json`; removed HUD frame sampler; `ProductionJarPackagingTest` expects 4 mixins including `GameRendererMixin`.
- Updated docs: `CHANGELOG.md` (0.3.0 section), `README.md`, `AGENTS.md`, `docs/HANDOFF.md`, `docs/TESTING.md`, `docs/COMPATIBILITY.md`, `docs/ARCHITECTURE.md`, `docs/DEVELOPMENT.md`, `docs/PACK_XRAY.md`, `docs/PERFORMANCE_LAB.md`, `docs/ROADMAP.md`, `docs/BACKLOG.md`, `docs/README.md`, local `.agents/memory/MEMORY.md`. Research docs remain historical; Lens/Swift not implemented.

## Decisions

- Fix Pack X-Ray at the draw-UV layer; keep `PackXrayTextureCache` registration/limits (24-entry LRU, 512 px, 4 MB, IHDR check) unchanged.
- Use `GameRenderer.render` HEAD via a narrow non-canceling mixin rather than HUD callbacks for reliable per-frame timing.
- Keep live graphs bounded (600 frames/200 ticks) and whole-recording statistics separate via a bounded histogram; no unbounded sample list.
- Preserve existing accent keys, config keys, session file compatibility, module defaults (Input Scope experimental/off, Performance Lab opt-in/off) and all prior features.
- No public release, no Lens/Swift work, personal OneClient untouched.

## Measured vs hypothesis vs manual

- **Measured/verified (2026-12-16)**: `./gradlew build --console=plain` → 75 unit tests, 0 failures/errors/skipped; clean GameTest exit 0 (368 checks, 49 screenshots); compat GameTest exit 0 (380 checks, 51 screenshots); production JAR `control-0.3.0-alpha.jar` in isolated clean (49 mods) and full OneClient `v2.0.682` 1.21.11 set (408 mods, incl. Polydium `1.4.43`, Hotwire `0.9.8.1-beta.2`, OneConfig `1.12.0`, Sodium `0.8.15`, Iris `1.10.8`) both `STARTUP_OK` at `Sound engine started`, no Control mixin errors; logs in local `artifacts/phase4/prod-clean.log` and `prod-oneclient-full.log`.
- **Not verified**: isolated OneClient **VulkanMod** runtime (no VulkanMod jar in isolated mod set; Polydium startup only — no Vulkan rendering claim), owner interactive OneClient pass, real gameplay benchmark noise floor/FPS gains, owner personal installation, live Hotwire rebind/voice overlay, manual Input Scope product decision. Screenshots are programmatic isolated client captures reviewed by the assistant, not owner visual confirmation.
- **Hypothesis/research only**: VulkanMod/Polydium coexistence cautions, Swift bottleneck candidates, NoxPhone+ reuse limits.

## Next steps

1. Owner manual pass in personal OneClient with **only `build/libs/control-0.3.0-alpha.jar`** (remove old Control JARs, especially `-sources.jar`): check Pack X-Ray stone/oak planks previews, Performance Lab FPS parity with Minecraft and paused/full-session numbers, search focus, graphite pages and accent settings in Vulkan/Polydium.
2. Run human checks in `docs/TESTING.md`; real benchmark sessions before any performance claim.
3. After owner feedback, decide whether to publish a release (requires explicit approval) or continue backlog/separate projects.

## Working tree / Git notes

- Branch `dev`; remote `origin` = `https://github.com/gingewe/control.git`; repo-local identity `gingewe <298371868+gingewe@users.noreply.github.com>`. Commit on `dev` and push normally (no force-push, no main/public release/deploy).
- Preserve pre-existing local `M .gitignore` and untracked `tools/` outside the commit (also do not stage `artifacts/`, `build/`, `.agents/memory/`). Stage only intended source/test/docs changes. Scan staged files for secrets/local paths before commit.
- Local 0.2.1 JAR archived at ignored `artifacts/phase4-0.2.1/control-0.2.1-alpha.jar`; `build/libs` holds only `control-0.3.0-alpha.jar`. Local production runner `build/tmp/prodtest/run-client.mjs` updated locally for 0.3.0 (not tracked).
