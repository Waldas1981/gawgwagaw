# Universal Hammer redesign — Milestone 1 report

Date: 2026-12-27  
Branch: `arena/e197cf67-gawgwagaw`  
Scope: reusable timeline/audio foundation plus the Worldbreaker ultimate as a vertical slice. The other ten handlers remain present and unchanged in behaviour for this milestone; no existing ability was deleted to reconcile the “ten abilities” description with the eleven handlers in code.

## 1. What was researched

- Native Paper display entities: arbitrary affine transforms, client interpolation, and no damage/hitbox by default. This supports the existing temporary hammer/storm displays without a new runtime dependency.
- BetterModel: server-side Blockbench/item-display model and animation engine with per-player animation and an extensible API. Repository licence API reported MIT.
- RadiantEngine: `.bbmodel` loading, native ItemDisplay transformations, interpolation, layered animation, states, hitboxes, and resource-pack generation. Repository licence API reported MIT. It targets Paper/Spigot lines including 1.21.x–26.x and Java 21+.
- Animated Java: Blockbench authoring/export toward datapack/resource-pack or plugin JSON workflows. It is not a drop-in Paper runtime for this project, and its repository licence needed separate review.
- Oraxen: YAML custom items and generated resource packs. Compatibility with Paper 26.3 and licensing needed separate verification; the project already has a reproducible conversion/pack pipeline.
- Resource-pack sounds: `sounds.json` sound events are client-resolved. A server can send a namespaced sound string; packed clients resolve it to OGG files, while unpacked clients need a vanilla fallback layer.
- Supplied hammer GLB structure: sixteen flat mesh groups, no skins and no animation clips. The groups are useful bounds for a future segmented model, but they are not a skeletal rig.

No third-party code was copied and no model-engine dependency was added in this milestone.

## 2. Technologies evaluated

| Technology | Decision | Rationale |
| --- | --- | --- |
| Native Paper `ItemDisplay` + resource pack | **Adopt now** | Already compatible with the plugin, bounded, and sufficient for deterministic transforms and timed presentation. |
| Original `EffectSequence` timeline | **Adopt now** | Gives every future ability the same charge/release/recovery contract without bespoke repeating tasks. |
| Original synthesized OGG cues | **Adopt now** | Deterministic, redistributable, no recorded samples, and validated as OGG Vorbis. |
| BetterModel | **Defer / optional candidate** | Capable engine, but a major dependency should wait until a Blockbench rig requirement justifies it and Paper 26.3 behaviour is tested. |
| RadiantEngine | **Defer / optional candidate** | Promising `.bbmodel` workflow; same dependency-cost and compatibility-test gate as BetterModel. |
| Animated Java | **Authoring candidate only** | Useful for future Blockbench animation export; not adopted as a runtime dependency. |
| Oraxen | **Not adopted** | Would replace an already reproducible pack pipeline; version/licence compatibility is unverified. |
| Blender/Blockbench skeletal rigs | **Future asset milestone** | Required for true multi-bone weapon animation; the supplied GLB contains no skeleton to preserve. |
| Terrain mutation | **Not adopted** | Remains disabled. Effects are visual and gameplay-targeted, not block-destructive. |

## 3. What was implemented

- Added `animation.Easing`, `EffectStep`, `EffectSequence`, and `EffectSequenceEngine`.
  - Steps are immutable and sorted by tick.
  - Builder sampling includes the exact final frame.
  - The engine uses one bounded repeating `TaskRegistry` task per sequence and returns `null` when the global task budget is exhausted.
  - Owner cancellation and plugin shutdown cancel sequence handles before registry tasks.
- Added `audio.WeaponSound` and `audio.SoundService`.
  - Stable `universalhammer:*` keys for swing, charge, impact, storm, ultimate, transform, and cooldown-ready cues.
  - Positional world playback and player-local playback.
  - Configurable master volume, custom-sound toggle, and quiet vanilla fallback layer.
  - Volume/pitch clamping to client-safe ranges.
- Exposed `sounds()` and `effects()` through `AbilityContext` and wired both services through `AbilityManager` and `UniversalHammerPlugin`.
- Added audio configuration to `config.yml` and defensive accessors to `HammerConfig`.
- Required the sound manifest and all seven OGG cues during embedded resource-pack export.
- Routed existing swing/storm display transforms through shared easing helpers.
- Rebuilt Worldbreaker as a timed sequence with an explicit reduced fallback.

## 4. Visual assets created

- Seven original mono OGG Vorbis cues under `assets/universalhammer/sounds/` (41,826 bytes total):
  - `swing.ogg`, `charge.ogg`, `impact.ogg`, `storm.ogg`, `ultimate.ogg`, `transform.ogg`, `cooldown.ogg`.
