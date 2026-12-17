# Mod folder health (read-only)

Control `0.4.0-alpha` retains the lightweight, read-only structural scan of the local `mods/` folder inside the **Diagnostics** page (the former Change Receipt page; introduced in 0.3.2, false-positive fixes in 0.3.3, expandable findings and scanner notes in 0.3.4, atomic snapshot in the 0.3.4 audit, retitled/grouped with Change Receipt in 0.3.6 and moved after the complete Change Receipt section in 0.4.0). It is not a new sidebar page or module and shares Change Receipt's local metadata approach. No mods are loaded, executed, changed, downloaded or deleted.

## What it checks

The scan combines two read-only sources:

1. **Fabric Loader resolved metadata** (`FabricLoader.getAllMods()`, converted by `ModHealthService` into a sanitized `ModHealthSnapshot`): active mods, nested jar mods, `provides` aliases, built-in modules, and Loader-evaluated `ModDependency.matches` version predicates. This is the source of truth for dependency, break and conflict checks.
2. **Top-level `mods/*.jar` files** opened with `ZipFile`: `fabric.mod.json` and ZIP entry names for installed-file checks.

Checks and severities:

- unreadable or non-ZIP `.jar` files (ERROR);
- missing, malformed, non-object, oversized (> 256 KB) or id-less `fabric.mod.json` (ERROR);
- missing mod version (WARNING);
- duplicate mod IDs across installed JARs (ERROR), and an installed JAR whose ID is already loaded from another file (ERROR);
- missing required dependencies (`depends`) against Loader's resolved mod list, including version-range mismatch (WARNING); built-in modules and `provides` aliases satisfy dependencies;
- declared `breaks` whose installed version matches the declared range (ERROR); reciprocal declarations are deduplicated as "Mutual declared break";
- declared `conflicts` whose installed version matches the declared range (INFO, soft: Fabric Loader does not block loading); reciprocal declarations are deduplicated as "Mutual declared conflict";
- non-matching version ranges produce no issue;
- `environment: "server"` mods in the client `mods/` folder or active in the client environment (WARNING);
- declared mixin configs and access wideners that are missing from the same JAR (WARNING);
- duplicate `assets/` or `data/` resource paths between different JARs (INFO: resolved by mod order, usually harmless);
- installed JARs that are not loaded in this session (INFO: not dependency-verified; restart Minecraft and scan again);
- nested jar entries are noted; nested mods are taken from Loader's resolved metadata, not read directly.

Installed files (`jarsScanned`) and actively loaded mods (`activeMods`, excluding built-in modules) are reported separately; the report also shows `nestedMods` and `builtinMods`.

## What it does not do

- It does not load mod classes, run Mixin, inspect nested jar contents directly, parse access wideners, or diagnose crashes.
- It does not verify dependencies of installed JARs that are not active in the current session.
- Resource-path overlaps are informational; two mods may intentionally ship the same path.
- It does not check server-side mods, world data, player data or remote modpacks.
- Findings are hints, not proof that a mod caused a crash. The report says so explicitly.

## Bounds and privacy

- Max 512 JARs, 256 KB metadata per JAR, 20,000 ZIP entries per JAR, 50,000 tracked resource paths, 200 reported issues, 40 resource-overlap issues, 4096 resolved mods, 128 dependencies per mod, 20,000 dependency checks, 64 provides per mod and 32 mixin checks. Truncation is reported in the result and notes (including resolved-mod and provided-alias truncation) are kept without pre-capping, so the UI can show them.
- The report contains only folder-relative JAR names, mod IDs/names/versions, resource paths and structural messages. It never includes absolute filesystem paths, player names, server addresses, world names, chat or tokens.
- The scan runs only when the user presses **Scan mods folder**. It performs no network access and writes no files. **Copy health report** copies the sanitized plain-text report to the clipboard only when pressed.
- The scan runs asynchronously on a single daemon worker (`Control-ModHealth`) so the render thread is not blocked. The latest result is kept across page switches and screen reopen until the client stops.
- The UI shows the summary (wrapping up to two lines when needed) and collapsed findings show up to six issue lines. When there are more than six findings a `Show all N` button expands the full list in place (each finding wraps up to 12 lines; the page scrolls) and becomes `Show less`; expansion resets when a new report/version arrives or a scan starts. Scan notes (truncation, nested jars) render below findings with wrapped dynamic height, up to four lines, followed by `... more notes in copied report.` when more exist. The full sanitized report is always available through the copy button. In 0.4.0 the Mod Health card follows the complete Change Receipt section on the Diagnostics page; at narrow heights (427x240) the card and its scan/copy/expand controls are reached by scrolling.

