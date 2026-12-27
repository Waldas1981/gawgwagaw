# Custom models, GLB, and animation pipeline

## What Minecraft Java can consume

A vanilla Java resource pack consumes JSON item/block models, textures, item definitions, and display transforms. It does **not** automatically execute a GLB mesh, skeleton, or glTF animation clip. An `ItemDisplay` can show an item model and interpolate server-driven transformation/location changes, but that is not a general glTF animation player.

The bundled model is an original, simple cuboid hammer exported as JSON with a 16×16 original texture. It is a fallback visual identity, not a claim that an arbitrary GLB was perfectly converted.

## If you supply a GLB

1. Preserve the original file and record its source/license. Do not redistribute an asset you do not have permission to use.
2. Inspect with Blender or a glTF inspector: scene units, mesh count, triangle count, materials, texture sizes, UVs, pivot/origin, skeleton/bones, skins, and animation clip names/durations.
3. Decide the target: a static item model, a small Blockbench cuboid approximation, or a custom shader/display-entity engine. Vanilla item models are the lowest-risk choice.
4. Normalize scale and pivot in Blender. A practical starting point is a weapon roughly 1–2 blocks long, with the grip at the intended hand pivot. Check first-/third-person, GUI, ground, and fixed transforms separately.
5. Bake static geometry to a Blockbench **Block/Item model**. Keep elements within Minecraft's supported model bounds and use supported cuboid rotations; arbitrary mesh triangles and free multi-axis cube rotations are not equivalent.
6. Export textures as PNG, preserve UVs, and use power-of-two resolutions where practical. Check for missing texture references and black/purple missing-model output in a test client.
7. Put the exported model under `assets/<namespace>/models/item/`, the texture under `assets/<namespace>/textures/item/`, and bind it through `assets/<namespace>/items/<item>.json` for the target version. The plugin uses `ItemMeta#setItemModel` on Paper 26.3.
8. Recreate animation separately. For this plugin, `AnimationService` drives display transformation and location on the main thread. For skeletal GLB clips, either bake each clip into a sequence of approved models/transforms or use a deliberately engineered custom renderer; do not expect the GLB clip to play by itself.
9. Test model scale, hand alignment, resource-pack priority, and performance on a real client. A model that looks correct in Blender can still be wrong in first-person view.

## Conversion limitations

- glTF skins, bones, morph targets, and animation curves have no automatic vanilla item-model equivalent.
- Mesh decimation can change silhouette and UV quality; it should be an explicit artistic decision.
- Resource-pack models cannot reproduce every shader, distortion, or particle effect. Those belong in the plugin's particle/display systems or a custom client-side engine.
- Display entities cost network/entity resources. The plugin caps them and makes them optional; do not spawn one per particle or per target.

## Validation checklist

- [ ] Model opens without missing textures in Blockbench/Blender.
- [ ] JSON parses and item definition points to the correct namespaced model.
- [ ] `pack.mcmeta` matches the target client version (bundled pack targets 26.3 resource format 97.1).
- [ ] First-person and third-person transforms are checked in-game.
- [ ] Static model and animation timing are tested on Paper 26.3 with more than one player nearby.
- [ ] Asset license and attribution are recorded.
