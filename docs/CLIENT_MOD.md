# Universal Hammer Fabric client mod

This repository now includes an experimental Fabric client mod for **Minecraft Java 26.3**. It complements the Paper plugin; it does not replace the plugin, abilities, permissions, cooldowns, progression, or terrain protection.

> **Verification status:** the mod and its payload decoder are compiled and tested by GitHub Actions. No real Minecraft client session has yet verified rendering, Paper-to-Fabric delivery, hand alignment, or multiplayer performance. Treat this as a development prerelease, not a fully validated client release.

## Requirements

- Paper **26.3** with `UniversalHammer-0.1.0.jar` on the server, Java 25.
- Minecraft Java **26.3** and Java 25 on each player client who wants the mod visuals.
- Fabric Loader **0.20.1** or newer and Fabric API **0.170.0+26.3**.
- `UniversalHammer-fabric-0.1.0.jar` in the client's `.minecraft/mods/` directory.

The server does not need Fabric. Players without the mod keep the existing Paper plugin, display entities, particles, and resource-pack behavior.

## Installation

1. Install Fabric Loader and Fabric API for Minecraft 26.3 using the normal Fabric installer or mod manager.
2. Download `UniversalHammer-fabric-0.1.0.jar` from the project prerelease and put it in `.minecraft/mods/`.
3. Start the client and join the Paper server. The mod registers the clientbound payload type `universalhammer:ability` and advertises that channel during play.
4. The Paper plugin broadcasts visual events only to players whose registered plugin channels contain that exact channel. It does not send model files or executable content.
5. The resource pack is still the no-mod fallback and is useful for the inventory/hotbar item model. Manual pack installation remains required if you want that fallback; the server does not automatically deliver the exported local ZIP. See [the resource-pack guide](CLIENT_RESOURCE_PACK.md).

With both the mod and pack installed, vanilla item rendering and the mod's world/ability overlay can coexist. First-person alignment and possible duplicate presentation must be checked in a real client before calling the presentation finished.

## What the mod renders

- A static triangle mesh derived from the supplied `hammer.glb`.
- Normal, Overcharged, and OP/Admin texture variants derived from the same embedded atlas.
- Persistent hammer presentation for players who are holding the hammer, with live client-side player positions when available.
- Short-lived swing, equip, charge, impact, and ten ability-inspired model animations.
- Bounded client state/effect lists, distance culling, expiration, and cleanup on disconnect.

The server remains authoritative for whether an ability was allowed to execute. The client only displays the resulting visual event.

## GLB asset pipeline

The mod does not contain a runtime glTF/PBR engine. The reproducible build step converts the supplied GLB into ordinary mod resources:

```bash
python3 scripts/prepare_fabric_assets.py
cd fabric
./gradlew --no-daemon build
```

The resulting JAR is `fabric/build/libs/UniversalHammer-fabric-0.1.0.jar`. The generated mesh and PNGs are under `fabric/src/main/resources/assets/universalhammer/`.

To use a replacement model, replace the root `hammer.glb` and rerun the conversion before building. The current converter supports:

- glTF 2.0 triangle, triangle-strip, and triangle-fan primitives;
- indexed or sequential vertices, positions, normals, UVs, and node TRS/matrix transforms;
- embedded or local PNG base-color textures and material base colors.

It intentionally rejects animated/skinned assets, sparse accessors, remote textures, non-PNG textures, and unsupported geometry instead of silently producing a misleading result. PBR metallic/roughness/emissive shading is not reproduced; the renderer uses the base-color atlas and material colors. The supplied model has no animation clips or skins, so this initial mod does not claim skeletal animation support.

## Wire protocol and fallback

The channel is `universalhammer:ability`. Its small binary payload contains an event ID/type, ability ID, player UUID, origin/target coordinates, yaw/pitch, duration, appearance flags, and radius. The Paper encoder is covered by `ClientVisualPacketTest`; the Fabric decoder is checked against an independently generated Paper-byte fixture in `AbilityPayloadTest`.

If the mod is absent, or the client has not registered the channel, the plugin sends no visual payload and the existing plugin/resource-pack route remains in use. A resource pack still requires client installation or acceptance; neither route makes arbitrary GLB rendering possible on a vanilla client.

## Verification still required

- A real Minecraft 26.3 client loads the mod without missing textures or render-pipeline errors.
- Paper actually delivers the plugin message to Fabric's fallback decoder in a multiplayer session.
- First-/third-person placement, inventory/hotbar behavior, OP/Overcharge restoration, and all ten ability animations.
- Two-player synchronization, disconnect/world-change cleanup, reconnects, and performance.

See [the testing matrix](TESTING.md) for the complete integration checklist.
