# Handoff — Control

Updated: 2026-12-15 by Freebuff (0.2.0-alpha feature milestone)

## Objective

Continue Control from checkpoint `739b519` on `dev` into `0.2.0-alpha` for Minecraft 1.21.11 (Fabric, Java 21) in five incremental milestones: UI redesign/compatibility, Inspector/keybind management, Pack X-Ray UI, Performance Lab, Change Receipt. Preserve existing functionality, history and user files; verify in isolated clients and with the remapped production JAR; update docs/handoff/memory; commit and push normally to `dev`.

## Completed work (0.2.0-alpha)

### 1. UI redesign and compatibility

- Control Home rewritten with 9 pages: Overview, Modules, Inspector, Quick Actions, Pack X-Ray, Performance Lab, Change Receipt, Settings, About. Native `GuiGraphics` fills/scissors/text only; original code-drawn icons; no new UI dependencies/images; lightweight 3-step rounded corners; short page-switch underline animation disabled by reduced motion. No blur/framebuffer passes or idle animation.
- Overview dashboard (modules, keybinds, environment, Performance Lab state), global search over modules/actions/keybinds, quick links, icon sidebar, modern compact typography, rounded panels, footer hints, visible page/list scrollbars, responsive layouts reviewed at 640x360, 854x480 and 1280x720 (scales 1/2/auto) with 38 screenshots per clean/compat run in local `artifacts/phase4/`.
- Dark theme with accent palettes (blue/violet/teal/amber/rose) and reduced-motion setting persisted in config.
- Default Control Home hotkey is `F10` for new/default configs; legacy saved bindings are preserved; client command `/control` opens Control Home (optional page argument) as reliable fallback. Owner feedback: H conflicted with Hotwire, F10 worked after rebind.
- Environment/About: launcher and modpack shown as Unknown (Fabric does not expose reliable metadata); removed assumed `oneclient` mod ID; optional components detected individually (Sodium, Iris, ImmediatelyFast, Mod Menu, Hotwire, OneConfig, Polydium); Fabric API shown as required dependency; renderer info from `RenderSystem.tryGetDevice()` with safe fallback. Overview no longer counts Fabric API as optional.

### 2. Inspector and keybind management

- `ConflictKind`, `ConflictReport`, `KeybindInspector.analyze`: confirmed overlaps, potential (mixed context-only + normal keys, e.g. vanilla debug/spectator sharing a normal key), context-separated (all context-only). `findOverlaps` preserves old confirmed-only contract; clean/compat default 0 confirmed, 14 potential (vanilla debug/spectator combinations), 1 context-separated (F3 debug pair).
- Keybind origin resolution (`KeybindOriginResolver`) from reliable metadata (`key.<modid>.` prefix or loaded mod category namespace), Unknown otherwise; translation key stored on `KeybindEntry`; search includes origin.
- Inspector UI: filter cycle All / Conflicts (confirmed only) / Potential / Context; direct rebind of one selected binding via `KeybindCollector.rebind` (uses `KeyMapping.resetMapping` + `options.save()`), Control hotkey sync when Control binding changes; free-key suggestion chips exclude all bound keys and never alter other bindings; previous-screen panel + concise Input Scope route text; side panel readability fixed at narrow widths.

### 3. Pack X-Ray

- Extended existing backend: `ModelResolver` (pure Java) handles blockstate variant/multipart selection, model parent chains, texture variables and honest notes for missing/cycle/complex cases.
- `PackXrayService.targetBlock` + `inspectBlock` return `BlockReport` with blockstate/model/texture candidates (winning/overridden, pack id/name, stack index), model chain, texture roles, notes, supported flag; bounded cache (64) keyed to resource manager; `clearCache()` increments `cacheGeneration()` on resource reload.
- `PackXrayTextureCache`: bounded 24 previews via `NativeImage` + `DynamicTexture` + `TextureManager.register/release`, limits 4 MB / 2048 px, cleanup on eviction/clear/reload/shutdown.
- UI: target toolbar + Inspect target, notes, model/resource packs card, texture tabs with role labels, preview box, selected path/pack/PNG size, candidate list. Resource-pack inspection only; never hidden world data.
- Verified in GameTest: stone backend supported; aiming down targets grass block, UI resolves 4 textures/2 models and loads a preview. Fixed texture path bug (`.json.png`) found by GameTest.

