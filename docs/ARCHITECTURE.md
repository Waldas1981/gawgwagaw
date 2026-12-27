# Architecture

## Service map

- `UniversalHammerPlugin` wires services and owns startup/shutdown ordering.
- `weapon.WeaponService` creates and recognizes the PDC-marked item and switches item models.
- `ability.AbilityManager` validates activation and dispatches to eleven stateless handlers in `ability.impl`.
- `ability.AbilityContext` exposes safe targeting, damage, velocity, particles, sounds, and tracked scheduling.
- `animation.AnimationService` owns temporary `ItemDisplay` instances, including the bounded storm-model display, and idle tasks.
- `animation.ParticleService` provides bounded ring, sphere, beam, and column primitives.
- `animation.EffectSequence` and `EffectSequenceEngine` run declarative, ordered timelines with one bounded repeating task per sequence. `Easing` provides shared clamped interpolation curves for display transforms, charge timing, and gameplay falloff.
- `audio.SoundService` and `audio.WeaponSound` play authored resource-pack cues at a location or to one player, with a configurable quiet vanilla fallback layer for clients without the pack.
- `core.TaskRegistry` owns delayed/repeating tasks, enforces a global ceiling, and supports owner cancellation.
- `cooldown.CooldownService` caches online trackers and persists expiry timestamps in player PDC.
- `progression.ProgressionService` persists XP, essence, tier, and selected ability in player PDC.
- `overcharge.OverchargeService` owns temporary online-only buff state and model restoration.
- `gui` and `command` are adapters over those services; they do not contain combat rules.
- `resourcepack.ResourcePackService` copies the ZIP embedded in the plugin JAR, safely extracts it with `ResourcePackArchive`, hosts it from a small built-in HTTP server (JDK `HttpServer`, file-reads only, no Bukkit API on handler threads), and offers it to players on join; an explicitly configured `resource-pack.url` takes precedence over the local host. The SHA-1 sent to clients is computed from the exact embedded ZIP.

## Threading and lifetime

All Bukkit entity, inventory, world, particle, sound, and scheduler calls are made from server event/main-thread code. No JDBC, HTTP, or asynchronous task touches the Bukkit API. Slow future integrations should gather data synchronously and return to the main thread before applying changes.

Tasks are tracked by player UUID and globally capped. One-shot tasks untrack themselves; repeating tasks cancel themselves at the end of their sequence. `EffectSequenceEngine` additionally tracks sequence handles so `AbilityManager.cancel` and plugin shutdown can cancel a whole timeline before the underlying registry tasks are cancelled. Player quit, world change, and plugin shutdown cancel owned work and remove display entities. Cooldown and progression state is saved before online cache entries are removed.

## Data model

The item marker is a namespaced byte in the item PDC. Cooldown keys are `cooldown_<ability>` with `LONG` expiry timestamps. Progression keys are `progress_experience`, `progress_essence`, `progress_tier`, and `selected_ability`. These are stable identifiers; do not reuse them for a different data shape.

## Safety model

Target selection excludes the caster and armor stands, limits results, and checks distance. Damage is applied through normal entity damage events. Terrain mutation is not implemented; the configuration switch is deliberately forced off with a warning if an administrator tries to enable it. Visual effects use particles, sounds, velocity, and temporary display entities rather than block changes. Abilities that need a multi-phase presentation should build an `EffectSequence` (charge, release, recovery) instead of creating ad-hoc repeating tasks; each timed step still runs on the main thread and remains subject to the global task budget. See `docs/VISUAL_EFFECTS_ENGINE.md` for the engine contract and `docs/REDESIGN_MILESTONE_1.md` for the first milestone report.
