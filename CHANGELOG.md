# Changelog

## Unreleased

- Made resource-pack delivery fully automatic: the pack is now required by default (`resource-pack.required: true`), re-offered to all online players on enable and `/hammer reload`, re-requestable per-player with `/hammer pack`, and the download host auto-detects same-machine/LAN players (matching LAN IP) instead of always falling back to `127.0.0.1`.
- Sized the `/hammer summon` impact particles to the actual ground damage: the shockwave, fall telegraph ring, and radial cracks now end exactly at the crater's dug radius (3 blocks, with rings on the 2.5/1.5 depth-step boundaries), backed by large custom-coloured dust rings/bursts and large smoke filling the bowl; the falling hammer also carries a big dust trail particle.
- Overhauled the procedural crater model: quarter-block heightfield with a deeper parabolic bowl, breccia floor, sharp rim crest and gentler outer wall, hummocky ejecta with radial streaks and secondary mini-craters, one continuously painted top texture (pooled scorch, radial cracks, grassy apron), world-mapped side tiles, and scattered rocks.
- Added `/hammer summon` (admin test command): a sky-falling hammer along an accelerating, spark-trailed `TransformTrack` with an expanding impact-ring telegraph, impact explosion and layered sounds, a stepped crater (`world.Crater`) with the procedural crater model displayed inside it, a 30-second lodged hammer display, and a decaying earthquake velocity jitter for nearby players. This is the plugin's only terrain mutation; abilities still never change blocks.
- Added the GeckoLib-adapted easing families (quad/sine/quart/back/elastic/bounce) to `Easing` with pinned-value tests, owner-only visibility for `playTransformTrack`, and a round-2 research sweep in `docs/ANIMATION_RESEARCH.md` (GeckoLib, FancyNpcs, small Paper display plugins, Minecraft Wiki display format, Paper interpolation-timing notes).
- Extended the animation-ecosystem survey (`docs/ANIMATION_RESEARCH.md`, covering AnimatedJava, ModelEngine, HologramLib, Blockbuster, and the Paper Display API): added Blockbench-style once/loop/hold clip modes to `TransformTrack`, `BoneRig` parent/child quaternion composition, and 2-tick teleport smoothing on temporary displays. Existing ability behaviour unchanged apart from smoother display follow motion.
- Added keyframed display animation infrastructure (`TransformTrack` + `DisplaySpring`, with `AnimationService.playTransformTrack`) adapted from RadiantEngine's Blockbench channel sampler/display-send pattern and BetterModel's keyframe-vector composition; see `THIRD_PARTY.md` for attributions. No existing ability behaviour changed.
- Added the Paper-only `storm` ability and temporary `storm_hammer` ItemDisplay presentation; no Fabric mod or client bridge was restored.
- Converted `minecraft-hammer-ability-storm.glb` into 482 bounded cuboids with 385 oriented elements and 150 curve segments, plus 13 extracted material textures and a reproducible converter/test suite.
- Embedded `UniversalHammer-resource-pack.zip` in the plugin JAR and added safe runtime export/extraction to the plugin data folder.
- Added nested-JAR validation, extraction regression tests, and Paper smoke checks for the embedded pack.
- Added distinct layered visuals to all ten abilities with bounded shockwave, spiral, and radial-crack particle primitives.
- Added operator mode: OPs unlock every enabled ability and receive a separate OP/insane model, name, lore, and idle aura on the same hammer.
- Sized normal/Overcharged, 1.5× OP/insane, and storm display transforms and temporary ItemDisplay animations, with regression tests and bounded display-scale validation.
- Added a reproducible third resource-pack model/texture variant and documented manual client installation plus optional HTTPS delivery.

## 0.1.0 — initial development snapshot

- Added Paper 26.3 / Java 25 Maven project and plugin descriptor.
- Added persistent Universal Hammer item with normal and Overcharged item models.
- Added ten configurable ability handlers with bounded main-thread tasks.
- Added particles, sounds, optional display-entity animations, and idle feedback.
- Added persistent cooldowns, XP, essence, tiers, ability selection, and localization.
- Added hammer menu, commands, permissions, localized ability text, and resource-pack export/packaging.
- Added optional HTTPS/SHA-1 resource-pack delivery and configurable minimum attack interval.
- Added unit tests for server-independent core logic and GitHub Actions verification.
- Added a disposable Paper 26.3 startup and `/hammer reload` smoke test to CI.
- Converted the supplied static `hammer.glb` into 43 vanilla cuboid elements with preserved atlas UVs and a separate Overcharged texture variant; added reproducible conversion and resource-pack validation tools.

The workflow is configured to run compilation, unit tests, resource-pack validation, and the Paper initialization/reload smoke test. Real-client rendering and multiplayer ability/performance testing remain pending; this is a development snapshot, not a fully validated release.