- `assets/universalhammer/sounds.json` mapping the cues to `universalhammer:*` events.
- `scripts/generate_audio.py` and pinned `scripts/requirements-audio.txt` for deterministic regeneration.
- No new 3D model or texture was created in this milestone. The existing normal, Overcharged, OP/admin, and storm models/packs remain the visual assets under test.

## 5. Animations created

- Shared easing curves now shape existing display motion instead of purely linear angle progression: cubic ease-in/out for swing/storm rotation and a bounded pulse for tilt/scale.
- Worldbreaker gained a coordinated four-phase sequence:
  1. **Telegraph:** converging Portal ring, rising action-bar percentage, authored ultimate cue.
  2. **Charge:** Soul spiral and column, Reverse Portal core, eased radius growth.
  3. **Release:** layered shockwave, radial cracks, authored impact cue, hammer impact display.
  4. **Recovery:** smaller secondary ring, quiet transform cue, action-bar clear.
- This is presentation animation over native displays/particles. It is not a skeletal/Bonebench rig and should not be described as one.

## 6. Gameplay mechanics implemented

Worldbreaker now has a complete gameplay contract:

- **Activation:** existing permission, hammer possession, unlock, cast-lock, and cooldown checks in `AbilityManager`.
- **Targeting:** fixed ground point up to three blocks ahead, clamped to the world; targets excluded are the caster and armor stands through `AbilityContext.targets`.
- **Charge behaviour:** during the telegraph, eligible targets inside `radius + 1.5` are pulled periodically toward the impact point. Pull strength rises with charge progress, but targets can still move against it.
- **Release:** radial damage falls off from 100% at the centre to 35% at the edge. Knockback rises from 0.55 to 1.8 and upward velocity from 0.25 to 0.8 toward the centre.
- **Counterplay:** the charge is visible/audible, the point is fixed, and leaving the radius before release avoids the burst.
- **Configuration:** damage, radius, duration, cooldown, unlock level, particle quality, task budget, target cap, and audio settings remain configurable.
- **Edge cases:** world changes and offline state abort later phases; an exhausted task budget produces a reduced immediate impact at 65% damage scale; short configured durations keep the recovery inside the cast lock.
- The other abilities retain their existing mechanics for this milestone and will be migrated individually so each receives a distinct sequence rather than a shared template.

## 7. What was tested

Completed locally:

- `python3 -m unittest discover -s scripts -p 'test_*.py' -v` — **18 tests passed**, including the two new audio-pipeline tests.
- `python3 scripts/build_resource_pack.py` — built a 33-file pack.
- `python3 scripts/validate_resource_pack.py --zip target/UniversalHammer-resource-pack.zip` — passed: 4 models, 3,150 faces, 4 item definitions, 16 PNGs, 7 sound events.
- Audio generation was previously verified with `soundfile` as 22.05 kHz mono OGG Vorbis with the expected durations.
- Added JUnit coverage for easing bounds, sequence ordering/duration, sampled final frames, invalid timelines, sound-key stability, and volume/pitch clamping.

Not completed locally:

- Java compilation and JUnit execution could not be run in this sandbox because no Java/Maven toolchain is installed and external JDK downloads are blocked. GitHub Actions provided the Java 25 result instead (see the addendum).
- No real Minecraft client, multiplayer server, audio audition, screenshot, or GIF demonstration was produced.

## 8. Problems discovered

- The supplied hammer GLB has no skeleton, skins, or clips; segment bounds do not constitute a rig.
- The existing handlers each owned ad-hoc timers/particles, making coordinated charge/release/recovery timing inconsistent.
- The resource pack had no authored audio, and a custom sound event is silent on a client without the pack unless a fallback layer is sent.
- A sequence handle could become stale if only the underlying registry task were cancelled by owner. The manager now cancels engine handles explicitly.
- One easing unit-test midpoint expectation was wrong (`pulse(0.5)` is 1.0, not 0.5) and was corrected before CI.
- A stale sizing prerelease and a stale root resource-pack ZIP exist from earlier work; they are not evidence for this commit.

## 9. What was fixed

- Introduced one reusable timeline contract and a bounded engine instead of per-ability task loops.
- Added deterministic original audio generation plus pack validation for manifest, paths, and OGG headers.
- Added a vanilla fallback layer and audio configuration.
- Made embedded-pack export fail visibly if a required sound asset is missing.
- Gave Worldbreaker distance falloff, charge pull, counterplay timing, and a safe task-budget fallback.
- Documented the engine, limitations, and test matrix.

## 10. What remains incomplete

- Real-client checks: model alignment, display scaling, sound audibility/balance, missing-pack behaviour, and first-person readability.
- Multiplayer checks: simultaneous casts, task/entity counts, tick time, and per-player cleanup.
- Migration of the other ten handlers to distinct, fully coordinated sequences.
- A Blockbench/Blender segmented rig if true bone animation is required; this needs new authored source assets, not just GLB conversion.
- Visual demonstrations: annotated previews, screenshots, or GIFs for every ability.
- Quality gates A–I for the full ability set. For Worldbreaker alone: appearance/animation/gameplay/audio are implemented in code, responsiveness and performance are bounded by design, but multiplayer/testing/presentation remain unverified.

