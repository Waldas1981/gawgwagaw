## Contents

- `UniversalHammer-0.1.0.jar` — Paper plugin built by the verified CI job.
- `UniversalHammer-resource-pack.zip` — standalone client resource pack built from the same sources.
- `SHA256SUMS.txt` — SHA-256 checksums for the two binary artifacts.
- `RELEASE_NOTES.md` — this note with the exact commit and CI run link.

## Model and asset notes

The supplied `hammer.glb` was converted to 43 vanilla cuboid elements with 258 textured faces and a 128×128 extracted atlas. A separate Overcharged model uses a deterministic violet/blue texture grade with alpha preserved. The source has no animation clips or skins; this is a static conversion, not GLB animation support. Vanilla JSON does not reproduce the source's PBR metallic/roughness/emissive shading.

See `docs/MODEL_PIPELINE.md` in the source repository for the reproducible converter and detailed limitations.

## Verification gate

This prerelease is created only after the workflow's `verify` and `server-smoke` jobs pass. Those jobs cover Java 25 compilation and JUnit tests, Python GLB conversion tests, reproducible generated resources, resource-pack/ZIP validation, and disposable Paper 26.3 startup plus `/hammer reload`. The CI run linked above is the authoritative result for this exact commit.

## Not verified by this release

- Real Minecraft client rendering, missing-texture behavior, and first-/third-person/GUI alignment.
- Human-player ability hits, GUI interaction, multiplayer synchronization, disconnect/restart behavior, and performance.
- Any claim that the plugin is bug-free or fully integration-tested.

Terrain modification remains disabled by default; player builds must be protected. Install the JAR on Paper 26.3 with Java 25 and enable the resource pack on a Minecraft Java Edition 26.3 client. Manual pack installation is the default.
