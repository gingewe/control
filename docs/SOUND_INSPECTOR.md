# Sound Inspector — implementation and limits

Status: implemented and verified in `0.3.5-alpha`, retained unchanged through `0.4.0-alpha`. Read-only sound event resolution over the active resource-pack stack, a compact mixer for the 11 vanilla sound channels, and selected-event preview. It does not add per-sound volume overrides, mute lists, presets or frequency controls.

> `0.4.0-alpha` note: the Sound page is unchanged and remains reachable from the Tools page (Sound Inspector card), Quick Actions, deep links (`sounds`, `mixer`, `sound_inspector`) and optional pinned sidebar shortcuts. In 0.4.0 every documented `/control open` alias, including `sound_inspector`, is registered from `ControlPage.commandKeys()`. Config version 3 keeps `soundInspectorEnabled` and preserves explicit `false` when migrating from version 2.

## Why this shape

Community sound mods already compete on per-sound volume, mute, frequency, zones, profiles and recent-sound lists (see [capability research](research/2026-12-17-next-capabilities.md)). Control's useful gap is different: explain *why* a sound event sounds the way it does from its `sounds.json` layers and pack stack, show which `.ogg` files win or are missing, and offer a small mixer that writes only vanilla channel settings. That matches Control's read-only diagnostic identity and needs no mixins, networking or new dependencies.

## Verified Minecraft 1.21.11 APIs

| API | Behavior confirmed in source / runtime |
| --- | --- |
| `ResourceManager.getResourceStack(Identifier)` | Returns every `assets/<namespace>/sounds.json` candidate, lowest-priority pack first. Sound Inspector passes them in that order to the pure resolver. |
| `SoundManager.getAvailableSounds()` | Loaded sound event ids from `sounds.json`; Control unions these with `BuiltInRegistries.SOUND_EVENT.keySet()` so registered-but-missing events remain searchable. |
| `SoundManager.getSoundEvent(Identifier)` | Returns the loaded `SoundEvent` for a custom pack event; GameTest verifies the override pack event is present. |
| `SoundManager.play(SoundInstance)` | Returns `SoundEngine.PlayResult.STARTED`, `STARTED_SILENTLY` or `NOT_STARTED`. |
| `SoundEvent.createVariableRangeEvent(Identifier)` + `SimpleSoundInstance.forUI(SoundEvent, float pitch, float volume)` | Builds the preview instance through the UI channel, the same route as vanilla sound previews. Master multiplies it. |
| `Options.getSoundSourceOptionInstance(SoundSource).set(Double)` + `Options.save()` + `SoundManager.refreshCategoryVolume(SoundSource)` | Sets a vanilla channel value, persists `options.txt` (for example `soundCategory_master:0.95`), and refreshes the category. |
| `SoundSource` enum | 11 channels in order: `MASTER`, `MUSIC`, `RECORDS`, `WEATHER`, `BLOCKS`, `HOSTILE`, `NEUTRAL`, `PLAYERS`, `AMBIENT`, `VOICE`, `UI`; names `master`, `music`, `record`, `weather`, `block`, `hostile`, `neutral`, `player`, `ambient`, `voice`, `ui`. |
| `FileToIdConverter("sounds", ".ogg")` / `sounds.json` rules | File variants resolve to `<namespace>:sounds/<path>.ogg`; unqualified sound names use `Identifier.parse` and therefore default to the `minecraft` namespace. |
| `Language.getInstance().getOrDefault(key)` | Client translation lookup for channel labels and subtitles, with honest fallback to the raw key when no translation exists. |
| `SoundPreviewHandler` | Vanilla previews also use the UI channel and Master; the Sound Inspector page states that playback category is chosen by game code or `/playsound`, not by `sounds.json`. |

## Resolution semantics

Pure Java (`src/main/java/com/gingewe/control/sound/SoundResolver.java`, unit-tested) mirrors `SoundManager` merging:

- Layers are applied lowest priority to highest priority; every pack copy of `assets/<namespace>/sounds.json` is inspected.
- A normal layer appends its variants to earlier variants; the first layer that supplies a subtitle keeps it unless a later layer sets another subtitle.
- `replace: true` resets earlier variants and the subtitle before adding this layer's variants; the report notes the replacement and records `replacedEarlier`.
- `type: "event"` references another sound event; the variant is shown as `event -> <id>` and is not treated as an `.ogg` file. References are not expanded recursively.
- Malformed JSON, non-object entries, invalid names, invalid volume/pitch/weight, invalid types, missing `sounds` arrays and unreadable layers are skipped with notes instead of failing the page.
- Bounds: at most 16 `sounds.json` layers, 24 active variants and 32 notes per report; JSON layer reads are capped at 1 MB. Truncation is reported as a note.
- Missing `.ogg` files are still shown as authored variants, with a `Missing file` warning, because Minecraft skips missing files when loading.
- `SoundResolver.filter(ids, query)` performs case-insensitive AND-token matching for the search box.

