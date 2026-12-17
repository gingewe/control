# Architecture

Control is a client-only Fabric mod built for Minecraft 1.21.11 with official Mojang mappings. Code is split so that pure logic can be tested without starting Minecraft.

## Source sets

```
src/main/java/com/gingewe/control/     Pure Java logic (no Minecraft classes)
  config/    ControlConfig, ConfigStore (LoadResult incl. migrated flag), KeyNames, HotkeyPreference
  navigation/ ControlPage (page metadata, primary sidebar order, aliases, commandKeys), ToolCatalog (six tools shared with config/UI)
  theme/     AccentPalette
  module/    ControlModule lifecycle + ModuleRegistry
  input/     SupportedKey, InputStage, InputTrace, RouteStep, InputScopeService
  inspector/ KeybindEntry, KeybindConflict, ConflictKind, ConflictReport, KeybindInspector, KeybindOriginRules
  packxray/  ModelResolver (blockstate/model-chain/texture resolution)
  perf/      TimedSampleWindow, SampleBuffer, SampleAccumulator, FrameHistory, FrameStats, TickStats, OptimizationModCatalog, BenchmarkSession, BenchmarkComparison, SessionStore, PerformanceExport, EnvironmentCompatibility
  receipt/   ModEntry, ClientBaseline, BaselineStore, ReceiptDiff
  sound/     SoundResolver (sounds.json layer merge/filter), SoundMixer (5% steps/effective volume)
  health/    ModHealthIssue, ModHealthReport, ModHealthScanner, ModHealthSnapshot, ResolvedMod, ResolvedDependency (read-only mods/ metadata scan + Loader-resolved snapshot)
  actions/   ActionSpec, QuickActionRegistry

src/client/java/com/gingewe/control/client/   Minecraft/Fabric client integration
  ControlClient          entry point, events, hotkeys, modules, services, actions, config wiring
  ControlHomeScreen      native-rendered UI (11 pages: Overview, Tools, Modules, Inspector, Quick Actions, Pack X-Ray, Sound, Performance Lab, Diagnostics, Settings, About); six-entry primary sidebar + optional pinned shortcuts, searchable Tools cards with favorites, cached sidebar/tool labels, static labels/nav arrays, throttled live performance snapshot (Overview refreshes while open), nested wrap cache
  UiTheme, UiDraw        accent palettes and lightweight drawing/icon/text helpers; 16×16 Core Cube brand mask (`brand`), `shade`, three-panel Overview icon
  InputScopeOverlayRenderer  bounded HUD/screen overlay
  TextEntryGuard         conservative text-entry screen detection
  ScreenInspector        previous-screen and widget inspection
  ModSourceResolver      class location -> mod origin matching
  KeybindCollector       KeyMapping list -> KeybindEntry list; single-binding rebind
  KeybindOriginResolver  reliable keybind -> mod name resolution
  ModMenuIntegration     optional reflective bridge to Mod Menu's public API
  EnvironmentInfo        safe renderer/component/optimization-mod reporting, compatibility notes (launcher/modpack Unknown)
  PackXrayService        targeted block -> blockstate/model/texture candidates; cache + cacheGeneration()
  PackXrayTextureCache   bounded 24-entry LRU NativeImage/DynamicTexture preview cache (512 px max, PNG signature/IHDR precheck, caches only successful previews) with cleanup
  SoundInspectorService  sound event list/inspection over sounds.json and .ogg stacks, 64-report cache, preview, vanilla channel volume get/set, translated/short channel labels
  PerformanceLabService  opt-in bounded live sampling + bounded full-session accumulator, sessions, snapshots, sanitized diagnostics; uses pure-Java SessionGuard to reject duplicate startSession while recording
  ChangeReceiptService   baseline load/save and current capture
  ModHealthService       on-demand async local mods/ health scan wrapper; builds sanitized Fabric Loader snapshot
  ToggleableModule       ControlModule implementation backed by a listener

src/gametest/java/com/gingewe/control/gametest/
  ControlClientGameTest  Fabric Client GameTest suite (isolated flat test world, clean + compat)
src/gametest/resources/fabric.mod.json              test mod id control-test

src/client/java/com/gingewe/control/client/mixin/
  GameRendererMixin      observes GameRenderer.render(DeltaTracker, boolean) at HEAD for per-frame Performance Lab sampling
  KeyboardHandlerMixin   observes keyPress(long, int, KeyEvent) at HEAD
  KeyMappingMixin        observes KeyMapping.set(Key, boolean) at HEAD when down == true
  KeyboardInputMixin     observes KeyboardInput.tick() at HEAD (reads key.jump state)

src/client/resources/control.client.mixins.json   client mixin config
src/main/resources/fabric.mod.json (declares icon assets/control/icon.png), assets/control/icon.png, assets/control/lang/en_us.json
src/test/java/com/gingewe/control/...              JUnit 6 tests for pure logic
```

