# Navigation, Tools and Diagnostics

Control `0.3.6-alpha` reorganizes the dashboard around a small primary sidebar and a central Tools page; `0.4.0-alpha` stabilizes that model and fixes review findings. Existing pages, hotkeys, deep links and module settings are preserved.

## Primary sidebar

The sidebar shows six primary entries:

1. **Overview** — status, search and quick links.
2. **Tools** — searchable tool cards, favorites and optional sidebar shortcuts.
3. **Diagnostics** — Change Receipt and Mod Health grouped together.
4. **Performance Lab** — kept as a top-level entry because it is a primary workflow.
5. **Settings** — hotkeys, accent, reduced motion and config status.
6. **About** — version, environment and optional components.

Tool pages (`Modules`, `Inspector`, `Quick Actions`, `Pack X-Ray`, `Sound`) are reached from Tools, Quick Actions, deep links or optional sidebar shortcuts. When a tool page is open, the primary **Tools** entry stays highlighted.

## Tools page

The Tools page contains six searchable cards:

| Tool | Opens | Notes |
| --- | --- | --- |
| Inspector | `INSPECTOR` | Keybinds, conflicts, origins and routes |
| Quick Actions | `QUICK_ACTIONS` | Searchable action palette |
| Pack X-Ray | `PACK_XRAY` | Resource-pack block inspection |
| Sound Inspector | `SOUND` | Sound events, packs and vanilla channel mixer |
| Input Scope | `MODULES` filtered to Input Scope | Experimental, off by default |
| Modules | `MODULES` | Enable, disable and configure all modules |

- Search filters cards by name, category, description and id.
- **All** and **Favorites N** chips filter the card grid.
- The star button toggles a favorite. Favorites persist in `control.json`.
- The pin button toggles an optional sidebar shortcut. Pinned tools appear under **SHORTCUTS** in the sidebar and persist in `control.json`.
- Clicking a card opens the tool. `Up`/`Down` selects a card and `Enter` opens it.
- Limits: 8 favorites and 4 sidebar shortcuts. Invalid or duplicate ids are removed on load. At the shortcut limit the action is rejected with visible feedback (`Shortcut limit: 4 max.`), and nothing is saved.
- Keyboard selection (`Up`/`Down`) scrolls the selected card into the visible body; moving to the first card resets page scroll to 0. Selected/favorite/pin bounds reset when a card scrolls out of view.
- The toolbar hint sits beside the filter chips when it fits and moves to a second line at narrow widths (for example 427x240); it no longer disappears.

## Diagnostics

`ControlPage.RECEIPT` is now titled **Diagnostics** with the subtitle **Change Receipt and Mod Health**. Change Receipt renders as one contiguous section first (baseline, diff/settings, support report preview and note), followed by the Mod Health card, in one scrollable view. At narrow heights Mod Health controls are reached by scrolling; the page exposes `receiptDetailsBottom` and `modHealthCardTop` for the ordering check. If Change Receipt is disabled, its disabled card still offers a direct enable button, and Mod Health remains available below it.

## Preserved routes and actions

- All existing `ControlPage` enum names remain valid for `/control open <page>` and `ControlPage.fromKey`.
- In 0.4.0 `/control open` registers every key from `ControlPage.commandKeys()`, generated from the same alias map as `fromKey`, so every documented alias is available as a command key (earlier builds missed some aliases such as `modhealth`, `performance_lab`, `sound_inspector` and `home`).
- Existing aliases remain: `actions`, `xray`, `packxray`, `perf`, `sounds`, `mixer`.
- New aliases: `diagnostics`, `health`, `mod_health`, `modhealth`, `change_receipt` → `RECEIPT`; `home` → `OVERVIEW`; `performance_lab` → `PERFORMANCE`; `sound_inspector` → `SOUND`.
- Existing Quick Action ids remain unchanged. New actions: `control.open_tools` and `control.open_diagnostics`.
- Hotkeys (`F10` default Control Home, `I` Input Scope arm), module flags and existing config values are unchanged.

## Config version 3

`ControlConfig.CURRENT_VERSION = 3` adds:

- `favoriteTools` — list of tool ids, empty by default.
- `sidebarShortcuts` — list of tool ids, empty by default (shortcuts are opt-in).

Migration rules:

- Version 1 configs still enable Sound Inspector and migrate to version 3 without a recovery message.
- Version 2 configs keep their explicit module flags, including `soundInspectorEnabled = false`, and migrate to version 3 with empty navigation lists.
- Invalid, duplicate or over-limit tool ids are sanitized; repaired files report the standard invalid-config message.

## 0.4.0 shared model and polish

- `ControlPage` moved to `src/main/java/com/gingewe/control/navigation/ControlPage.java`; new pure-Java `ToolCatalog` holds the six tool records (id, name, short name, category, description, module id, experimental flag) and `ToolCatalog.ids()`. `ControlConfig.KNOWN_TOOLS` aliases the catalog, so config sanitization, UI cards and tests use one source of truth.
- `ControlClient` toggle methods return explicit `ToggleResult` (`ADDED`, `REMOVED`, `LIMIT_REACHED`, `IGNORED`).
- `ConfigStore.LoadResult` includes `migrated`; a migrated config that was not recovered is saved immediately at client initialization, so version-1/2 files are upgraded on disk without waiting for a settings change.
- Sidebar shortcut list, Tools favorites label and per-card status labels are cached in `refreshCaches()`; `ModuleRegistry.size()` avoids copying the module list for the Tools status line.
- Sidebar labels degrade progressively (`Performance Lab` → `Performance` → `Perf`; `Diagnostics` → `Diag`; compact Overview/Settings only when needed). At 427x240 this keeps `Performance` visible.

## UI and compatibility

- New code-drawn icons: `TOOLS`, `DIAGNOSTICS`, `STAR`, `PIN`. No new mixins, dependencies, networking or framebuffers were added; the 0.4.0 pass also removes per-frame list/label allocations on the Tools/sidebar path.
- The Tools page uses the existing scroll container, wrap cache and native `GuiGraphics` fills/text.
- Screenshot review covers Tools at 427x240, 640x360, 854x480 and 1280x720, plus favorites, pinned shortcuts, shortcut limit feedback, Diagnostics and narrow layouts.

## Verification

- Unit tests: 127 total, 0 failures/errors/skipped, including `ControlPageTest` (primary sidebar, aliases, `commandKeys`) and `ToolCatalogTest` (catalog order/ids/config parity).
- Clean Fabric Client GameTest: 539 checks, 72 screenshots.
- Compatibility GameTest (Sodium, Iris, ImmediatelyFast, Mod Menu): 551 checks, 74 screenshots.
- GameTest checks cover Tools search, card open, keyboard selection/scroll reset, favorite/pin persistence, pin limit rejection/feedback, Favorites filter, sidebar shortcut open, Diagnostics grouping/order (`receiptDetailsBottom <= modHealthCardTop`), health controls reached by scrolling, deep-link aliases and full command-key registration, Quick Action entries, module toggles and on-disk config parity.
