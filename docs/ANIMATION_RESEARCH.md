# Animation research survey

How the Minecraft ecosystem animates models on Paper servers, surveyed
against primary sources (source code where licenses allow, docs otherwise).
This document records what we adopted into `animation.TransformTrack`,
`animation.DisplaySpring`, `animation.BoneRig`, and `AnimationService`, and
what we deliberately left alone. License-specific attribution for adapted
code lives in `THIRD_PARTY.md`.

## The consensus mechanics

Every mature system surveyed converges on the same five ideas:

1. **Blockbench datapoint sampling.** Keyframes carry separate `pre`/`post`
   values; interpolation is STEP, LINEAR, Catmull-Rom (`SMOOTH`), or BEZIER
   with handles clamped into the segment. Before the first keyframe its
   `pre` is held; after the last, its `post`.
2. **Three clip loop modes.** Blockbench's `loop` field, BetterModel's
   `AnimationIterator.Type`, and RadiantEngine's `LoopMode` all define
   exactly `once` / `loop` / `hold`. (Ping-pong appears in none of them; a
   `LOOP` clip whose last keyframe returns to its first pose covers the
   same use case.)
3. **Quaternion hierarchy composition.** Children inherit their parent's
   transform: `globalScale = parentScale * localScale`,
   `globalPosition = parentPos + parentRotation * (localPos * parentScale)`,
   `globalRotation = parentRotation * localRotation`. ModelEngine even
   exposes this as a config toggle (`Use-Slerp`).
4. **Native client interpolation.** Displays are moved by sending
   `Transformation`s with interpolation delay `0` and a duration of about
   one server step (2 ticks at a 2-tick sampling cadence), plus a matching
   teleport duration so position follows smoothly. The client, not the
   server, renders the in-between frames.
5. **Change-gated resends.** Unchanged transforms are not re-sent.

## Per-project findings

### RadiantEngine (Privalo21) — MIT — primary borrow source

Paper plugin playing Blockbench animations through per-bone ItemDisplays.
`blueprint/animation/Channel` is the sampler we ported; `LoopMode` +
`animation/runtime/AnimationProperty` define once/hold/loop time handling
(and blend weights for crossfades); `model/bone/RigBone.computeTransform`
is the hierarchy composition; `model/bone/PartFactory` sets display
defaults (interpolation 2 ticks, teleport 2 ticks, view range, zero
shadow). All adapted — see `THIRD_PARTY.md`.

<https://github.com/Privalo21/RadiantEngine> (branch `main`)

### BetterModel (toxicity188) — MIT — borrow source (patterns)

The other major Paper model engine. Its keyframe system is a compiled
scalar-expression IR with Molang evaluation (`Keyframe`, `KeyframeVector`),
which is far more than this plugin needs; we took only its composition
pattern (shared zero/one sentinels, `operate`/`map`/`weight`) into
`TransformTrack.Value`. Its `AnimationIterator.Type` (`PLAY_ONCE`/`LOOP`/
`HOLD_ON_LAST`) independently confirms the three loop modes.

<https://github.com/toxicity188/BetterModel> (branch `v3`)

### AnimatedJava — pattern corroboration only

A Blockbench plugin that generates datapacks (bone displays parented via
entities, animations advanced by scheduled functions). Its release notes
confirm the same mechanics from the datapack side: interpolation duration
set to the frame step, animation starting a tick after spawn, tweening
between animations, and a bugfix noting STEP interpolation must propagate
to grandchildren — i.e. hierarchy composition must respect per-bone
interpolation, as our sampler does per keyframe. We did not adopt its
delivery model (generated datapacks vs. a Paper plugin) or code (license
not detected as a standard SPDX license; treated as pattern-only).

<https://github.com/Animated-Java/animated-java>

### ModelEngine — commercial/closed — docs only

No source available to borrow. Its wiki documents the same architecture:
Blockbench bone hierarchies with pivots, one in-game entity per
model-bearing bone, slerp rotation interpolation as an option
(`Use-Slerp`). Corroborates `BoneRig`'s quaternion composition; nothing
taken beyond the concept.

<https://wiki.mythiccraft.io/modelengine/Modeling/Creating-A-Model>

### administrateclouds/animations — AGPL-3.0 — excluded

A Paper plugin that plays AnimatedJava exports using display
interpolation. The mechanism matches ours, but AGPL code cannot be adapted
into this MIT project, so: patterns noted, no code.

### HologramLib — GPL-3.0 — excluded

A display-entity wrapper library (TextDisplay/ItemDisplay styling:
billboards, view range, alignment). GPL-3.0 rules out code reuse here, and
Paper's `Display` API already exposes everything it wraps; we call that
API directly where needed.

### Blockbuster — not applicable

A Fabric *client* mod for machinima: it records player actions and plays
them back client-side. The tick-sampled-action-timeline concept is already
reflected in our `EffectSequence` sampled frames; the client-side
record/replay model does not transfer to a server-authoritative plugin.

### Paper API and community notes

Paper's `Display` javadocs/docs confirm the toolkit: `setInterpolationDelay`
/`setInterpolationDuration` for transform easing, `setTeleportDuration`
(0–59 ticks) for position easing (set it before teleporting; values set in
the spawn tick are received by clients before later teleports),
`setViewRange`, shadow/brightness/billboard controls, and per-player
visibility via `setVisibleByDefault(false)` + `showEntity`/`hideEntity` —
a future option for ability previews. Independent small plugins (e.g.
plain-Paper meteor-event demos) use the identical
teleport-duration-plus-interpolation pairing at a 2-tick step, which is
what `AnimationService` now sets at spawn.