## Module lifecycle

`ControlModule` holds id, name, description, experimental flag and enabled state. `setEnabled` calls `onEnabledChanged` only when the state actually changes. `ToggleableModule` forwards that callback to a listener.

- Input Scope: listener calls `InputScopeService.setActive(enabled)`; disabling clears armed state and the last trace.
- Performance Lab: opt-in (default disabled); enabling calls `PerformanceLabService.setActive(true)` which starts bounded sampling; disabling stops sampling and clears live buffers while keeping saved local sessions on disk. `GameRendererMixin` calls `ControlClient.onRenderFrame()` at the start of each rendered frame; tick hooks are still used for tick timing. While a screen is open or not in gameplay, `onFrameSkipped()` / `onTickSkipped()` drop stale timestamps and mark the recording paused so paused time is not recorded as a long frame/tick.
- Change Receipt: passive; baseline/diff work and the read-only mod folder health scan run only when its page or actions request them.
- Sound Inspector: passive; event-list/report inspection, preview and mixer controls run only when its page or actions request them; cache cleared on resource reload. Disabling clears the page data; no background work.
- Inspector, Pack X-Ray, Quick Actions: passive flags checked by the UI.

Disabled modules do no background work. The only always-on hooks are cheap volatile/boolean checks at the top of event handlers and mixins. The `GameRendererMixin` frame hook checks the Performance Lab active flag in `ControlClient.onRenderFrame()` before sampling; Input Scope's overlay renderer returns immediately when Input Scope is inactive.

## Input Scope

Version-specific facts verified from Loom-generated 1.21.11 sources:

- `KeyboardHandler.keyPress(long, int action, KeyEvent)` is private and runs on the client thread through `Minecraft.execute`.
- When `minecraft.screen != null`, key presses go to `Screen.keyPressed(KeyEvent)`. Fabric's `ScreenKeyboardEvents.beforeKeyPress(screen)` exposes this with a documented event, so no Screen mixin is needed.
- When `minecraft.screen == null`, Minecraft calls `KeyMapping.set(key, true)` and `KeyMapping.click(key)`, then processes bindings in `Minecraft.handleKeybinds()` on the next tick (E opens `InventoryScreen`).
- Jump is not a click binding: `KeyboardInput.tick()` reads `options.keyJump.isDown()`.

Observed stages:

| Stage | Source | When recorded |
| --- | --- | --- |
| `KEYBOARD_HANDLER` | `KeyboardHandlerMixin` | key press (action == 1) while armed |
| `GAMEPLAY_KEYMAP` | `KeyMappingMixin` | `KeyMapping.set(key, true)` while no screen is open |
| `SCREEN_INPUT` | `ScreenEvents.AFTER_INIT` + `ScreenKeyboardEvents.beforeKeyPress` | supported key reaches an open screen |
| `JUMP_INPUT` | `KeyboardInputMixin` | `options.keyJump.isDown()` in gameplay input tick |
| `INVENTORY_OPENED` | `ScreenEvents.AFTER_INIT` | `InventoryScreen` opens after a gameplay E trace |
| `GAMEPLAY_ACTION` | `InputTrace.route()` action-only step | always shown as not instrumented for F/Q |

Route rules in `InputTrace.route()`:

