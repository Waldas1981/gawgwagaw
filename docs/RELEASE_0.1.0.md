## Contents

- `UniversalHammer-0.1.0.jar` — Paper plugin built by the verified CI job.
- `UniversalHammer-resource-pack.zip` — standalone client resource pack built from the same sources.
- `UniversalHammer-fabric-0.1.0.jar` — experimental Minecraft 26.3 Fabric client-model mod built by the verified CI job.
- `SHA256SUMS.txt` — SHA-256 checksums for the binary artifacts.
- `RELEASE_NOTES.md` — this note with the exact commit and CI run link.

## Model and asset notes

The supplied `hammer.glb` was converted to 43 vanilla cuboid elements with 258 textured faces and a 128×128 extracted atlas. Separate Overcharged and operator/Admin models use deterministic violet/blue and crimson/violet/gold texture grades with alpha preserved. The source has no animation clips or skins; this is a static conversion, not GLB animation support. Vanilla JSON does not reproduce the source's PBR metallic/roughness/emissive shading. The pack contains three item definitions, three models, three PNG atlases, and `pack.mcmeta`.

The Fabric mod uses a separate offline conversion of the same GLB into a static triangle mesh and PNG atlases. It supports normal, Overcharged, and OP/Admin appearances and short-lived ability model animations. It does not include runtime glTF/PBR or skeletal-animation support. See `docs/MODEL_PIPELINE.md` and `docs/CLIENT_MOD.md` in the source repository for the reproducible converters and detailed limitations.

## Verification gate

This prerelease is created only after the workflow's `verify`, `fabric-build`, and `server-smoke` jobs pass. Those jobs cover Java 25 plugin/Fabric compilation, JUnit and payload-codec tests, Python GLB/mesh tests, reproducible generated resources, resource-pack/ZIP validation, and disposable Paper 26.3 startup plus `/hammer reload`. The CI run linked above is the authoritative result for this exact commit.

## Not verified by this release

- Real Minecraft client rendering, missing-texture behavior, and first-/third-person/GUI alignment.
- Actual Paper-to-Fabric plugin-message delivery and typed-payload dispatch in a multiplayer session.
- Human-player ability hits, GUI interaction, multiplayer synchronization, disconnect/restart behavior, and performance.
- Any claim that the plugin is bug-free or fully integration-tested.

Terrain modification remains disabled by default; player builds must be protected. Install the plugin JAR on Paper 26.3 with Java 25. For the no-mod fallback, install/enable `UniversalHammer-resource-pack.zip` on a Minecraft Java Edition 26.3 client (Settings → Resource Packs → Open Pack Folder, reload, enable). For the experimental mod route, additionally install Fabric Loader/API 26.3 and `UniversalHammer-fabric-0.1.0.jar` on each modded client; see `docs/CLIENT_MOD.md`. A local server ZIP is not automatically delivered to clients; optional HTTPS delivery requires an explicit URL and SHA-1. See `docs/CLIENT_RESOURCE_PACK.md` for troubleshooting. Operators receive all ten abilities and the OP/insane appearance on the same hammer; disabled abilities, cooldowns, and terrain protection still apply.
