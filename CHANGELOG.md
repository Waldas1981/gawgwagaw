# Changelog

## Unreleased

- Embedded `UniversalHammer-resource-pack.zip` in the plugin JAR and added safe runtime export/extraction to the plugin data folder.
- Added nested-JAR validation, extraction regression tests, and Paper smoke checks for the embedded pack.
- Added distinct layered visuals to all ten abilities with bounded shockwave, spiral, and radial-crack particle primitives.
- Added operator mode: OPs unlock every enabled ability and receive a separate OP/insane model, name, lore, and idle aura on the same hammer.
- Added a reproducible third resource-pack model/texture variant and documented manual client installation plus optional HTTPS delivery.
- Added an experimental Minecraft 26.3 Fabric client mod with offline GLB-derived static mesh/texture assets, bounded world/ability rendering, and normal/Overcharged/OP appearances.
- Added the Paper `universalhammer:ability` visual-event bridge, join/equip/quit synchronization, exact packet encoding tests, and a Fabric decoder fixture.
- Added CI compilation/tests for the Fabric project; real Paper-to-Fabric delivery and client rendering remain unverified.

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
