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

The normal model has 43 elements and 258 faces and uses `minecraft:block/block` as its cuboid-model parent (`item/generated` is reserved for flat layer textures). Its geometry is uniformly scaled by `16 / 1.75` so the hammer is 16 model units tall, centered on X/Z, and placed with its bottom at Y=0. The converted bounds are approximately `[2.857143, 0, 5.485714]` to `[13.142857, 16, 10.514286]`. The Overcharged and operator/Admin models inherit the normal geometry and override the texture variables; they are not second animations or skinned models. The complete pack contains three item definitions, three models, three PNG atlases, and `pack.mcmeta` (10 files).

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

The resource-pack converter requires a flat scene with identity node transforms and one shared embedded base-color atlas. Unsupported node hierarchies, non-box geometry, animations, skins, missing textures, and inconsistent UV mappings fail with an error instead of being silently approximated. Generated files are checked by CI with `git diff --exit-code` after regeneration.

## Fabric static-mesh conversion

The companion mod uses a second, intentionally limited pipeline:

```bash
python3 scripts/prepare_fabric_assets.py
cd fabric && ./gradlew --no-daemon build
```

`prepare_fabric_assets.py` reads the same root `hammer.glb` and writes `hammer_mesh.json` plus normal, Overcharged, and Admin PNG atlases under `fabric/src/main/resources/assets/universalhammer/`. It preserves triangle geometry, UVs, material colors, node transforms, and embedded/local PNG base-color textures. It supports triangle, strip, and fan primitives, but rejects animated/skinned assets, sparse accessors, remote textures, and non-PNG textures. The resulting mod does not include a runtime glTF/PBR engine and does not claim skeletal animation or full PBR support.

The Fabric build compiles against Minecraft 26.3, Fabric Loader 0.20.1, and Fabric API 0.170.0+26.3. Its payload test decodes an independently generated Paper-byte fixture. These are compile/codec checks, not a real-client rendering test.

## What vanilla models cannot reproduce

- glTF skeletons, skins, morph targets, animation curves, and arbitrary mesh topology have no automatic vanilla item-model equivalent. This conversion is intentionally static; the GLB contains no clips to preserve.
- PBR metallic/roughness and emissive shading are not reproduced by the vanilla JSON model. The base-color atlas is retained; the Overcharged and Admin color grades are approximations, not a glTF PBR renderer.
- Arbitrary triangles, non-axis-aligned cuboids, and free multi-axis element rotations are not accepted by this converter. Bake or simplify such geometry in a modeling tool first.
- Display transforms are starting points. First-person, third-person, GUI, ground, and item-frame alignment still need a real-client check.
- The plugin's `AnimationService` and particles are separate systems. They do not play GLB animation clips.

## Validation and release limits

The automated pipeline checks geometry/UV conversion, Python regression tests, JSON parsing, local texture/model references, model bounds, PNG headers, ZIP contents, and the Fabric mesh/payload fixtures. The GitHub Actions workflow also compiles the Java 25 plugin and Fabric mod, runs the JUnit suites, and starts a disposable Paper 26.3 server for initialization/reload smoke testing.

These checks do **not** prove real-client rendering, missing-texture behavior in every atlas context, hand alignment, ability hits, GUI interaction, multiplayer synchronization, or performance. Those remain explicit integration checks in `docs/TESTING.md`.

- [x] Supplied GLB inspected and source preserved.
- [x] Cuboid geometry, winding, normals, and UV orientation checked by the converter.
- [x] Generated JSON and texture references checked by the standard-library validator.
- [ ] Real Minecraft client loads the pack with no missing textures or model errors.
- [ ] First-/third-person and GUI transforms checked in game.
- [ ] Static model and plugin-driven animation timing checked with multiple players.
- [ ] Asset redistribution permission and attribution confirmed for the project.

## Provenance

The source is the `hammer.glb` supplied with the project request. No separate license or attribution metadata was supplied with the file; retain this provenance note and confirm redistribution permission before publishing the asset outside this project.

References used for format decisions: [glTF 2.0 specification](https://kcoley.github.io/glTF/specification/2.0/), [Minecraft model documentation](https://minecraft.wiki/w/Model), and [Minecraft texture metadata](https://minecraft.wiki/w/Resource_pack).