## 11. What could be improved further

- Prototype one optional model-engine integration behind a compatibility branch and compare it with the native timeline on Paper 26.3.
- Author a segmented hammer rig (handle, core, head plates, pommel) in Blockbench and export matching display transforms.
- Add per-ability materials/palettes and dedicated cues instead of sharing the current seven-cue foundation palette.
- Add client-side screenshots/GIFs and an automated smoke scenario that activates one ability with a fake player where Paper permits it.
- Add structured effect diagnostics (`/hammer diagnostics`) for active tasks, displays, sequence count, and recent fallbacks.
- Tune Worldbreaker pull and falloff after real-client and multiplayer observation.

## Addendum — CI verification

GitHub Actions run [52120354077](https://github.com/Waldas1981/gawgwagaw/actions/runs/52120354077) at commit `1335ae2` passed `verify` (model regeneration, Python tests, Java 25 compile, JUnit suite, resource-pack validation) and `server-smoke` (disposable Paper 26.3 startup, `/hammer reload`, embedded-pack export). Getting there required three corrections, all recorded here so they are not rediscovered:

1. Paper 26.3 renamed the sound category constant: `SoundCategory.PLAYER` → `SoundCategory.PLAYERS`. (The `sounds.json` category string `"player"` in the resource pack is a separate client-side namespace and is unchanged.)
2. `WeaponSoundTest` errored with `ExceptionInInitializerError` from `org.bukkit.Sound.<clinit>`: referencing Bukkit `Sound` constants cannot initialize in a bare unit-test JVM. Vanilla fallbacks are therefore stored as sound-event keys (`minecraft:entity.generic.explode`, etc.) and played through the same string overload as the authored cues.
3. CI now publishes Surefire failure reports as workflow annotations (`Publish unit-test failures as annotations` step), because raw job logs are not always downloadable.

Real-client rendering, audio audition, multiplayer behaviour, and performance measurement remain open (see section 10).

## Addendum 2 — pack embedded in the JAR and delivered on join

Follow-up (`0704add`, CI run [52121270659](https://github.com/Waldas1981/gawgwagaw/actions/runs/52121270659) passed `verify` and `server-smoke`):

- The resource pack (33 files: 4 models, 16 PNGs, 7 sound events) is embedded in the plugin JAR as `UniversalHammer-resource-pack.zip`; CI's `validate_plugin_pack.py` checks the embedded ZIP byte-for-byte against the pack sources.
- On startup the plugin exports the ZIP and, by default, **hosts it from the server itself** (small built-in JDK HTTP server on `resource-pack.host-port`, default Minecraft port + 1) and **offers it to every player on join** (`resource-pack.send-on-join: true`). An external `resource-pack.url` still takes precedence when configured. The SHA-1 sent to clients is computed from the exact embedded ZIP; `resource-pack.sha1` may be left blank.
- The console logs `Hosting Universal Hammer resource pack at http://<host>:<port>/UniversalHammer-resource-pack.zip (SHA-1 ...)` at startup. Remote players need that host port reachable and `resource-pack.public-host` set correctly when auto-detection (config → `server-ip` → `127.0.0.1`) does not match how they connect.
- New server-independent tests cover SHA-1 vectors, host-port resolution, and IPv6 URL bracketing (`ResourcePackServiceTest`).
- Still unverified: an actual client joining and loading the pack end-to-end (the smoke job has no client), and remote reachability behind NAT/port-forwarding.
- Visual presentation evidence: `scripts/render_model_preview.py` renders the packed models offline (parent inheritance, element rotations, canonical face UVs); committed previews are at `docs/previews/hammer-variants.png` (normal, Overcharged, Admin/OP, Storm). Real-client screenshots remain the final Gate I check.

## Quality-gate status for this milestone

| Gate | Worldbreaker | Whole weapon |
| --- | --- | --- |
| A Appearance | Implemented in code; client unverified | Partial |
| B Animation | Timed sequence implemented; not skeletal | Partial |
| C Gameplay | Pull + falloff burst implemented | Partial |
| D Audio | Authored cues + fallback implemented; not auditioned | Foundation only |
| E Responsiveness | Telegraph and impact timing defined; not measured | Unverified |
| F Performance | One task, capped particles/targets | Needs measurement |
| G Multiplayer | Owner-scoped cleanup implemented | Needs live test |
| H Testing | Python/audio tests pass; CI Java 25 compile + JUnit + Paper smoke pass; live/client tests pending | Partial |
| I Presentation | No screenshot/GIF yet | Incomplete |