- Gameplay context: Space `KEYBOARD_HANDLER -> GAMEPLAY_KEYMAP -> JUMP_INPUT`; E `KEYBOARD_HANDLER -> GAMEPLAY_KEYMAP -> INVENTORY_OPENED`; F/Q show `GAMEPLAY_ACTION` unobserved.
- Screen context: `KEYBOARD_HANDLER -> SCREEN_INPUT`.

A stage is shown as observed only if a matching event was recorded. Missing stages show the literal detail `not observed`.

Bounds and privacy:

- Arming lasts 5 seconds (`ARM_DURATION_MS`), expired by `InputScopeService.tick` and on key press.
- A trace started inside the armed window may collect follow-up stages for at most 1 second (`TRACE_GRACE_MS`).
- Only the last test is held, in memory, capped at 32 events (`MAX_EVENTS`); duplicate stages are stored once.
- Supported keys only: GLFW codes 32 (Space) and 69 (E); F/Q are route display keys. The arm hotkey handling reads the current saved binding on each key press (no cached key snapshot), so a rebind works even in an already-open screen; external hotkey changes are still synced to `control.json` on tick.
- Text-entry screens (`TextEntryGuard`: ChatScreen, InBedChatScreen, sign/book edit screens, a screen containing EditBox/AbstractTextAreaWidget, or focused RecipeBookComponent) disarm tracing and clear a pending trace. `InputScopeService` also disarms and clears even if the armed window ended between focusing the field and the next key.
- `charTyped` is never hooked. No character strings, chat, passwords or OS-wide input are read.

## Control Home UI

Native `GuiGraphics` rendering only: no browser, Electron, PolyCompose or extra UI library.

- Theme: original premium graphite/charcoal palette (`UiDraw`/`UiTheme`, `AccentPalette` keys `blue`/`violet`/`teal`/`amber`/`rose` and default `blue` preserved with graphite-compatible tints). Flat dark gradient background; panels use a 3-step rounded corner helper (`UiDraw.rounded/card/cardTitle`); original code-drawn 9x9 icon masks (including search, power, play, stop) and simple bars. 0.3.1 adds the original Core Cube brand mark (`UiDraw.brand` with a 16×16 mask, tinted by the active accent) in the sidebar and About hero, and changes the Overview icon to a three-panel dashboard layout. No framebuffer passes, blur effects or continuous idle animations. The bottom shortcut strip, cramped sidebar footer and page counters were removed in 0.3.0.
- Sidebar: six primary entries (Overview, Tools, Diagnostics, Performance Lab, Settings, About) with icons, brand mark and version, plus optional pinned tool shortcuts under **SHORTCUTS**. Nav item height fits primary entries and up to four shortcuts at small heights; labels degrade progressively (`Performance Lab` → `Performance` → `Perf`; `Diagnostics` → `Diag`; Overview/Settings compact forms only when needed). Tool pages highlight the primary Tools entry. Page switch underline uses a short 200 ms ease-out unless reduced motion is on.
- Tools page: searchable card grid (two columns at content width >= 340 px, one below) with `All`/`Favorites N` chips, star favorite toggle, pin sidebar-shortcut toggle, status line, wrapped description, click/Enter open and Up/Down selection. The toolbar hint sits beside the chips when it fits and wraps to a second line (toolbar height 44) at narrow widths. Keyboard selection scrolls the selected card into the visible body; moving to row 0 resets page scroll. Favorites and shortcuts persist in config version 3 (max 8 favorites, 4 shortcuts); toggles return explicit `ToggleResult` values and limit rejection shows `Shortcut limit: 4 max.` Diagnostics groups Change Receipt and Mod Health on one scrollable page, with the complete Change Receipt section before the Mod Health card; Mod Health remains available when Change Receipt is disabled.
- Content header: title/subtitle and a native `EditBox` search field on searchable pages. Search never receives automatic focus on page open, page switch or unrelated/row clicks. Tab toggles focus; typing or backspace auto-focuses search for intentional keyboard input; clicking the field focuses it and clicking elsewhere blurs it. Control draws its own placeholder whenever the search box is empty with spacing for the icon and caret (muted while focused).
- Disabled module pages (Inspector, Quick Actions, Pack X-Ray, Sound, Performance Lab, Change Receipt) show an explanation card and a direct primary `Enable <Module>` button that enables and persists the module, refreshes its data and shows feedback.
- Responsive layout at logical sizes down to 427x240 (854x480 scale 2 / 1280x720 auto scale 3) and 640x360 auto: two/one-column thresholds, compact module rows showing all seven modules with short labels/subtitles where needed, dynamic card heights, bottom-up controls, ellipsized labels, visible page scrollbar and list scrollbars, compact Inspector route/title text at narrow widths. Performance Lab summary cards use 5/3/2 columns; the before/after comparison uses the four-column table at content width ≥300 px and stacked two-line `A`/`B`/`Delta` rows below 300 px. Scrollbar geometry (`scrollbarVisible`, thumb/track Y/H) is tracked for automated bounds checks and clamps at top/bottom.
- Scrollable pages (Overview, Tools, Pack X-Ray, Sound, Performance Lab, Diagnostics, Settings, About) use `beginScroll`/`endScroll` with scissor and scrollbar; lists support mouse click, wheel, Up/Down, Enter activation and scroll-to-selection. Sound's event list consumes wheel scrolling when the pointer is inside its card; elsewhere on the page scrolls the page. Left/Right cycles the six primary pages; from a tool page it moves relative to Tools.
- `ControlHomeScreen` rebuilds caches only on open, page switch, search change, toggle or rebind, not every frame; wrapped text/key-value heights use a bounded 160-entry access-order `wrapCache` with nested text/width keys (no composite key allocation), Pack X-Ray derived note/chain lines are cached per report/width, renderer summary comes from the cached `RendererInfo`, and 0.3.1 removes per-frame label/nav arrays and tick-line formatting on the performance page and Overview. 0.4.0 also caches the sidebar shortcut list, Tools favorites label and per-card status labels in `refreshCaches()` and uses `ModuleRegistry.size()` for the Tools status line.
- Rebinding captures the next key press in `keyPressed` or mouse button in `mouseClicked`, applies it to the matching `KeyMapping` (`key.mouse.*` supported), calls `KeyMapping.resetMapping()` so vanilla click dispatch uses the new key, and saves `options.txt` and config. Inspector rebinds one selected entry through `KeybindCollector.rebind` and syncs Control hotkeys if the changed binding is Control's.
- External hotkey changes made in vanilla Controls are detected on tick and copied back to `control.json`; `/control` opens Control Home regardless of keybinds.