## Mixer

Pure Java (`src/main/java/com/gingewe/control/sound/SoundMixer.java`, unit-tested) provides 5% steps (`STEP = 0.05`), clamping to 0–1, percentage text and vanilla effective-volume math:

- `MASTER` effective volume equals its own value.
- Every other channel's effective volume is `channel × master`.
- Note on the page: `Percent is the channel setting. Effective volume is channel x Master; bars show effective level. Controls match vanilla Sound settings.`

`SoundInspectorService.setSourceVolume` uses the vanilla `OptionInstance`, saves `options.txt` and refreshes the category. Only an explicit `-`/`+` click changes a setting. The page also has a `Sound settings` button that opens the real vanilla `SoundOptionsScreen`; no custom presets or profiles exist.

## UI and module wiring

- New 7th module `sound_inspector` — **Sound Inspector**, default enabled, not experimental. Registered after Pack X-Ray in `ControlClient`.
- New 10th page `SOUND("Sound", "Events, packs and mixer")`, inserted after Pack X-Ray; `ControlPage.fromKey` accepts `sounds` and `mixer` aliases. New code-drawn `UiDraw.Icon.SOUND` speaker icon.
- Configuration `CURRENT_VERSION = 2`: loading a version-1 config enables `soundInspectorEnabled` and writes version 2 without a recovery message; explicit `false` in a version-2 config is preserved. Config saves remain atomic and validated.
- Searchable sound event list (6 visible rows, wheel and drag-free scrollbar, Up/Down selection, Enter/Preview button preview). Default selection on a blank search is `minecraft:ui.button.click` and the list scrolls to it.
- Mixer card: 11 channels in two columns when content width is at least 250 px, one column below; `-`/`+` 17×13 buttons in 5% steps; percentage text; effective-level bar. Full translated channel labels are used when they fit, with short English labels (`Master`, `Jukebox`, `Friendly`, `Ambient`, etc.) in narrow cells. At 427×240 logical the card height is 176 px and fits the body.
- Selected event card: Event, Registry state, Subtitle (translated plus raw key), winning `sounds.json` pack and layer count, shadowed packs, preview status, all notes, and up to 8 variants with resource path or event reference, source pack, volume/pitch/weight/attenuation/stream/preload, winning file pack and shadowed packs or a missing-file warning. A closing note states that playback category is chosen by game code and preview uses UI + Master.
- Disabled module page shows the standard explanation and direct `Enable Sound Inspector` button. Resource reload clears the event list/report cache, increments `SoundInspectorService.cacheGeneration()` and resets the page selection.
- All inspection is on demand; there are no render/tick hooks, mixins, framebuffers or per-frame allocations added to gameplay. Page rendering uses the existing cached-wrap and hit-region helpers. Mixer rows are cached until a value changes or the page reopens.

## Implementation files

- `src/main/java/com/gingewe/control/sound/SoundResolver.java` — pure resolver, layer/variant/report records, filter and notes.
- `src/main/java/com/gingewe/control/sound/SoundMixer.java` — pure mixer math.
- `src/client/java/com/gingewe/control/client/SoundInspectorService.java` — resource-stack inspection, 64-entry report cache, event list cache, preview, channel volume get/set, translated/short labels, subtitle lookup.
- `src/client/java/com/gingewe/control/client/ControlHomeScreen.java` — Sound page, mixer rows, detail lines, search/scroll/keyboard integration.
- `src/client/java/com/gingewe/control/client/ControlClient.java` — module registration, config branch, reload cache clear, Quick Action `control.open_sound` ("Open Sound Inspector").
- `src/client/java/com/gingewe/control/client/ControlPage.java`, `UiDraw.java` — SOUND page and icon.
- `src/client/java/com/gingewe/control/client/PackXrayService.java` — shared package-private `packLabels(client)` helper.
- `src/main/java/com/gingewe/control/config/ControlConfig.java` — version 2 migration and `soundInspectorEnabled`.
- `src/test/java/com/gingewe/control/sound/SoundResolverTest.java` (10 tests), `SoundMixerTest.java` (4 tests), `src/test/java/com/gingewe/control/config/ConfigStoreTest.java` (+2 migration tests).

