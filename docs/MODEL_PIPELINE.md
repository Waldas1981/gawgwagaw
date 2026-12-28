# Custom models, GLB, and animation pipeline

## Supplied asset and conversion result

`hammer.glb` is the requester-supplied glTF 2.0 source and remains tracked at the repository root. Inspection found:

- 16 meshes, 43 axis-aligned cuboid groups, and 516 triangles;
- 6 materials and one embedded 128×128 RGBA PNG atlas (seven texture references to that image);
- no animation clips and no skins;
- bounds approximately `[-0.5625, 0, -0.275]` to `[0.5625, 1.75, 0.275]`.

The converter produces vanilla Java cuboids rather than claiming to execute the GLB. It writes:

- `assets/universalhammer/models/item/universal_hammer.json`;
- `assets/universalhammer/models/item/universal_hammer_overcharged.json`;
- `assets/universalhammer/models/item/universal_hammer_admin.json` (the OP/insane variant);
- `assets/universalhammer/textures/item/universal_hammer.png` (the extracted atlas);
- `assets/universalhammer/textures/item/universal_hammer_overcharged.png` (a deterministic violet/blue grade with alpha preserved);
- `assets/universalhammer/textures/item/universal_hammer_admin.png` (a deterministic crimson/violet/gold grade with alpha preserved).

The normal model has 43 elements and 258 faces and uses `minecraft:block/block` as its cuboid-model parent (`item/generated` is reserved for flat layer textures). Its geometry is uniformly scaled by `16 / 1.75` so the hammer is 16 model units tall, centered on X/Z, and placed with its bottom at Y=0. The converted bounds are approximately `[2.857143, 0, 5.485714]` to `[13.142857, 16, 10.514286]`. Overcharged and operator/Admin inherit the normal geometry and override the texture variables; they are not second animations or skinned models.

Display sizing is separate from the 16-unit source geometry. The generated uniform scale vectors are:

| Presentation | GUI | First person | Third person | Ground | Fixed |
| --- | ---: | ---: | ---: | ---: | ---: |
| Normal / Overcharged (inherited) | 1.0 | 0.75 | 0.65 | 0.75 | 0.8 |
| OP/insane (1.5× normal) | 1.5 | 1.125 | 0.975 | 1.125 | 1.2 |
| Storm | 1.25 | 0.9 | 0.8 | 1.0 | 1.0 |

The OP model writes a complete scaled `display` object so Minecraft does not reset omitted rotation/translation fields. Overcharged continues to inherit the normal display object. These are baked model transforms for inventory, hands, ground, and item frames. Temporary `ItemDisplay` animations instead use entity transformation matrices: the defaults are `animations.display-scale: 1.25`, `animations.admin-display-scale: 1.5` for operators, and `animations.storm-display-scale: 1.25`. The existing animation pulse is applied on top of those entity scales; the baked transforms are not applied a second time by the default `ItemDisplay` transform of `none`. The hammer conversion contributes three item definitions, three models, three PNG atlases, and shares `pack.mcmeta`; the storm conversion adds its own item definition, model, and 13 textures.

## Reproduce the conversion

Run from the repository root with Python 3 (standard library only):

```bash
python3 scripts/convert_hammer_glb.py
python3 -m unittest discover -s scripts -p 'test_*.py' -v
python3 scripts/build_resource_pack.py
python3 scripts/validate_resource_pack.py --zip target/UniversalHammer-resource-pack.zip
python3 scripts/validate_plugin_pack.py --plugin-jar target/UniversalHammer-0.1.0.jar
```

The Maven `prepare-package` step also creates `UniversalHammer-resource-pack.zip` inside the plugin JAR. At runtime, `ResourcePackService` copies that embedded ZIP to the plugin data folder and `ResourcePackArchive` extracts it with entry-count, size, duplicate-path, and traversal checks. The standalone ZIP remains useful for manual client installation; embedding it does not automatically send it to clients.

The converter reads the GLB chunks directly, extracts the embedded PNG, and validates the source before writing output. It checks indexed triangle primitives, eight-corner axis-aligned boxes, six two-triangle faces per box, vertex normals and winding, rectangular UV islands, and Minecraft's canonical face orientation. Both glTF and Minecraft JSON use a top-left UV origin; the converter also checks the side/top/bottom orientation rather than merely copying UV bounds.

The input must be a flat scene with identity node transforms and one shared embedded base-color atlas. Unsupported node hierarchies, non-box geometry, animations, skins, missing textures, and inconsistent UV mappings fail with an error instead of being silently approximated. Generated files are checked by CI with `git diff --exit-code` after regeneration.

## Storm GLB conversion

`minecraft-hammer-ability-storm.glb` is a separate static source with 16 meshes, 13 materials, 34 embedded PNG images, and 18,388 triangles. The storm converter does not treat it as the original axis-aligned hammer atlas. It welds coincident positions within each primitive, finds 347 connected components, preserves oriented source boxes, and segments swept/curved components into adjacent oriented pieces.