## Implementation

- Pure Java (`src/main/java/com/gingewe/control/health`): `ModHealthIssue`, `ModHealthReport`, `ModHealthScanner`, `ModHealthSnapshot`, `ResolvedMod`, `ResolvedDependency`.
- Client wrapper (`src/client/java/com/gingewe/control/client/ModHealthService.java`): resolves `<game dir>/mods`, builds the sanitized Loader snapshot and runs the scan asynchronously. The latest report and version are exposed together as an immutable atomic `ReportSnapshot` (`snapshot()`), avoiding torn reads between fields.
- UI: `ControlHomeScreen.drawModHealthCard` in `drawReceiptPage`; fields include `healthService.snapshot()`, `healthExpandButtonX/Y/W/H`, `healthExpanded`, `healthNoteLines`/`healthMoreNotes`/`healthNoteWidth`/`healthNoteReport` plus `healthScanButtonX/Y/W/H` and `healthCopyButtonX/Y/W/H`. Expanded issue heights use `healthIssueHeight(issue, tw)` and wrapped text up to 12 lines; description and notes add dynamic height. Expansion resets on report/version change and when a scan starts.
- Tests: `ModHealthScannerTest` (10 tests: clean folder with built-ins/`provides`/present mixin/access widener, duplicate IDs, missing dependency, version-range mismatch, declared breaks/conflicts present/absent, mutual dedup, malformed/unreadable/non-Fabric/oversized JARs, missing mixin/access widener, server-only, resource overlap INFO, installed-not-loaded INFO, missing folder, nested jars, snapshot truncation notes/flags, sanitized report) and the Change Receipt GameTest section with synthetic JARs (three JARs / 10 findings, nested-jar metadata), async completion, separate counts, page preservation, clipboard copy, expand/collapse with increased scroll content, nested-jar scan notes, expansion reset on a new report, and screenshots `12d-home-receipt-health.png`, `12d-home-receipt-health-expanded.png` and `12d-home-receipt-health-expanded-lower.png`.

## Verified (2026-12-17, 0.3.4-alpha checks retained through 0.4.0-alpha; 0.4.0 checks below)

- `./gradlew build --console=plain`: 104 unit tests pass, including 10 `ModHealthScannerTest` tests, 4 `SessionGuardTest` tests, 4 `TimedSampleWindowTest` tests and 1 `OptimizationModCatalogTest` test; the snapshot truncation test builds a heavy mod with 133 dependencies/69 provides plus 4097 extra mods and checks `activeMods()==MAX_RESOLVED_MODS`, `truncated()`, notes and the report's truncation line.
- Clean GameTest: 429 checks pass, 0 failures (56 screenshots); expanded synthetic findings show 10 findings, `Show all 10` expands, `pageMaxScroll` increases, wrapped lower content is reachable, the nested-jar scan note is shown, a new report resets expansion, and `Show less` collapses. Reviewed `12d-home-receipt-health.png`, `12d-home-receipt-health-expanded.png` and `12d-home-receipt-health-expanded-lower.png` (note visible under findings).
- Compatibility GameTest: 441 checks pass, 0 failures (58 screenshots).
- 0.4.0 clean/compat GameTests (539/551 checks) re-verify health scan, copy, expand/collapse and notes after scrolling each control into view on the reordered Diagnostics page; `receiptDetailsBottom <= modHealthCardTop` confirms Mod Health follows the complete Change Receipt section; screenshots `12d-home-receipt-health.png` and `-expanded.png` reviewed in both runs.
- **Owner manual pass on `0.3.3-alpha` (personal OneClient `1.4.45` + Polydium + Vulkan, 2026-12-17)**: Mod Health passed and reported **145 JARs installed, 405 loaded mods, 0 errors, 0 warnings, 3 informational resource overlaps**. Personal install untouched by automated runs.
- Earlier isolated full OneClient health verification with a temporary probe mod (`0.3.3-alpha`, local isolated copy; personal install untouched): **149 JARs installed, 407 mods loaded, 0 errors, 0 warnings**, 2 INFO resource overlaps (`respackopts`/`modmenu`, `shieldstatus`/`shieldfixes`), `truncated=false`; full OneClient startup `STARTUP_OK`; Vulkan confirmed on NVIDIA GTX 1660 SUPER.

## Manual follow-up

- Owner visual/interactive pass with `control-0.4.0-alpha.jar` on the real OneClient `1.4.45`/Vulkan install, including scrolling to Mod Health after Change Receipt and `Show all N`/`Show less` on real findings.
- Decide whether nested-jar file-level scanning is worth the added complexity; nested mods are already covered through Loader metadata.