The screen captures `previousScreen` (the screen open before Control Home) for Inspector. Control Home disarms Input Scope.

## Inspector

- `ScreenInspector` walks `screen.children()` (bounded depth 4, max 64 widgets) and collects `AbstractWidget` type, label and bounds.
- `ModSourceResolver` maps class file URL (jar or directory) to a Fabric mod origin path; unmatched classes are reported honestly as not matched.
- `KeybindCollector` reads `options.keyMappings` and builds `KeybindEntry` records with name, category, category id, bound key name, display text, translation key and origin. `KeybindOriginResolver` caches mod labels/sorted ids until resource reload and delegates to pure `KeybindOriginRules`: a `key.<modid>.` translation-key prefix for a loaded mod, or a loaded mod's category namespace; unmatched custom entries show Unknown (and unknown `key.<modid>.*` keys are not mislabeled as vanilla), vanilla categories show Minecraft.
- `KeybindInspector.analyze(entries)` groups bound keys: all context-only entries → `CONTEXT_SEPARATED`; mix of context-only and normal → `POTENTIAL`; otherwise → `CONFIRMED`. Context-only categories are `minecraft:debug` (needs F3) and `minecraft:spectator`. `findOverlaps` returns only confirmed groups. `filter` searches name/category/key/display/origin. `suggestKeys` returns free keys from a fixed pool excluding all bound keys and never changes bindings.
- UI: search via header, filter cycle All / Conflicts / Potential / Context, key summary lines, side panel with previous screen info and concise Input Scope routes, keybind list with conflict markers, detail panel with Rebind button and free-key chips.

## Pack X-Ray

