# Visual effects engine

Universal Hammer now separates three concerns that were previously mixed into individual ability handlers:

1. **Gameplay** decides validity, targets, damage, movement, and failure fallbacks.
2. **Presentation timelines** decide when charge, release, and recovery cues occur.
3. **Clients** render resource-pack models and sounds; the server sends bounded entity/particle/sound updates on Paper's main thread.

## Core timeline primitives

- `animation.Easing` — clamped linear, the cubic trio, and the quad/sine/quart/back/elastic/bounce in/out/in-out families adapted from GeckoLib's `EasingType` (MIT), plus pulse and interpolation helpers. Back/elastic/bounce outputs intentionally overshoot [0,1] mid-curve.
- `animation.EffectStep` — one immutable action at an absolute tick.
- `animation.EffectSequence` — an immutable, tick-sorted timeline. Its builder can add one-off steps or sampled frames; sampled timelines always include the exact final frame.
- `animation.EffectSequenceEngine` — schedules a sequence using one repeating `TaskRegistry` timer. It returns `null` when the global task budget is exhausted, allowing the ability to use a safe reduced fallback. Handles can be cancelled by owner or closed with the plugin.
- `animation.AnimationService` — owns temporary `ItemDisplay` entities and now uses the shared easing helpers for swing, equip, charge, impact, and storm transforms. Its `playTransformTrack` entry point plays a {@link TransformTrack} through {@link DisplaySpring}, optionally owner-only via `playTransformTrack(..., ownerOnly)` (per-player visibility).
- `animation.TransformTrack` — a keyframed `(position, XYZ-Euler rotation, scale)` channel sampled with Blockbench datapoint semantics: every keyframe carries `pre`/`post` values, `STEP` holds the previous `post`, `LINEAR` eases between them, `SMOOTH` is uniform Catmull-Rom, and `BEZIER` uses clamped handles solved by bisection. Times are seconds. Clip loop modes (`ONCE`/`LOOP`/`HOLD`) follow Blockbench's `loop` field, wrapping playback time into `[startTime, startTime + duration)` for `LOOP`.
- `animation.DisplaySpring` — sends a sampled value to a display as a native `Transformation` (quaternion left-rotation) with interpolation delay `0` and a small duration, and skips re-sending transforms that did not change beyond an epsilon.
- `animation.BoneRig` — composes parent/child bone transforms into global `(position, quaternion, scale)` triples: child offset scaled then rotated by the parent, scales multiplied, rotations accumulated as quaternions. Sample one track per bone, fold down the hierarchy, and send with `DisplaySpring`.
- `animation.ParticleService` — remains the bounded primitive layer (rings, spirals, beams, columns, shockwaves, cracks) with the existing low/medium/high particle-quality multiplier. It also offers large custom-coloured dust (`dust`, `dustBurst`, `dustRing`) using `Particle.DUST` with an explicit `DustOptions` size (clamped to the vanilla 0.01–4.0 scale range) for effects that must read at a distance.

## `/hammer summon` test spectacle

`/hammer summon` (admin permission) is an end-to-end test of the presentation stack, and the plugin's only terrain mutation: a hammer display falls from ~55 blocks above the aimed-at block along an accelerating, spark-trailed `TransformTrack` with an expanding ground-ring telegraph (`AnimationService.fallTrack`/`playSkyFall`; the entity stays anchored at the impact point so the whole drop is in view), lands with layered impact/storm sounds and explosion particles sized to the damage itself — the telegraph ring, shockwave, and radial cracks all end exactly at the crater's dug radius, with large dust rings on the radius/depth-step boundaries (3.0/2.5/1.5) and dust bursts plus large smoke filling the bowl — punches a stepped crater (`world.Crater`: radius 3, depths 3/2/1) and displays the procedural crater model (`scripts/generate_crater.py`: parabolic bowl, breccia floor, raised rim, scorched centre, scattered rocks) lodged inside it alongside the tilted hammer for 30 seconds, and rattles nearby players with a decaying velocity-jitter earthquake (`animation.SummonStrike`). Normal abilities still never change blocks.

## Borrowed animation patterns

The keyframed-track infrastructure was researched against two MIT-licensed Paper plugins and adapted (not vendored wholesale) — see `THIRD_PARTY.md` for the full attributions and license texts. A wider survey of the ecosystem (AnimatedJava, ModelEngine, HologramLib, Blockbuster, Paper API notes) and what was taken or left from each is in `ANIMATION_RESEARCH.md`:

- **RadiantEngine** (Privalo21): `TransformTrack` ports its Blockbench channel sampler — separate `pre`/`post` datapoints per keyframe, STEP/LINEAR/Catmull-Rom (`SMOOTH`)/BEZIER modes with handles clamped into the segment and solved by bisection — re-expressed over a combined position/rotation/scale value instead of three separate channels. `DisplaySpring` ports its display-send pattern: native `Transformation` with interpolation delay `0` and a configured duration, quaternion left-rotation, and an epsilon check that suppresses unchanged resends. (Our existing swing/storm displays already used the same delay-0/duration-2 interpolation; `DisplaySpring` now captures that pattern in one tested place.)
- **BetterModel** (toxicity188): the shared zero/one sentinels, constant folding, and vector-level `operate`/`map`/`weight` composition ideas informed `TransformTrack.Value` (`lerp`, `weighted`, `plus`, `closeTo`). BetterModel's compiled scalar-keyframe expression IR was deliberately not copied — it solves Minecraft-entity Molang evaluation, which this dependency-free engine does not need.

Ability handlers should therefore be written as short declarative phase descriptions rather than each owning a bespoke repeating task and particle loop. A typical ultimate uses four phases:

| Phase | Presentation | Gameplay meaning |
| --- | --- | --- |
| Telegraph/charge | Converging rings, spiral, column, rising pitch/action-bar percentage | Players can reposition; targets near the point begin to be drawn inward |
| Release | Shockwave, radial cracks, authored impact cue, hammer impact display | Radial damage and knockback fall off with distance |
| Settle | One smaller secondary ring and a quiet transform cue | Residual energy is readable without extending the damaging window |
| Recovery | Hammer impact display finishes and the action bar clears | Cast lock/cooldown model remains predictable |

## Authored audio

`audio.WeaponSound` is the stable cue catalogue. `audio.SoundService` plays `universalhammer:*` events through the resource pack and, by default, layers the closest vanilla sound at 25% volume. That layer is intentional:

- a packed client hears the authored cue prominently;
- a client without the pack still receives positional feedback;
- `audio.custom-sounds: false` disables pack cues entirely;
- `audio.volume` scales every cue, and `audio.fallback-layer` controls the vanilla layer.

The seven committed OGG files are generated deterministically by `scripts/generate_audio.py` from original synthesized waveforms; no recorded samples are used. `scripts/validate_resource_pack.py` validates `sounds.json`, referenced paths, and OGG Vorbis headers, and `ResourcePackService` requires the manifest and cue files in the embedded pack.

## Technology decision

The first implementation milestone deliberately uses native Paper display entities and resource-pack assets rather than adding a model-engine dependency:

- **BetterModel** and **RadiantEngine** were evaluated. Both are credible model/animation systems and their repositories report MIT licences, but adopting either now would add a major runtime dependency and a second asset pipeline before the plugin's own timeline contract was stable. They remain candidates if Blockbench-authored multi-bone rigs become a hard requirement.
- **Animated Java** was evaluated as an authoring/export route for Blockbench animations. It is not a drop-in Paper runtime, and its repository licence requires separate review before redistribution or code reuse.
- **Oraxen** was evaluated as a custom-item/resource-pack framework. Its version/licence compatibility with this Paper 26.3 project would need dedicated verification, and the project already has a reproducible model/pack pipeline.
- **Native display entities** provide server-controlled transforms, interpolation, per-player visibility control points, and no extra plugin dependency. They do not by themselves provide a full skeletal rig; that remains a documented limitation. The supplied hammer GLB has sixteen flat mesh groups and no skins or animation clips, so a future rig would need segment-level models authored from those groups rather than pretending the GLB contains bones.

No third-party engine code was copied. The engine in this repository is an original, small timeline layer built around Paper's public APIs.

## Quality scaling and safety

- Every sequence consumes at most one entry in the existing global task budget.
- Particle counts continue to respect `performance.particle-quality` and hard caps in `ParticleService`.
- Display entities remain capped by `performance.max-animation-entities` and are non-persistent, silent, invulnerable, and gravity-free.
- Target queries remain capped by `performance.max-targets`.
- Worldbreaker validates the caster's world before each phase and leaves a reduced immediate fallback if no task slot is available.
- No terrain mutation is introduced by the effects engine.

## Current limits

- Real-client appearance, audio balance, first-person alignment, and multiplayer readability are not yet verified.
- The existing non-Worldbreaker abilities still use their legacy handlers and need migration to distinct `EffectSequence` designs one ability at a time.
- Blockbench/Blender-authored skeletal animation is not included in this milestone. Segmented hammer components are a future asset task, not a claim made by the current converter.
- Audio is synthesized and structurally validated, but it has not been auditioned in a Minecraft client.