### 4. Performance Lab

- Pure Java `perf` package: bounded `SampleBuffer`, `FrameStats` (avg FPS, nearest-rank 1% low = p99, 5% low = p95, median/spike threshold `max(2×median, 33.34 ms)`), `TickStats`, `BenchmarkSession`, `BenchmarkComparison`, `SessionStore` (max 12, atomic `config/control-benchmarks.json`), `PerformanceExport` (sanitized local JSON with privacy note).
- `PerformanceLabService` opt-in module (default disabled): active sampling only when enabled; Fabric HUD element frame sampling, client tick sampling, JVM memory, live snapshot throttled 500 ms; no per-sample collections/allocations beyond fixed arrays; disabling stops sampling/clears live window.
- UI: metric cards, frame-time graph with spikes, tick/memory, manual session start/stop/reset/clear, A/B saved sessions and before/after comparison (non-causal), environment/optimization mods, Copy diagnostics action. No automatic graphics changes; no optimizer inside Control.

### 5. Change Receipt

- Pure Java `receipt` package: `ModEntry`, `ClientBaseline`, `BaselineStore` (atomic `config/control-baseline.json`), `ReceiptDiff` (added/removed/updated mods, supported Minecraft option changes, sanitized non-causal support report).
- `ChangeReceiptService` captures current mods/settings/environment; UI saves/refreshes baseline, shows summary and mod/settings diffs, previews/copies sanitized report. No automatic install/delete/rollback.

### Config, security, tests, docs

- `ControlConfig`: new flags `packXrayEnabled=true`, `performanceLabEnabled=false`, `changeReceiptEnabled=true`, `accentColor="blue"`, `reducedMotion=false`; F10 default; sanitized accent; legacy hotkeys preserved.
- Security: no accounts/analytics/relay/paid APIs/network/upload; no token access; no typed input capture; no shell execution; no new runtime dependencies (Fabric API remains only additional required dependency); atomic validated config/baseline/session stores; bounded caches and release paths; sanitized exports/report.
- Unit tests: **52 tests, 0 failures, 0 errors, 0 skipped** (`./gradlew build` passes): ConfigStoreTest 9, InputScopeServiceTest 16, KeybindInspectorTest 4, ConflictClassificationTest 3, ModelResolverTest 4, PerformanceStatsTest 5, ReceiptDiffTest 4, QuickActionRegistryTest 2, ModuleRegistryTest 2, ProductionJarPackagingTest 3.
- GameTest updated: clean Fabric **285 checks passed**, compatibility (+ Sodium 0.8.15, Iris 1.10.8, ImmediatelyFast 1.14.4, Mod Menu 17.0.1) **288 checks passed**; 38 screenshots per run in local `artifacts/phase4/` (excluded from Git via `.git/info/exclude`). Covers all new pages/modules, global search, Inspector classification/origin/rebind/suggestions, Pack X-Ray target/preview/cache reload invalidation, Performance Lab sessions/diagnostics/privacy, Change Receipt baseline/setting diff/report copy, `/control` opening via F10/old H not opening, accent/reduced motion, About renderer/components/Unknown labels, on-disk config.
- Production JAR isolated startup (`control-0.2.0-alpha.jar`, official 1.21.11 client + Fabric Loader 0.20.1 + Fabric API 0.141.7+1.21.11, dev classes removed): clean 49 loaded mods STARTUP_OK; full OneClient `v2.0.682` 1.21.11 mod set 408 loaded mods including `control 0.2.0-alpha`, Hotwire `0.9.8.1-beta.2`, OneConfig `1.12.0`, Polydium `1.4.43`, AsyncLogger `2.2.3`, Sodium `0.8.15`, Iris `1.10.8`, Kotlin `1.14.4`; reached `Sound engine started`, no Control mixin errors. `build/libs` contains only `control-0.2.0-alpha.jar` (old local 0.1.1 JAR removed). Logs in local `artifacts/phase4/prod-clean.log` and `prod-oneclient-full.log`.
- Docs updated: `README.md`, `CHANGELOG.md`, `TESTING.md`, `COMPATIBILITY.md`, `SECURITY.md`, `ARCHITECTURE.md`, `DEVELOPMENT.md`, `AGENTS.md`, `ROADMAP.md`, `BACKLOG.md`, `PACK_XRAY.md`, `PERFORMANCE_LAB.md`, this handoff, local `.agents/memory/MEMORY.md`. `fabric.mod.json` description updated.