`ModelResolver` (pure Java, unit-tested) selects a blockstate variant (including conservative multipart handling), resolves model parent chains and texture variables, and records honest notes for cycles, missing resources and unsupported/complex cases.

`PackXrayService` is on-demand only: `targetBlock(client)` reads the current `BlockHitResult`; `inspectBlock(client, blockId)` resolves blockstate/model/texture resource stacks through `ResourceManager.getResource/getResourceStack`, identifies the winner by matching `getResource` source pack id (stack order is lowest priority first), maps pack ids to labels (`PackRepository` titles, or `pack.mcmeta` description for `file/` folder/zip packs), builds a `BlockReport` with blockstate candidates, model chain, texture roles/candidates and notes, and caches reports (max 64) keyed to the current resource manager. `clearCache()` increments `cacheGeneration()` on resource reload.

`PackXrayTextureCache` loads bytes from the candidate stack resource (max 4 MB file), requires a valid PNG signature/IHDR before decode (`Texture preview requires a PNG file.`), decodes with `NativeImage` (512 px display max), registers a `DynamicTexture` through `TextureManager`, caches only successful previews in a max 24-entry access-order LRU, and releases textures on eviction, clear/reload and shutdown (only closing an image/texture on failed decode or registration). UI draws previews through `UiDraw.preview` → `GuiGraphics.blit(Identifier, x, y, x + w, y + h, 0.0F, 1.0F, 0.0F, 1.0F)`; on 1.21.11 the four floats are `(u0, u1, v0, v1)`, so the old `0, 0, 1, 1` call sampled a zero-width U column and rendered a solid color. No render/tick calls. Details and limitations: `PACK_XRAY.md`.

## Sound Inspector

Pure Java (`src/main/java/com/gingewe/control/sound`): `SoundResolver` merges `sounds.json` layers (records: `Layer`, `Variant`, `LayerInfo`, `Report`), appends variants, resets on `replace: true`, resolves unqualified names in the `minecraft` namespace to `<ns>:sounds/<path>.ogg`, labels `type: "event"` references, and records notes/bounds (16 layers, 24 variants, 32 notes). `filter` does case-insensitive AND-token matching; `qualify` validates/normalizes ids. `SoundMixer` provides 5% steps (`STEP=0.05`), clamping, percentage text and vanilla effective volume (master = own value, others = channel × master).

`SoundInspectorService` is on-demand: event list is the sorted union of `SoundManager.getAvailableSounds()` and `BuiltInRegistries.SOUND_EVENT`; report cache is keyed to the current resource manager (max 64) and cleared on reload (`cacheGeneration()`). Inspection reads `ResourceManager.getResourceStack(<ns>:sounds.json)` in low-to-high priority order (1 MB per layer), resolves each file variant's stack via `PackXrayService.inspectResource`, uses shared `PackXrayService.packLabels(client)`, and records extra notes for missing resources/layers. Preview uses `SoundEvent.createVariableRangeEvent` + `SimpleSoundInstance.forUI(event, 1.0F, 1.0F)` and `SoundManager.play` result reporting (UI + Master, same route as vanilla previews). Channel values use `Options.getSoundSourceOptionInstance(source).set(...)`, `options.save()` and `SoundManager.refreshCategoryVolume(source)`; only explicit mixer clicks write settings. Channel labels use `Language.getInstance().getOrDefault("soundCategory.<name>")` with English fallbacks and short labels for narrow cells; subtitles use the same language lookup.

Control Home → Sound page: mixer card (11 `SoundSource` channels; two columns at content width ≥250 px, one column below; 17×13 `-`/`+` in 5% steps, percentage, effective bar, `Sound settings` opens vanilla `SoundOptionsScreen`, note explaining channel vs effective volume), searchable event list (6 visible rows, wheel and scrollbar, Up/Down/Enter, default `minecraft:ui.button.click` scrolled into view), selected-event detail card (Event, Registry, Subtitle, winning `sounds.json` pack and layers/shadowed packs, preview status, notes, up to 8 variants with resource path/event reference, pack, vol/pitch/weight/attenuation/stream/preload, winner/shadowed/missing-file state, playback-category caveat). Resource reload resets selection/report/status. No new hooks, mixins, framebuffers or per-frame allocations. Details: `SOUND_INSPECTOR.md`.

