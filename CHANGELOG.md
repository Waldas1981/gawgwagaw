# Changelog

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

Compilation, unit tests, resource-pack packaging, and the Paper initialization/reload smoke test pass in CI. Real-client rendering and multiplayer ability/performance testing remain pending; this is not a published release.
