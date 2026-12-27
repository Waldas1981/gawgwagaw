# Architecture

## Service map

- `UniversalHammerPlugin` wires services and owns startup/shutdown ordering.
- `weapon.WeaponService` creates and recognizes the PDC-marked item and switches item models.
- `ability.AbilityManager` validates activation and dispatches to ten stateless handlers in `ability.impl`.
- `ability.AbilityContext` exposes safe targeting, damage, velocity, particles, sounds, and tracked scheduling.
- `animation.AnimationService` owns temporary `ItemDisplay` instances and idle tasks, and emits optional client visual events.
- `animation.ClientVisualService` broadcasts bounded visual events only to clients that registered `universalhammer:ability`; `ClientVisualPacket` defines their binary layout.
- `animation.ParticleService` provides bounded ring, sphere, beam, and column primitives.
- `core.TaskRegistry` owns delayed/repeating tasks, enforces a global ceiling, and supports owner cancellation.
- `cooldown.CooldownService` caches online trackers and persists expiry timestamps in player PDC.
- `progression.ProgressionService` persists XP, essence, tier, and selected ability in player PDC.
- `overcharge.OverchargeService` owns temporary online-only buff state and model restoration.
- `gui` and `command` are adapters over those services; they do not contain combat rules.
- `resourcepack.ResourcePackService` copies the ZIP embedded in the plugin JAR, safely extracts it with `ResourcePackArchive`, and optionally requests an explicitly configured HTTPS pack on join. A local embedded ZIP is not treated as a client download URL.
- `fabric/` is a separate Loom project. Its client renderer loads the offline GLB-derived mesh and textures; it does not receive models from the server or alter server-side ability state.

## Threading and lifetime

All Bukkit entity, inventory, world, particle, sound, and scheduler calls are made from server event/main-thread code. No JDBC, HTTP, or asynchronous task touches the Bukkit API. Slow future integrations should gather data synchronously and return to the main thread before applying changes.

Tasks are tracked by player UUID and globally capped. One-shot tasks untrack themselves; repeating tasks cancel themselves at the end of their sequence. Player quit, world change, and plugin shutdown cancel owned work and remove display entities. Cooldown and progression state is saved before online cache entries are removed.

## Data model

The item marker is a namespaced byte in the item PDC. Cooldown keys are `cooldown_<ability>` with `LONG` expiry timestamps. Progression keys are `progress_experience`, `progress_essence`, `progress_tier`, and `selected_ability`. These are stable identifiers; do not reuse them for a different data shape.

## Safety model

Target selection excludes the caster and armor stands, limits results, and checks distance. Damage is applied through normal entity damage events. Terrain mutation is not implemented; the configuration switch is deliberately forced off with a warning if an administrator tries to enable it. Visual effects use particles, sounds, velocity, and temporary display entities rather than block changes.
