# Research: next Control capabilities (2026-12-17)

Question: after Inspector/Pack X-Ray/Performance Lab/Change Receipt/Mod Health, which next capability is genuinely useful, fits Control's read-only diagnostic identity, and is feasible in 1.21.11 without new dependencies, networking, mixins or per-frame render work?

Candidates considered: **Sound Inspector/Mixer**, **deeper Inspector functionality**, **resource diagnostics** and **configuration tools**. Sound Inspector/Mixer was selected and prototyped in `0.3.5-alpha`; see [SOUND_INSPECTOR.md](../SOUND_INSPECTOR.md).

## Community sound-mod landscape

Exa/web search on 2026-12-17 found a crowded field around **changing** individual sounds:

| Mod | Observed features | Overlap with proposed Control Sound Inspector |
| --- | --- | --- |
| [Enhanced Sound Control](https://modrinth.com/mod/enhanced-sound-control) | Per-sound volume 0–200%, play-frequency thinning, silent mode, recent-sounds feed, searchable all-sounds list, edited tab, edit panel with Test/Reset and auto-save | High for per-sound volume, frequency, recent sounds, preview and editing |
| [Sound Sculptor](https://www.curseforge.com/minecraft/mc-mods/sound-sculptor) | Mute/boost/rate-limit any sound (global or zones), search with patterns and recently played, subtitle labels, hearing-safety boost confirmation, cues for muted sounds | High for per-sound control, zones, recent sounds and search |
| [Sound Control](https://modrinth.com/mod/sound_control) | Basic/Advanced/Mods management modes, per-sound volume/mute, profiles, world-specific audio zones, real-time sound discovery | High for per-sound volume, profiles, zones and discovery |
| [BetterSoundMixer](https://modrinth.com/mod/bettersoundmixer) | Per-category, per-mob and per-sound-event/ogg volume, volume boost up to 300% | High for per-sound/mob control and category adjustments |
| [SoundTweaks](https://modrinth.com/mod/sound-tweaks) | Per-sound and per-block sliders 0–100%, category/object dropdown filters and search | High for per-sound editing; category mixer is already covered by vanilla Sound settings |
| [Controllable Sounds](https://www.curseforge.com/minecraft/mc-mods/controllable-sounds) | Individual 0–200% slider for ~1,800 sounds, search, ~360 groups, icons | High for per-sound editing UI |
| [SoundPlus+](https://www.curseforge.com/minecraft/mc-mods/soundplus) | Replace combat sound categories with other sounds or custom MP3/OGG files | Adjacent; focuses on replacement, not explanation |

Conclusion: another per-sound mute/volume/frequency/profile mod would be redundant and would pull Control toward settings-writing tools with established competitors. The uncontested, Control-shaped question is: **which `sounds.json` layers and `.ogg` files actually define this sound event, which pack wins, what is missing, and what will preview play?** A compact mixer for the existing 11 vanilla channels gives a safe, useful companion without duplicating per-sound overrides.

## Candidate comparison

| Candidate | Genuine user value | Overlap / duplication risk | Feasibility in Control | Decision |
| --- | --- | --- | --- | --- |
| **Sound Inspector/Mixer** | Explain sound events across `sounds.json` layers, `replace`/append merges, pack winners, missing files, event references and subtitles; preview; adjust vanilla channels | Per-sound editing is crowded (table above), but pack/source explanation is not a common feature of those mods | High: pure-Java resolver + resource-stack reads + vanilla `OptionInstance`/`SoundManager` APIs; no mixins or deps | **Selected and implemented in 0.3.5-alpha** |
| Deeper Inspector | More widget detail, screen tree depth, property viewing/editing | [Control Freak / Input Tweaks](https://modrinth.com/mod/sound_control) style remappers, full remappers, and GUI Inspector already own deep widget trees and bulk remapping; Control deliberately stays one-at-a-time rebind and previous-screen inspection | Medium: more UI and reflection/API risk; property editing crosses into debug-tool territory | Deferred; incremental only, e.g. clearer widget roles, not a remapper |
| Resource diagnostics | Pack ordering, shadowed resources, namespace coverage, broken references, pack metadata | Pack X-Ray already explains block/model/texture stacks; Mod Health covers resource overlaps between JARs; a generic resource browser grows large and overlaps both | Medium-high for sound; broader scanner duplicates existing features | Sound-specific explanation selected as the wedge; generic resource explorer deferred |
| Configuration tools | Presets, backups/restore, diffing across sessions, one-click toggles | ConfigGuard-like mods and Mod Menu/config libraries own snapshots, visual diff and restore; Change Receipt already covers mod/setting baseline and non-causal support reports | Medium, but writing/restoring many settings increases support/security risk and duplicates established tools | Deferred; keep Change Receipt and vanilla settings entry points |

## Verified vanilla 1.21.11 sound model (basis for the prototype)

- `SoundManager` loads every pack copy of `assets/<namespace>/sounds.json` in resource-pack stack order (lowest to highest priority) and merges entries. Later layers append variants; `replace: true` starts a new definition; a layer can set the subtitle. Control passes `ResourceManager.getResourceStack(soundsJson)` in that same order to the pure resolver so the merged result matches the game.
- Sound names in `sounds.json` are resource locations parsed with `Identifier.parse`; an unqualified name such as `dig/stone1` therefore resolves in the `minecraft` namespace to `minecraft:sounds/dig/stone1.ogg`.
- `type: "event"` variants point at another sound event rather than a file. Missing `.ogg` files are skipped by the game when loading; Control lists authored variants honestly and warns when no candidate file exists in the active stack.
- `SoundSource` has 11 vanilla channels (`MASTER`, `MUSIC`, `RECORDS`, `WEATHER`, `BLOCKS`, `HOSTILE`, `NEUTRAL`, `PLAYERS`, `AMBIENT`, `VOICE`, `UI`). Channel volumes are `OptionInstance<Double>` values in 5% slider steps; `Options.save()` persists them as `soundCategory_<name>:<value>` in `options.txt` and `SoundManager.refreshCategoryVolume` refreshes playback.
- The sound **category is not stored in `sounds.json`**; playback code chooses it (or `/playsound` supplies it). The UI says this explicitly instead of guessing.
- Vanilla `SoundPreviewHandler` builds a preview with the UI channel; `SimpleSoundInstance.forUI(event, 1.0F, 1.0F)` and `SoundManager.play` report `STARTED`/`STARTED_SILENTLY`/`NOT_STARTED`. The Sound Inspector preview uses the same route and says it uses UI + Master.
- Localized channel names come from `Language.getInstance().getOrDefault("soundCategory.<name>")` (for example `Master Volume`, `Jukebox/Note Blocks`, `Friendly Mobs`, `Ambient/Environment`, `Narrator/Voice`), with English fallbacks and short labels for narrow two-column cells.

## Selected prototype scope (0.3.5-alpha)

- Read-only `sounds.json` layer resolution with bounds (16 layers, 24 variants, 32 notes, 1 MB per JSON layer), case-insensitive token search, notes for malformed/invalid/truncated data.
- Client service over the active resource stack with pack labels shared with Pack X-Ray; winner/shadowed candidates for `sounds.json` and each `.ogg`; 64-report cache cleared on resource reload; event list is the union of `SoundManager.getAvailableSounds()` and the built-in sound event registry.
- Selected-event preview via the vanilla sound manager (UI + Master), reporting started/failed honestly.
- 11-channel vanilla mixer in 5% steps with effective-volume bars, `options.txt` persistence and a button to open vanilla Sound settings.
- New 7th module `sound_inspector` (default enabled) and 10th page `SOUND`; config version 2 migration enables Sound Inspector for version-1 configs while preserving an explicit version-2 `false`.
- No per-sound volume overrides, mute, frequency thinning, presets, zones, profiles, recent-sound feed or custom categories.

## Non-goals and risks

- **No duplicate audio-control mod**: per-sound editing is saturated; adding it would increase conflict/support surface without Control's differentiation.
- **No new mixins/dependencies/network**: all work uses existing resource, sound-manager and options APIs and local pack files.
- **Writes are vanilla-only**: only explicit mixer button clicks change channel values; preview is audible but does not change settings.
- **Honesty limits shown in UI/docs**: category is chosen by playback code; event references are not recursively expanded; missing files are listed with warnings; preview always uses UI + Master; only the active pack stack is inspected.
- **Small-window layout**: mixer switches from two columns to one below 250 px content width and uses short channel labels only when full translated labels do not fit.

## Sources

- [Enhanced Sound Control — Modrinth](https://modrinth.com/mod/enhanced-sound-control) / [CurseForge](https://www.curseforge.com/minecraft/mc-mods/enhanced-sound-control)
- [Sound Sculptor — CurseForge](https://www.curseforge.com/minecraft/mc-mods/sound-sculptor)
- [Sound Control — Modrinth](https://modrinth.com/mod/sound_control) / [Advanced Sound Control — CurseForge](https://www.curseforge.com/minecraft/mc-mods/advanced-sound-control)
- [BetterSoundMixer — Modrinth](https://modrinth.com/mod/bettersoundmixer)
- [SoundTweaks — Modrinth](https://modrinth.com/mod/sound-tweaks)
- [Controllable Sounds — CurseForge](https://www.curseforge.com/minecraft/mc-mods/controllable-sounds)
- [SoundPlus+ — CurseForge](https://www.curseforge.com/minecraft/mc-mods/soundplus)
- Minecraft 1.21.11 mapped sources/APIs verified through Loom: `SoundManager`, `SoundEngine`, `SimpleSoundInstance`, `SoundEvent`, `SoundSource`, `Options`, `OptionInstance`, `Language`, `ResourceManager`.
