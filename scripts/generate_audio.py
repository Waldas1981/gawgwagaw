#!/usr/bin/env python3
"""Generate original, deterministic weapon sound cues as mono OGG Vorbis.

This is an asset-production tool, not a runtime dependency. Install the packages in
scripts/requirements-audio.txt to regenerate the committed files. The synthesis is
original to this project and uses no recorded or third-party audio samples.
"""

from __future__ import annotations

import argparse
from pathlib import Path

import numpy as np
import soundfile as sf

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_OUTPUT = ROOT / "src/main/resources/resource-pack/assets/universalhammer/sounds"
SAMPLE_RATE = 22_050


def timeline(duration: float) -> np.ndarray:
    return np.arange(int(duration * SAMPLE_RATE), dtype=np.float64) / SAMPLE_RATE


def fade(samples: np.ndarray) -> np.ndarray:
    result = np.asarray(samples, dtype=np.float64).copy()
    edge = min(len(result) // 2, int(0.008 * SAMPLE_RATE))
    if edge > 0:
        ramp = np.linspace(0.0, 1.0, edge)
        result[:edge] *= ramp
        result[-edge:] *= ramp[::-1]
    return result


def write_cue(output: Path, name: str, samples: np.ndarray) -> None:
    samples = np.nan_to_num(samples, nan=0.0, posinf=0.0, neginf=0.0)
    peak = float(np.max(np.abs(samples))) if len(samples) else 0.0
    if peak > 0.0:
        samples = samples * (0.82 / peak)
    samples = fade(samples)
    output.mkdir(parents=True, exist_ok=True)
    sf.write(output / f"{name}.ogg", samples, SAMPLE_RATE, format="OGG", subtype="VORBIS")


def swing() -> np.ndarray:
    t = timeline(0.28)
    rng = np.random.default_rng(101)
    envelope = np.sin(np.pi * np.clip(t / 0.28, 0.0, 1.0)) ** 1.7
    noise = rng.normal(0.0, 1.0, len(t))
    sweep = np.sin(2.0 * np.pi * (190.0 * t - 180.0 * t * t))
    return envelope * (0.55 * noise + 0.45 * sweep)


def charge() -> np.ndarray:
    t = timeline(1.10)
    progress = t / 1.10
    frequency = 105.0 + 330.0 * progress * progress
    phase = 2.0 * np.pi * np.cumsum(frequency) / SAMPLE_RATE
    envelope = np.sin(np.pi * progress) ** 0.7
    tremolo = 0.72 + 0.28 * np.sin(2.0 * np.pi * (5.0 + 8.0 * progress) * t)
    tone = np.sin(phase) + 0.32 * np.sin(phase * 2.01) + 0.16 * np.sin(phase * 3.98)
    return envelope * tremolo * tone


def impact() -> np.ndarray:
    t = timeline(0.72)
    rng = np.random.default_rng(103)
    low_phase = 2.0 * np.pi * (82.0 * t - 38.0 * t * t)
    low = np.sin(low_phase) * np.exp(-5.5 * t)
    noise = rng.normal(0.0, 1.0, len(t)) * np.exp(-12.0 * t)
    click = np.sin(2.0 * np.pi * 1250.0 * t) * np.exp(-35.0 * t)
    return 0.85 * low + 0.42 * noise + 0.18 * click


def storm() -> np.ndarray:
    t = timeline(0.86)
    rng = np.random.default_rng(104)
    crackle = rng.normal(0.0, 1.0, len(t))
    gate = (rng.random(len(t)) > 0.94).astype(np.float64)
    gate = np.convolve(gate, np.ones(18) / 18.0, mode="same")
    electric = np.sin(2.0 * np.pi * (820.0 * t + 90.0 * np.sin(2.0 * np.pi * 7.0 * t)))
    envelope = np.exp(-2.8 * t) * (0.35 + 0.65 * gate)
    return envelope * (0.48 * crackle + 0.52 * electric)


def ultimate() -> np.ndarray:
    t = timeline(1.45)
    progress = t / 1.45
    envelope = np.sin(np.pi * progress) ** 0.55
    drone = np.sin(2.0 * np.pi * (52.0 * t + 12.0 * t * t))
    fifth = np.sin(2.0 * np.pi * (78.0 * t + 18.0 * t * t))
    dissonance = np.sin(2.0 * np.pi * (113.0 * t - 9.0 * t * t))
    swell = np.sin(2.0 * np.pi * (180.0 * t + 420.0 * t * t)) * progress**3
    return envelope * (0.48 * drone + 0.28 * fifth + 0.16 * dissonance + 0.20 * swell)


def transform() -> np.ndarray:
    t = timeline(0.68)
    result = np.zeros(len(t), dtype=np.float64)
    for index, frequency in enumerate((220.0, 330.0, 440.0, 660.0)):
        start = index * 0.075
        local = np.maximum(0.0, t - start)
        gate = (t >= start).astype(np.float64)
        result += gate * np.sin(2.0 * np.pi * frequency * local) * np.exp(-8.0 * local) * (0.8 - index * 0.1)
    return result


def cooldown() -> np.ndarray:
    t = timeline(0.46)
    first = np.sin(2.0 * np.pi * 660.0 * t) * np.exp(-8.0 * t)
    second = np.sin(2.0 * np.pi * 990.0 * t) * np.exp(-10.0 * np.maximum(0.0, t - 0.09)) * (t >= 0.09)
    return 0.65 * first + 0.35 * second


CUES = {
    "swing": swing,
    "charge": charge,
    "impact": impact,
    "storm": storm,
    "ultimate": ultimate,
    "transform": transform,
    "cooldown": cooldown,
}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT)
    args = parser.parse_args()
    for name, generator in CUES.items():
        write_cue(args.output, name, generator())
        print(f"Wrote {args.output / (name + '.ogg')}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