## Performance Lab

Pure Java (`src/main/java/com/gingewe/control/perf`):

- `TimedSampleWindow` (live frame window: 10 s, max 8192 samples; older samples expire relative to the latest sample; actual retained duration shrinks above ~819 FPS and is exposed through `FrameStats.windowSeconds()`) and `SampleBuffer` (live tick window: 200 ticks); `FrameHistory` bounded time-based graph history (60 buckets × 250 ms = 15 s, worst frame per bucket); `OptimizationModCatalog` pure list of diagnostic optimization mods including Polydium; `SessionGuard` pure sampling/recording gate that rejects inactive or duplicate starts; `SampleAccumulator` bounded fixed histogram (about 872 KB for both accumulators, allocated only while a manual session records) tracks whole-recording count, active duration, mean, percentiles and spikes; `FrameStats` computes average FPS and nearest-rank lows: 1% low = p99 frame time, 5% low = p95; spike threshold `max(2 × median, 33.34 ms)`.
- `TickStats` computes average/p95 tick ms.
- `BenchmarkSession` (includes `windowSeconds` active time, `elapsedSeconds` wall-clock duration and `samples`), `BenchmarkComparison` (observed differences only, computed from display-rounded values so delta/sign/color/`changed()` agree and zero is unsigned; spike comparison is duration-normalized spike rate per minute), `SessionStore` (max 12, atomic JSON at `config/control-benchmarks.json`; load keeps the newest 12), `PerformanceExport` (sanitized local JSON with privacy note and optional compatibility notes; no player/server/world/chat/token/path fields).
- `EnvironmentCompatibility` derives local caution notes from loaded mod IDs/versions (VulkanMod with Sodium/Iris, VulkanMod + Polydium conflict/failed isolated startup, Sodium/Iris pairing, ImmediatelyFast on VulkanMod, verified VulkanMod isolated startup with unverified interactive UI) without claiming interactive rendering.

