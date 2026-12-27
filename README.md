# Universal Hammer

Universal Hammer is an original, configurable Minecraft Java expansion for **Paper 26.3**, with an optional experimental Fabric client-model companion. It is designed as a premium weapon rather than a reskinned vanilla pickaxe: a persistent custom item, ten distinct abilities, animated display-entity effects, particles, sounds, progression, upgrades, localization, and a custom inventory.

> **Status:** initial implementation. GitHub Actions compiles the Paper plugin and the Minecraft 26.3 Fabric mod with Java 25, runs the unit/asset suites, packages the resource pack, and starts a disposable Paper 26.3 server to verify plugin enablement and `/hammer reload`. Real-client rendering, Paper-to-Fabric delivery, and multiplayer ability/performance tests remain unverified; see `docs/TESTING.md` for the verification matrix.

## Requirements

- Paper **26.3** (the plugin descriptor declares `api-version: '26.3'`).
- **Java 25** on the server.
- Minecraft Java Edition **26.3** for the bundled resource pack.
- Optional client mod: Fabric Loader **0.20.1+**, Fabric API **0.170.0+26.3**, and `UniversalHammer-fabric-0.1.0.jar` on each modded player client.
- No Vault, ProtocolLib, database, or other server runtime dependency is required.

## Installation

1. Build with `mvn clean verify` using JDK 25 and Maven. The build embeds `UniversalHammer-resource-pack.zip` inside the plugin JAR.
2. Copy only `target/UniversalHammer-0.1.0.jar` into the server's `plugins/` directory; no separate pack file is required on the server.
3. Start the server once. With `resource-pack.auto-export: true` (the default), the plugin exports the embedded ZIP to `plugins/UniversalHammer/UniversalHammer-resource-pack.zip` and unpacks it to `plugins/UniversalHammer/resource-pack/`.
4. Copy that exported ZIP to the client's resource-pack folder, or host it at an HTTPS URL. The standalone development pack can also be built with `python3 scripts/build_resource_pack.py`. To regenerate the supplied GLB conversion first, run `python3 scripts/convert_hammer_glb.py`; see `docs/MODEL_PIPELINE.md`.
5. On the Minecraft Java client, open **Settings → Resource Packs → Open Pack Folder**, put the ZIP there, reload the list, and enable **Universal Hammer — original weapon models and textures**. Use a matching Minecraft Java Edition 26.3 client. See [the client pack guide](docs/CLIENT_RESOURCE_PACK.md) for troubleshooting.
6. The item uses the namespaced `universalhammer:universal_hammer` item model. Operators use the same persistent hammer with the `universalhammer:universal_hammer_admin` appearance.

Embedding the pack does not automatically push it to clients. Paper resource-pack delivery requires a download URL, so manual installation remains the default. For optional automatic delivery, host the exported ZIP at an HTTPS URL, put that URL and its 40-character SHA-1 hash in `resource-pack.url` and `resource-pack.sha1`, then set `resource-pack.send-on-join: true`. `resource-pack.required` controls whether clients must accept it; leave delivery disabled if you do not want to manage pack hosting and client policy. A black/magenta checker means the client is missing a texture/model; installing or enabling the matching pack is required before real-client rendering can be verified.

### Optional Fabric client models

The companion mod renders the supplied GLB as a static, textured world/ability model and receives small visual events from Paper on `universalhammer:ability`. Install Fabric Loader, Fabric API 26.3, and `UniversalHammer-fabric-0.1.0.jar` on each player client; the server only needs the Paper plugin. The resource pack remains the no-mod fallback for inventory/hotbar rendering and still requires client installation or acceptance. The initial converter supports static glTF geometry and PNG textures, but rejects animated/skinned assets rather than claiming skeletal animation support. See [the Fabric client guide](docs/CLIENT_MOD.md) for installation, the asset pipeline, protocol details, and verification limits.

## Controls

- **Left click:** normal hammer attack with progression and Overcharge damage modifiers.
- **Right click:** activate the selected ability.
- **Sneak + right click:** open the hammer menu.
- **`/hammer`:** open the menu.
- **`/hammer ability <id>`:** select an unlocked ability.
- **`/hammer abilities`:** list ability identifiers and lock status.
- **`/hammer cooldown`:** inspect all cooldowns.
- **`/hammer upgrade`:** spend essence to increase the weapon tier.
- **`/hammer stats`:** inspect level, XP, essence, and tier.
- **`/hammer give [player]`:** give a hammer (operator permission).
- **`/hammer reload`:** reload configuration and messages (operator permission).

Ability identifiers are `titan_impact`, `gravity_crush`, `thunderfall`, `earthbreaker`, `void_collapse`, `meteor_descent`, `cyclone_smash`, `dimensional_rift`, `overcharge`, and `worldbreaker`.

## Operator mode