## Decisions

- Target Minecraft 1.21.11, Loom 1.17.21, Java 21; Fabric API only additional required dependency; OneConfig/PolyCompose/Kotlin/Polydium/Hotwire/Mod Menu optional and guarded.
- F10 default + `/control` fallback; existing stored hotkeys preserved.
- Pure Java logic in `src/main/java`; client integration in `src/client/java`; in-game checks in `src/gametest`.
- UI draws with basic `GuiGraphics` primitives only; texture previews via `NativeImage`/`DynamicTexture`; no new UI/rendering dependency, no blur/framebuffer passes.
- Inspector potential vs context distinction kept honest: vanilla debug/spectator keys sharing normal keys show as potential, not confirmed. Filter cycle All / Conflicts / Potential / Context.
- About displays Unknown for launcher/modpack and per-component detection; no assumed OneClient mod ID.
- Performance Lab opt-in and disabled by default; no optimizer or automatic graphics changes in Control. Change Receipt never modifies mods/settings.
- Only remapped production JAR is installable; `withSourcesJar()` stays disabled.
- Lens and Velocity optimizer remain separate projects/repos; not developed inside Control.

## Known limitations / remaining manual checks

- Owner's personal OneClient installation, interactive OneClient gameplay, Hotwire in-game keybind interaction: not tested (isolated full-mod-set startup verified only).
- External voice overlay/sidebar overlap and real mouse/resize review in a normal client: manual follow-up (layout screenshots reviewed at 640x360, 854x480, 1280x720 scales 1/2/auto).
- Pack X-Ray custom resource-pack override test and complex/multipart visual checks: manual follow-up (vanilla stone/grass verified).
- Performance Lab real benchmarks/noise floor: manual follow-up; no FPS claims.
- Change Receipt real mod add/remove/update across restart: manual follow-up (unit tests + setting change in game).
- Vulkan environment: not available; no claim.
- Human Input Scope manual pass and product decision: still experimental, disabled by default.
- Launcher/modpack identity cannot be detected reliably through Fabric; shown as Unknown by design.

## Next steps

1. Owner: install only `build/libs/control-0.2.0-alpha.jar` (remove old Control JARs including any sources JARs) in the OneClient mods folder; test `/control` and F10, all pages, Inspector alongside Hotwire, and review the voice overlay overlap.
2. Human manual pass in a normal client: mouse wheel/click/hover, voice overlay, Mod Menu Mods/Iris config opening, Pack X-Ray with a real custom resource pack.
3. Follow-ups: richer Pack X-Ray multipart variants, real Performance Lab benchmark runs, Change Receipt across real mod changes, Vulkan testing.
4. Future separate project: Velocity optimizer (not in Control); Lens remains separate.

## Working tree / Git notes

- Branch `dev`, authorized remote `origin` = `https://github.com/gingewe/control.git`; repo-local identity preserved. Commit this checkpoint on `dev` and push normally (no force-push, no main/releases/deploy).
- Pre-existing local working-tree changes `.gitignore` (local tools exception) and untracked `tools/` are intentionally not part of the 0.2.0-alpha change; do not stage them. Generated `artifacts/phase4/` and `build/` remain local/ignored. No secrets or local paths should be committed; scan staged files before commit.
