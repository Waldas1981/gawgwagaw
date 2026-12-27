# Testing and verification matrix

## Automated unit tests (server-independent)

The JUnit suite covers:

- ring geometry, radius boundaries, and clamped interpolation;
- independent cooldowns, expiry, snapshots, restoration, and invalid durations;
- progression levels, thresholds, upgrade costs, and maximum-tier behavior;
- all ten ability identifiers, aliases, and settings validation;
- operator bypass rules and regular-player permission/progression enforcement;
- resource-pack ZIP extraction, path traversal rejection, and entry/size limits;
- Paper visual-packet encoding and its exact field layout.

Run with `mvn clean verify`. The Fabric project additionally runs its payload decoder against an independently generated Paper-byte fixture with `./gradlew test`. A passing unit suite is not evidence of real server compatibility or real-client rendering.

## Current CI coverage

The `verify` job regenerates the hammer model from `hammer.glb`, runs the server-independent Python conversion tests, checks that generated resources are reproducible, compiles all plugin sources with Java 25, runs the JUnit suite (including bounded resource-pack extraction and visual-packet tests), builds and validates the standalone resource-pack ZIP, and verifies that the same ZIP is embedded in the plugin JAR. The dependent `fabric-build` job runs the GLB-to-mesh asset pipeline and compiles/tests the Minecraft 26.3 Fabric mod with the official 26.3 toolchain. The `server-smoke` job downloads a stable Paper 26.3 server with SHA-256 verification, installs the CI-built plugin, starts Paper, executes `/hammer reload`, and checks both startup errors and the exported ZIP/extracted files. A successful smoke job verifies **initialization, reload, and embedded-pack export only**; it does not exercise a human player, client rendering, Paper-to-Fabric delivery, ability hits, GUI clicks, or multiplayer performance. A separate `release` job runs only on manual workflow dispatch, after all three jobs pass, and refuses to overwrite an existing release.

## Required Paper 26.3 integration checks

These are designed checks, not claims of completed results:

- [ ] Plugin enables and disables cleanly with no lingering tasks/entities.
- [ ] `/hammer`, every subcommand, tab completion, and permission denial.
- [ ] Valid and invalid configuration values fall back without startup failure.
- [ ] Hammer recognition survives inventory moves and server restarts.
- [ ] Each ability activates, respects cooldown/unlock/permission, and damages eligible targets.
- [ ] OPs can select and activate every enabled ability while regular players remain restricted; disabled abilities and terrain protection remain enforced.
- [ ] The OP appearance is applied to existing and newly given hammers and restores correctly if operator status changes.
- [ ] Two players activate different abilities simultaneously without crossing cooldowns or task ownership.
- [ ] Player quit, world change, and reload cancel visual tasks and remove displays.
- [ ] Cooldowns, XP, essence, tier, and selected ability survive a restart.
- [ ] GUI clicks cannot affect another player's inventory or select locked abilities.
- [ ] Resource pack loads with no missing model/texture errors in a real client.
- [ ] Overcharge model and damage modifier expire and restore correctly.
- [ ] No terrain changes occur with the default configuration.
- [ ] A short multiplayer run checks tick time, entity count, task count, and memory.

## Required Fabric 26.3 integration checks

These are designed checks, not claims of completed results:

- [ ] Fabric Loader 0.20.1+ and Fabric API 0.170.0+26.3 load `UniversalHammer-fabric-0.1.0.jar` on Minecraft 26.3 without mod errors.
- [ ] The client advertises `universalhammer:ability`, and Paper delivers the typed payload through its plugin-message bridge.
- [ ] The generated GLB mesh and all three texture variants load without missing-texture errors.
- [ ] First-person, third-person, inventory, and hotbar presentation are checked; duplicate vanilla/mod presentation is resolved if necessary.
- [ ] Normal, Overcharged, and OP appearances synchronize and restore correctly.
- [ ] All ten ability events animate at the expected origin/target with bounded effects.
- [ ] Quit, world change, disconnect, reconnect, and server restart remove or restore client state correctly.
- [ ] Two-player and multi-ability sessions remain within the client state/effect limits and acceptable frame time.
- [ ] Clients without the mod retain the plugin/resource-pack fallback; clients without an accepted pack retain the documented checker limitation.

## Release gate

Do not publish a stable release until the CI build and unit tests pass, the resource pack is inspected, and the integration checks above have actual dated results. A development prerelease may be published only after the plugin/Fabric builds, unit and codec tests, resource validation, and Paper startup/reload smoke pass; its notes must explicitly list the unperformed client, Paper-to-Fabric delivery, gameplay, multiplayer, and performance checks. Never describe a prerelease as fully validated or bug-free.
