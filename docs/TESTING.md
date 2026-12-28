# Testing and verification matrix

## Automated unit tests (server-independent)

The JUnit suite covers:

- ring geometry, radius boundaries, and clamped interpolation;
- independent cooldowns, expiry, snapshots, restoration, and invalid durations;
- progression levels, thresholds, upgrade costs, and maximum-tier behavior;
- all eleven ability identifiers, aliases, and settings validation;
- operator bypass rules and regular-player permission/progression enforcement;
- resource-pack ZIP extraction, path traversal rejection, and entry/size limits;
- effect-timeline ordering, sampled final frames, easing bounds/endpoints and known overshoot values for the extended families, and invalid timeline rejection;
- keyframed transform-track sampling (STEP/LINEAR/Catmull-Rom/BEZIER datapoint semantics, time sorting, once/loop/hold clip wrapping), display-spring transform mapping/interpolation clamping, and bone-rig hierarchy composition, sky-fall acceleration profile, and crater depth steps and procedural crater profile/model bounds;
- authored sound keys, vanilla fallbacks, and volume/pitch clamping.

Run with `mvn clean verify`. A passing unit suite is not evidence of real server compatibility.

## Current CI coverage

The `verify` job regenerates the hammer and storm models from their GLBs, runs eighteen server-independent Python conversion/validation/audio tests (including normal/Overcharged/OP/storm display sizing and the seven original OGG cues), checks that generated resources are reproducible, compiles all sources with Java 25, runs the JUnit suite (including bounded resource-pack extraction, effect-timeline, and sound-key tests), builds and validates the standalone resource-pack ZIP, and verifies that the same ZIP is embedded in the plugin JAR. The dependent `server-smoke` job downloads a stable Paper 26.3 server with SHA-256 verification, installs the CI-built plugin, starts Paper, executes `/hammer reload`, and checks both startup errors and the exported ZIP/extracted files. A successful smoke job verifies **initialization, reload, and embedded-pack export only**; it does not exercise a human player, client rendering, ability hits, GUI clicks, or multiplayer performance. A separate `release` job runs only on manual workflow dispatch, after both jobs pass, and refuses to overwrite an existing release.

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
- [ ] Player quit, world change, and reload cancel visual tasks and remove normal and storm displays.
- [ ] The storm ability respects its cooldown, unlock level, duration, and task/entity limits; effect lightning causes no fire or block changes.
- [ ] Cooldowns, XP, essence, tier, and selected ability survive a restart.
- [ ] GUI clicks cannot affect another player's inventory or select locked abilities.
- [ ] Resource pack loads with no missing model/texture errors in a real client.
- [ ] A joining player is offered the pack automatically (console shows the `Hosting Universal Hammer resource pack at ... (SHA-1 ...)` line), accepts it, and sees the custom hammer model/sounds without manual installation; remote players reach the host port and `public-host` resolves correctly.
- [ ] Normal, Overcharged, and OP/insane models render at the intended sizes in first person, third person, GUI, ground, and item frames without clipping.
- [ ] The storm model's angled/curved segments render at the intended size in first person, third person, GUI, and as a temporary ItemDisplay; no solid-slab fallback appears.
- [ ] Overcharge model and damage modifier expire and restore correctly.
- [ ] No terrain changes occur with the default configuration (the explicit admin `/hammer summon` test is the sole exception; its crater, stuck hammer, and earthquake need a real-client check).
- [ ] A short multiplayer run checks tick time, entity count, task count, and memory.

## Release gate

Do not publish a stable release until the CI build and unit tests pass, the resource pack is inspected, and the integration checks above have actual dated results. A development prerelease may be published only after the CI build, unit tests, resource validation, and Paper startup/reload smoke pass; its notes must explicitly list the unperformed client, gameplay, multiplayer, and performance checks. Never describe a prerelease as fully validated or bug-free.