Client (`PerformanceLabService`): active only when enabled; `GameRendererMixin` calls `ControlClient.onRenderFrame()` once per rendered frame and feeds frame intervals into `TimedSampleWindow` plus the bounded session accumulator while recording (`LIVE_WINDOW_SECONDS=10.0`, `LIVE_MAX_SAMPLES=TimedSampleWindow.MAX_SAMPLES`); client tick events sample tick duration; `PerformanceLabService.usedMemoryMb()/maxMemoryMb()` read runtime memory; snapshots computed only on UI refresh (throttled 500 ms, immediate on recording/pause state change); `startSession` uses `SessionGuard.tryStart()` and returns false while inactive or already recording. Page shows five cards (`AVERAGE FPS` with subtext `last X s`/`no samples yet` derived from `FrameStats.windowSeconds()`, separate `MINECRAFT NOW` from `Minecraft.getFps()` with `1 s counter`, `1% LOW` with `p99 in window`, `5% LOW` with `p95 in window`, `JVM MEMORY`), live frame-time graph with millisecond y-axis labels (spikes highlighted, `Last 15 s`), tick/memory, manual benchmark start/stop/reset/clear with recording label, active/elapsed duration, frame count and pause state, measurement notes (including the 10 s / 8192-sample cap and Minecraft's counter continuing while paused), A/B saved sessions with responsive four-column/stacked comparison, environment/optimization mods from `EnvironmentInfo`/`OptimizationModCatalog` (including Polydium), and copy diagnostics. Wrapped notes/cards use dynamic heights; the Overview performance card refreshes while open and shows `avg, last X s`/`recording avg`. It never changes graphics settings and contains no optimizer.

## Change Receipt

Pure Java (`src/main/java/com/gingewe/control/receipt`): `ModEntry`, `ClientBaseline` (mod metadata, selected supported Minecraft client options such as render distance, graphics preset, max FPS, vsync, bobView, GUI scale, particles, mipmap levels, clouds, entity shadows, etc., and environment labels), `BaselineStore` (1 MB cap, atomic JSON at `config/control-baseline.json`, rejects malformed/empty/oversized/future-schema files, backs up rejected files to `.corrupt` without rewriting future files, skips `.corrupt` copies above 1 MB), `ReceiptDiff` (added/removed/updated mods, setting changes, sanitized non-causal support report with exact transitions; without a baseline it returns an explicit no-baseline report with no diff sections). `ChangeReceiptService` captures current client state, returns an empty diff with no baseline, rolls back in-memory baseline if save fails, exposes a recovery notice shown in the UI until a successful save; no mod installation, deletion or rollback.

Read-only mod folder health (`src/main/java/com/gingewe/control/health`): `ModHealthService` builds a sanitized `ModHealthSnapshot` from `FabricLoader.getAllMods()` (nested mods, `provides` aliases, built-in modules, Loader-evaluated `ModDependency.matches`) and runs `ModHealthScanner.scan(Path modsDir, ModHealthSnapshot snapshot)` asynchronously on a daemon worker. The scanner opens top-level `.jar` files with `ZipFile`, reads `fabric.mod.json` and ZIP entry names, and returns a bounded `ModHealthReport` (512 JARs, 256 KB metadata, 20,000 entries/JAR, 50,000 resource paths, 200 issues, 40 resource overlaps, 4096 resolved mods, 128 dependencies/mod, 20,000 dependency checks, 64 provides/mod, 32 mixin checks). Installed JARs and active mods are counted separately; installed-not-loaded JARs get INFO and are not dependency-verified; matching `BREAKS` is ERROR, matching `CONFLICTS` is INFO soft, reciprocal declarations are deduplicated; resource overlaps are INFO; malformed archives including `ZipError` are bounded errors. In 0.4.0 the Diagnostics page renders the complete Change Receipt section before `drawModHealthCard` (`receiptDetailsBottom`/`modHealthCardTop` expose the separation), so Mod Health follows all Change Receipt cards; `drawModHealthCard` shows the summary (wraps up to 2 lines) and up to six collapsed issue lines with Scan/Copy buttons; when more findings exist it shows `Show all N`/`Show less`, expands up to 12 wrapped lines per finding in the scrollable page (height from `healthIssueHeight`), and resets expansion when a new report arrives. The latest report and version are read atomically through an immutable `ReportSnapshot`; scanner notes (truncation and nested jars) are kept without pre-capping and shown in the card (up to four wrapped lines plus a more-notes marker). Expansion resets on a new report/version and when a scan starts. The latest result survives page switches and reopen. The report is sanitized and contains no absolute path. Details: `MOD_HEALTH.md`.

## Fabric Client GameTest

`build.gradle` configures `fabricApi.configureTests` with `createSourceSet = true`, `modId = "control-test"`, `enableGameTests = false`, `enableClientGameTests = true`, `eula = true`, `clearRunDirectory = true`, `username = "Player0"`. `ControlClientGameTest.runTest` creates isolated flat worlds through Fabric's test world builder, drives real input via `TestInput`, inspects live client state through `runOnClient`/`computeOnClient`, and saves screenshots with `TestScreenshotOptions` outside the cleared run directory (`artifacts/phase4/screenshots` or `artifacts/phase4/compat-screenshots` when optional mods are loaded). `clearGameTestConfig` (a Gradle `Delete` task) removes stale test `config/control.json` before each run without touching the normal client. The optional `-PcontrolCompatMods` property adds verified Modrinth mods only for compatibility runs.

## Quick Actions

`QuickActionRegistry` stores explicitly registered `ActionSpec` + `Runnable` entries with unique ids. Handlers close over client screens only (vanilla options screens, Control pages, clipboard copy actions, trace clear, optional Mod Menu config screens). The palette also searches keybinds and installed mod metadata as read-only results, capped at 8 per group. Overview global search reuses the same registry, modules and keybind data. `/control` client command opens Control Home and optionally a page; in 0.4.0 the `/control open <page>` branches are generated from `ControlPage.commandKeys()` so the command tree matches `fromKey()` exactly.

## Optional Mod Menu integration

`ModMenuIntegration` checks `FabricLoader.isModLoaded("modmenu")` and, only then, resolves three public methods of Mod Menu 17.x via reflection:

- `ModMenuApi.createModsScreen(Screen)`
- `ModMenu.hasConfigScreen(String)`
- `ModMenu.getConfigScreen(String, Screen)`

This keeps Control independent of any specific Mod Menu or mapping version and avoids adding a runtime dependency.

## Configuration persistence

- Path: `<Fabric config dir>/control.json`.
- `ControlConfig.CURRENT_VERSION = 3`; fields: hotkeys (defaults Control Home `key.keyboard.f10`, Input Scope arm `key.keyboard.i`), module flags (`inputScopeEnabled=false`, `inspectorEnabled=true`, `quickActionsEnabled=true`, `packXrayEnabled=true`, `soundInspectorEnabled=true`, `performanceLabEnabled=false`, `changeReceiptEnabled=true`), `accentColor` (blue default; validated against palette keys), `reducedMotion=false`, `favoriteTools` (empty default, max 8) and `sidebarShortcuts` (empty default, max 4). Version-1 configs migrate with Sound Inspector enabled and no recovery message; version-2 configs keep explicit module flags (including `soundInspectorEnabled=false`) and migrate with empty navigation lists. Invalid/duplicate/over-limit tool ids are sanitized. Existing files keep their stored hotkeys, including legacy `H`/`O` values; deleting the file yields F10. At startup `HotkeyPreference.choose` prefers a custom binding already saved in `options.txt` over a stale config value.
- `ConfigStore.load` returns defaults when missing, repairs invalid field values, and recovers from malformed JSON, empty files, files over 256 KB or newer config versions by copying the original to `control.json.corrupt` and returning defaults; 0.3.1 skips the `.corrupt` copy when the original exceeds 1 MB and reports the skip. `LoadResult` carries a `migrated` flag (true when an older version was upgraded without recovery); `ControlClient.onInitializeClient` saves migrated non-recovered configs immediately in 0.4.0.
- `ConfigStore.save` writes to `control.json.tmp` then moves with `ATOMIC_MOVE` when supported, falling back to a normal replace move. Saves run after each change and on client stop.

## Build and version notes

- Loom plugin `net.fabricmc.fabric-loom-remap` 1.17.21 (1.21.11 is obfuscated). Loom 1.18+ requires a Java 25 Gradle JVM, so 1.17.21 is the newest line that runs on Java 21.
- Gradle wrapper 9.8.2, Fabric Loader 0.20.1, Fabric API 0.141.7+1.21.11, official Mojang mappings via `loom.officialMojangMappings()`.
- `splitEnvironmentSourceSets()` is used: only the client entrypoint exists; `fabric.mod.json` declares `environment: client`.
- Loom 1.17 remaps mixin annotations directly in the production JAR. Verified in `control-0.1.1-alpha.jar`, `control-0.2.0-alpha.jar`, `control-0.2.1-alpha.jar`, `control-0.3.0-alpha.jar`, `control-0.3.1-alpha.jar`, `control-0.3.2-alpha.jar`, `control-0.3.3-alpha.jar`, `control-0.3.4-alpha.jar`, `control-0.3.5-alpha.jar` and `control-0.3.6-alpha.jar` (the 0.4.0 JAR passes the production packaging test; no new mixins were added in 0.4.0): `KeyboardHandlerMixin` targets `net/minecraft/class_309` / `method_1466`, `KeyMappingMixin` targets `net/minecraft/class_3675$class_306` / `method_1416`.
- `withSourcesJar()` is intentionally disabled. A sources JAR contains `fabric.mod.json` and mixin configs but no compiled classes, so Fabric Loader registers it as a broken mod and crashes during Mixin `PREPARE`. Only `build/libs/control-<version>.jar` (the remapped production JAR) is installable. `ProductionJarPackagingTest` (4 unit tests, run after `remapJar`) verifies the JAR contains all declared mixin classes, has an expanded version and client entrypoint, contains the mod icon entry, contains no `.java` files, and that `build/libs` contains exactly one production JAR (no `-sources.jar` or `-dev.jar`).