A server operator (`player.isOp()`) receives the OP/insane appearance on the same hammer and can select and activate all ten abilities, bypassing progression locks and the individual ability permission checks. Ability enable/disable settings, cooldowns, casting locks, and terrain protection still apply. The `universalhammer.admin` permission remains the management-command permission; being granted that permission without operator status does not unlock every ability.

## Abilities

| Ability | Mechanic | Default cooldown |
| --- | --- | ---: |
| Titan Impact | Delayed radial ground shockwave | 8 s |
| Gravity Crush | Gravity-well pull followed by impact | 12 s |
| Thunderfall | Visual lightning strike; no fire-causing real strike | 10 s |
| Earthbreaker | Expanding, terrain-safe visual fractures | 14 s |
| Void Collapse | Imploding dark-energy rings and burst | 16 s |
| Meteor Descent | Descending particle meteor and radial impact | 18 s |
| Cyclone Smash | Spinning circular attack around the wielder | 15 s |
| Dimensional Rift | Temporary rift that redirects targets sideways | 20 s |
| Overcharge | Temporary model, sound, particle, and damage empowerment | 35 s |
| Worldbreaker | Charged ultimate sequence and large final impact | 60 s |

Each ability now has a distinct layered visual sequence: charge spirals, target markers, shockwaves, radial cracks, columns, and impact bursts, with bounded particle counts and the existing display-entity animations. All ability damage, cooldown, radius, unlock level, duration, and enabled state can be changed under `abilities` in `config.yml`. Terrain modification is **not implemented and is always disabled in this safe release**. Effects do not intentionally break or place blocks.

## Configuration and localization

The main file is `src/main/resources/config.yml`, installed as `plugins/UniversalHammer/config.yml`. It covers weapon damage and normal/Overcharged/operator model selection, every ability, Overcharge, progression, particle quality, task/entity limits, animation durations, GUI rows/title, resource-pack export, and messages.

Invalid numeric values, materials, booleans, and durations fall back to safe defaults with a log warning instead of crashing startup. `messages_en.yml` and `messages_fr.yml` are included; set `locale: fr` for French or add another `messages_<locale>.yml` file. English is the fallback.

## Permissions

- `universalhammer.use` — use the hammer (default: everyone).
- `universalhammer.give` — give hammers (default: operators).
- `universalhammer.admin` — reload and administrative commands (default: operators). Operator status, not this permission alone, triggers the all-ability OP mode.
- `universalhammer.ability.<id>` — use an individual ability. `worldbreaker` defaults to operators; other abilities default to everyone but still have level unlocks. Operators bypass these individual checks.

## Architecture

The code is split into `ability`, `animation`, `command`, `config`, `cooldown`, `core`, `gui`, `listener`, `overcharge`, `progression`, `resourcepack`, `util`, and `weapon` packages. `animation.ClientVisualService` and `ClientVisualPacket` provide the optional Paper-to-Fabric visual bridge; `fabric/` contains the separate Loom client project and generated GLB resources. Bukkit API work is performed on the main thread. Delayed/repeating work is owned by a bounded `TaskRegistry`; display entities are non-persistent and capped; cooldowns and progression use player persistent data containers.

See `docs/ARCHITECTURE.md` for the service map and `docs/MODEL_PIPELINE.md` for the GLB conversion workflow and its limitations. The resource-pack service extracts the ZIP embedded in the plugin JAR; it does not treat a local file as a client download URL.

## Building and testing

```bash
# JDK 25 and Maven required for the Java build
mvn clean verify
python3 scripts/convert_hammer_glb.py
python3 -m unittest discover -s scripts -p 'test_*.py' -v
python3 scripts/build_resource_pack.py
python3 scripts/validate_resource_pack.py --zip target/UniversalHammer-resource-pack.zip
python3 scripts/validate_plugin_pack.py --plugin-jar target/UniversalHammer-0.1.0.jar
python3 scripts/prepare_fabric_assets.py
cd fabric && ./gradlew --no-daemon build
```

The Java unit tests cover server-independent geometry, cooldown state, progression math, ability metadata, safe resource-pack extraction, and the Paper visual-packet layout. The Python tests cover GLB geometry/UV validation, texture conversion, and the Fabric mesh pipeline. The Fabric Gradle build also decodes an independent Paper-byte fixture. These checks do **not** prove real Paper-to-Fabric delivery or client rendering. Server-based checks for initialization, commands, GUI clicks, ability execution, disconnects, restarts, and performance remain required; see `docs/TESTING.md`.

## Project status and releases

This repository contains source and build automation. Development prereleases are published only by manually dispatching the **Build and test** workflow after its plugin verification, Fabric build, and Paper smoke jobs pass; ordinary pushes and pull requests never create releases. See `CHANGELOG.md` for the current version history and `docs/RELEASE_0.1.0.md` for the prerelease's explicit verification limits.

Licensed under the MIT License; see `LICENSE`.