<https://docs.papermc.io/paper/dev/display-entities/>

## Round 2 web sweep (GeckoLib, FancyNpcs, small display plugins, wiki)

### GeckoLib (bernie-g/geckolib) — MIT — borrow source (easings)

The dominant Fabric/Forge animation library. Client/modloader-side, so its
controllers and processors do not transfer to a Paper plugin, but its
pure-math core does: `EasingType` defines base ease-in curves (quad, cubic,
quart via pow(4), sine, expo, circ, back, elastic, bounce) composed with
`easeOut` / `easeInOut` combinators, following the easings.net family. We
adapted the quad, sine, quart, back, elastic, and bounce families —
including GeckoLib's adjustable min-of-parabolas bounce and its cosine
elastic, which differ from the classic Penner curves — into
`animation.Easing` (see `THIRD_PARTY.md`). Also noted: GeckoLib4's
`CatmullRomEasing` is the same uniform Catmull-Rom spline our `SMOOTH`
track mode implements, and its transition-length blending between
animations (RadiantEngine's lerp-in/out weights are the server-side
equivalent) is available here via `Value.lerp` when a caller needs a
crossfade.

<https://github.com/bernie-g/geckolib>

### FancyNpcs (FancyMcPlugins) — MIT — corroboration

Paper NPC plugin rendering model parts with display entities across many
Minecraft versions (per-version NMS attribute mirrors for the full Display
surface: brightness, billboard, shadows, glow, view range, interpolation).
Confirms the native-API approach at scale; nothing borrowed — our displays
need only the small subset already set.

### Small Paper-native display plugins — corroboration

- **dHolograms** (DogeTennant, MIT): TextDisplay/ItemDisplay holograms with
  per-tick text animations (rainbow/wave/burn/typewriter/scroll). Text
  animations are out of scope here; the styling approach matches ours.
- **para-rotating-heads** (vanphi1207): ItemDisplay heads rotated purely by
  transformation + client interpolation (server pushes a new target every
  few ticks), with an Interaction entity sized to the head for clicks — the
  same pairing RadiantEngine's `PartFactory` uses.
- **3DEH-Lite** (GPL-3.0) and **PacketEvents** (GPL-3.0): excluded on
  license (mechanisms noted only); our dependency-free constraint also
  rules packet libraries out.

### Minecraft Wiki: display entity format — semantics reference

`view_range` culls beyond `view_range × entityDistanceScaling × 64` blocks
(default 1.0); `display_width`/`height` define the rendering-culling
bounding box (0 disables culling on that axis — RadiantEngine sizes these
from model extents); `brightness` overrides block/sky light 0–15 per
entity. We set none of these today: our displays are short-lived and
player-adjacent, so defaults are correct; recorded here for when a future
long-lived or far-visible effect needs them.

<https://minecraft.wiki/w/Entity_format/display_entity>

### Interpolation timing caveat (PaperMC issue tracker)

Display interpolation runs on the client's tick loop; Paper issue #12198
notes there is currently no server guarantee that a transformation sent
one tick after spawn interpolates as expected (a `ClientTickEndEvent` has
been proposed). The ecosystem's working answer — which we follow — is a
2-tick sampling cadence with matching interpolation/teleport durations
rather than 1-tick pushes.

<https://github.com/PaperMC/Paper/issues/12198>

## What we adopted

| Pattern | Source | Where it lives |
| --- | --- | --- |
| Blockbench datapoint sampler (STEP/LINEAR/SMOOTH/BEZIER) | RadiantEngine `Channel` | `TransformTrack` (previous change) |
| Value composition (lerp/weight/plus) | BetterModel `KeyframeVector` | `TransformTrack.Value` (previous change) |
| Change-gated sends, delay-0 interpolation | RadiantEngine `RenderBehavior` | `DisplaySpring` (previous change) |
| once/loop/hold clip modes + tolerant parsing | RadiantEngine `LoopMode`, Blockbench `loop` field | `TransformTrack.LoopMode`, `duration()`/`startTime()` |
| Parent/child quaternion composition | RadiantEngine `RigBone` | `BoneRig.compose` |
| 2-tick teleport smoothing at spawn | RadiantEngine `PartFactory` defaults; Paper docs | `AnimationService` spawn sites |
| Easing families (quad/sine/quart/back/elastic/bounce) | GeckoLib `EasingType` | `Easing` (round 2) |
| Owner-only display visibility | Paper docs per-player visibility pattern | `AnimationService.playTransformTrack(..., ownerOnly)` (round 2) |

## Deliberately not adopted

- **Molang / compiled keyframe IRs** (BetterModel): solves entity
  expression evaluation we do not have.
- **Datapack codegen** (AnimatedJava): a different delivery model; this
  plugin is API-driven.
- **Packet libraries** (PacketEvents/ProtocolLib style): the
  dependency-free constraint; native Paper display interpolation covers
  the use cases.
- **GPL/AGPL code** (HologramLib, administrateclouds/animations): license
  incompatibility; mechanisms noted only.
- **Ping-pong loop mode**: no precedent in Blockbench/BetterModel/
  RadiantEngine; `LOOP` plus a returning final keyframe is equivalent.
