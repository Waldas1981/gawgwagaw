# Third-party code attributions

This project is MIT-licensed. The following non-trivial pieces of code were
adapted from MIT-licensed projects, as required by their licenses. Adapted
code keeps its original notices; everything else in this repository is our
own work.

## RadiantEngine — by Privalo21

- Repository: RadiantEngine (branch `main`), MIT License,
  Copyright (c) 2026 Privalo21.
- Borrowed (adapted): the Blockbench keyframe-channel sampler in
  `blueprint/animation/Channel.java` — pre/post datapoint semantics,
  STEP/LINEAR/Catmull-Rom (SMOOTH)/BEZIER interpolation with clamped handles
  and bisection solving — re-expressed over a combined
  `(position, rotationDegreesXYZ, scale)` value in
  `animation/TransformTrack.java`.
- Borrowed (adapted): the display-send pattern in `model/bone/RenderBehavior.java`
  and `model/bone/PartFactory.java` — native `Transformation` with
  interpolation delay `0` and a configured duration, quaternion left-rotation,
  and the epsilon change-gate that avoids re-sending unchanged transforms —
  re-expressed in `animation/DisplaySpring.java`.
- Borrowed (adapted): clip loop-mode semantics from
  `blueprint/animation/LoopMode.java` and `animation/runtime/AnimationProperty.java`
  (once/hold/loop time handling and tolerant name parsing) — re-expressed as
  `TransformTrack.LoopMode`; the parent/child composition in
  `model/bone/RigBone.java` (global scale = parent × local, child offset
  scaled-then-rotated by the parent, quaternion product) — re-expressed in
  `animation/BoneRig.java`; and, at pattern level, the display defaults in
  `model/bone/PartFactory.java` (a 2-tick teleport duration alongside
  interpolation) — applied to this plugin's temporary displays in
  `animation/AnimationService.java`.
- Surveyed but not borrowed from (patterns/license-incompatible code):
  AnimatedJava, ModelEngine (closed source), HologramLib (GPL-3.0),
  administrateclouds/animations (AGPL-3.0), and Blockbuster (client-side
  mod). See `docs/ANIMATION_RESEARCH.md`.

## BetterModel — by toxicity188

- Repository: BetterModel (branch `v3`), MIT License,
  Copyright (c) 2024–2026 toxicity188.
- Borrowed (adapted): design patterns from
  `api/animation/keyframe/Keyframe.java` and `KeyframeVector.java` — shared
  `ZERO`/`ONE` sentinels, constant folding of operations, and vector-level
  `operate`/`map`/`weight` composition — re-expressed as
  `TransformTrack.Value` helpers (`lerp`, `weighted`, `plus`, `closeTo`) in
  `animation/TransformTrack.java`. No BetterModel source code is copied
  verbatim; only the composition pattern is reused.

## GeckoLib — by the GeckoLib contributors

- Repository: GeckoLib (bernie-g/geckolib, branch `main`), MIT License,
  Copyright (c) 2026 GeckoLib.
- Borrowed (adapted): the easing function set and the easeOut/easeInOut
  combinator structure from
  `common/src/main/java/com/geckolib/animation/object/EasingType.java`
  (quad, sine, quart, back, cosine-elastic, and adjustable-bounce
  families) — re-expressed in `animation/Easing.java`. GeckoLib's stepped
  easing function (which carries a separate MIT notice by Boris
  Chumichev) was not used.

Original license texts are reproduced below. In accordance with the MIT
terms, these notices are included in all copies or substantial portions.

MIT License — RadiantEngine (Copyright (c) 2026 Privalo21)

MIT License

Copyright (c) 2026 Privalo21

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.

---

MIT License — BetterModel (Copyright (c) 2024–2026 toxicity188)

MIT License

Copyright (c) 2024–2026 toxicity188

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE SOFTWARE OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.


---

MIT License — GeckoLib (Copyright (c) 2026 GeckoLib)

MIT License

Copyright (c) 2026 GeckoLib

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