The resulting `assets/universalhammer/models/item/storm_hammer.json` contains 482 bounded cuboids under a hard 600-element safety ceiling: 322 source-box approximations, 150 curve segments, and 10 cylinder approximations. Of these, 385 use Minecraft's multi-axis `x`/`y`/`z` element rotation and 97 are axis-aligned. The 13 base-color textures are written as `storm_material_1.png` through `storm_material_13.png`; `assets/universalhammer/items/storm_hammer.json` binds the model to the temporary storm display item. This is a bounded visual approximation, not execution of the original GLB triangles. Each cuboid face uses the full 0–16 UV rectangle; source triangle UVs and PBR/emissive response are not preserved exactly.

Regenerate both supplied conversions with:

```bash
python3 scripts/convert_hammer_glb.py
python3 scripts/convert_storm_glb.py
python3 -m unittest discover -s scripts -p 'test_*.py' -v
```

The storm tests check source counts, ribbon-station segmentation, deterministic output, target rotation fields, oriented cuboid corners, item/texture output, and rejection of animated or skinned input. CI regenerates both models and fails if the resource-pack source changes.

## What vanilla models cannot reproduce

- glTF skeletons, skins, morph targets, animation curves, and arbitrary mesh topology have no automatic vanilla item-model equivalent. Both conversions are intentionally static; the supplied GLBs contain no clips to preserve.
- PBR metallic/roughness and emissive shading are not reproduced by the vanilla JSON model. The base-color textures are retained; the Overcharged and Admin color grades are approximations, not a glTF PBR renderer.
- The original hammer converter intentionally rejects non-box geometry. The storm converter approximates arbitrary triangles with bounded oriented/segmented cuboids; it does not preserve arbitrary triangle topology exactly.
- The storm model uses multi-axis rotations introduced in Minecraft 1.21.11 and targets Minecraft 26.3. Older clients are not a supported target for that model.
- Display transforms are sized starting points, not a substitute for visual tuning. First-person, third-person, GUI, ground, and item-frame alignment still need a real-client check, including whether the enlarged OP icon clips.
- The plugin's `AnimationService` and particles are separate systems. They do not play GLB animation clips.

## Original audio assets

`scripts/generate_audio.py` deterministically synthesizes seven original mono OGG Vorbis cues (swing, charge, impact, storm, ultimate, transform, cooldown) into `assets/universalhammer/sounds/`. It uses no recorded samples or third-party audio. Regeneration requires the pinned packages in `scripts/requirements-audio.txt`; the generated OGG files are committed so normal CI builds do not need audio packages. `assets/universalhammer/sounds.json` maps those files to `universalhammer:*` sound events, and `scripts/validate_resource_pack.py` checks the manifest, referenced paths, and OGG Vorbis headers.

## Model previews

`scripts/render_model_preview.py` renders isometric previews of the packed item models (normal, Overcharged, Admin/OP, Storm) from the actual model JSON + textures, applying element rotations and canonical face UV orientation. It requires Pillow (`pip install pillow`) and is an offline inspection tool:

```bash
PYTHONPATH=.tools/preview-python python3 scripts/render_model_preview.py --output preview-hammer.png
```

A committed example is at `docs/previews/hammer-variants.png`. Previews approximate the client (no hand/display transforms or game lighting), so they complement — not replace — real-client checks.

## Validation and release limits

The automated pipeline checks geometry/UV conversion, storm segmentation and rotation math, normal/Overcharged/OP/storm display-scale regressions, Python regression tests, JSON parsing, local texture/model references, model bounds, display-scale bounds and rotation fields, PNG headers, sound-event references, and ZIP contents. The GitHub Actions workflow also compiles the Java 25 plugin, runs the JUnit suite, and starts a disposable Paper 26.3 server for initialization/reload smoke testing.

These checks do **not** prove real-client rendering, missing-texture behavior in every atlas context, hand alignment, ability hits, GUI interaction, multiplayer synchronization, or performance. Those remain explicit integration checks in `docs/TESTING.md`.

- [x] Supplied GLB inspected and source preserved.
- [x] Cuboid geometry, winding, normals, and UV orientation checked by the converter.
- [x] Generated JSON and texture references checked by the standard-library validator.
- [ ] Real Minecraft 26.3 client loads the pack with no missing textures or model errors.
- [ ] The storm model's oriented and curved segments are visually checked in a real client; automated previews are not client certification.
- [ ] First-/third-person and GUI transforms checked in game.
- [ ] Static model and plugin-driven animation timing checked with multiple players.
- [ ] Asset redistribution permission and attribution confirmed for the project.

## Provenance

The sources are the `hammer.glb` and `minecraft-hammer-ability-storm.glb` supplied with the project requests. No separate license or attribution metadata was supplied with the files; retain this provenance note and confirm redistribution permission before publishing the assets outside this project.

References used for format decisions: [glTF 2.0 specification](https://kcoley.github.io/glTF/specification/2.0/), [Minecraft model documentation](https://minecraft.wiki/w/Model), and [Minecraft texture metadata](https://minecraft.wiki/w/Resource_pack).