## Verified behavior

- Unit tests: **120 total, 0 failures/errors/skipped**. `SoundResolverTest` (10) covers file variants/defaults, unqualified namespace defaulting, appending layers, `replace` resetting variants/subtitle, event references, malformed entries/layers with notes, missing events/empty lists/unreadable layers, layer/variant limits, case-insensitive token filtering, qualification and invalid ids. `SoundMixerTest` (4) covers 5% stepping/clamping, percentages, effective-volume math and non-finite inputs. `ConfigStoreTest` covers version-2 explicit false preservation and version-1 migration without a recovery message.
- Clean Fabric Client GameTest: **479 checks passed**, exit 0, **61 screenshots** in local `artifacts/phase4/screenshots/`.
- Compatibility GameTest (Sodium `0.8.15`, Iris `1.10.8`, ImmediatelyFast `1.14.4`, Mod Menu `17.0.1`): **491 checks passed**, exit 0, **63 screenshots** in local `artifacts/phase4/compat-screenshots/`.
- Vanilla checks: SOUND page opens; event list has >100 entries including `minecraft:block.stone.break` and `minecraft:ui.button.click`; default selection is `minecraft:ui.button.click`; mixer lists all 11 channels with Master at 100%; search for `block.stone.break` narrows to one event, resolves registered/defined with subtitle `subtitles.block.generic.break`, 4 variants, vanilla winners for all files and `sounds.json`.
- Preview and mixer checks: keyboard `Tab` then `Enter` previews a loaded event and reports `Preview requested through the UI and Master channels.`; unknown event preview returns `Preview unavailable`; mixer `-` lowers Master from 1.0 to 0.95, updates the row text, saves `soundCategory_master:0.95` to `options.txt`, and `+` restores 1.0.
- Override pack checks: the `control-test-override` fixture now also writes `assets/control_test/sounds.json` (`test.sound`: subtitle, sample with volume 0.5 / pitch 1.25 / weight 2 / stream / attenuation 8, unqualified `dig/stone1`, and event reference `minecraft:block.stone.break`), a declaration-only `assets/control_test/sounds/test/sample.ogg`, and `assets/minecraft/sounds.json` replacing `block.stone.break` with one sample variant. GameTest verifies the event is in the list and loaded by the real `SoundManager`, the report resolves 3 variants with declared fields/namespaces/event reference and pack labels, the sample and `sounds.json` winners come from the override pack, the replaced stone-break definition has 1 variant with a `replace` layer and note, and vanilla candidates are shadowed. After removing the pack and reloading, stone break returns to 4 variants with a vanilla `sounds.json` winner and `control_test:test.sound` is gone.
- Reload checks: resource reload invalidates both `PackXrayService` and `SoundInspectorService` caches.
- Screenshots reviewed: `17-home-sound.png` (mixer with full labels/short narrow labels and complete note), `17b-home-sound-detail.png` (stone break subtitle, preview status and variants), `17c-home-sound-override.png` (override event detail with registry warning, notes and pack label), `layout-1280x720-auto-sound.png`, `layout-640x360-auto-sound.png` (full labels, events list and selected default visible).

## Limitations

- Read-only diagnosis plus vanilla channel mixer only: no per-sound volume/mute/frequency, presets, zones, profiles, boost above 100%, or recent-sound feed.
- Playback category is not stored in `sounds.json`; the page cannot infer it reliably. Preview always uses the UI channel and Master at pitch 1.0 and volume 1.0.
- Event references are shown as references, not expanded recursively; missing `.ogg` files are listed with a warning even though the game skips them at load.
- Bounds: 16 layers, 24 variants, 32 notes, 1 MB per JSON layer, 8 variants displayed in the detail card, 64 cached reports. Truncation is noted.
- Inspects the active client `ResourceManager` stack only; pack overlays/filters are already applied by vanilla. It does not inspect `.ogg` audio contents, streaming/decoding, subtitle timing files or per-mod playback code.
- Mixer labels use the current client language for full labels and English short labels in narrow cells; Control does not ship translations beyond `en_us.json`.
- Audible playback was not listened to by a human; preview was verified through the real `SoundManager.play` result and UI status, and mixer persistence through `options.txt`.

## Recommended next steps

1. Owner manual listening pass for preview and channel steps in a normal client with headphones.
2. Optional compact layer list per pack (who supplied which variants) if the notes/variant pack fields are not enough.
3. Optional recursive event-reference expansion with cycle/depth bounds, unit-tested in the pure resolver.
4. Optional "only show events with missing files" filter based on resolved candidates; keep read-only.
