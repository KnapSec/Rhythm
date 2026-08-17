#!/usr/bin/env python3
"""
Generates Rhythm's four notification tones.

Why synthesise rather than download a sound?

Rhythm is GPL v3, and an audio file pulled from a "royalty free" site carries
provenance nobody can audit later — "royalty free" is a marketing phrase, not a
licence. Generating the tones from a committed script makes them unambiguously part
of this project under this project's licence, and lets anyone reproduce them byte for
byte with nothing but a Python interpreter.

Uses the Python standard library only. No ffmpeg, no numpy, no pip install.

    python3 tools/generate_tones.py

Output: app/src/main/res/raw/ting_<name>_v1.wav

⚠️  The filenames are FROZEN. Android resolves a notification channel's sound by
    resource path at playback time, and a channel's sound cannot be changed after the
    channel is created. To alter a tone, add a _v2 file and bump CHANNEL_SCHEMA in the
    notification layer — never overwrite a _v1 file that has shipped.
"""

import math
import os
import struct
import wave

SAMPLE_RATE = 22_050          # Plenty: the highest partial here is 2.1 kHz.
PEAK_DBFS = -12.0             # Deliberately softer than Android's default tones.
ATTACK_SECONDS = 0.005        # Raised-cosine fade-in; without it there is an audible click.

OUT_DIR = os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
    "app", "src", "main", "res", "raw",
)

# name -> (partials in Hz, decay time constant, total seconds, pulse offsets in seconds)
#
# Partial ratios are deliberately non-integer (1.5, not 2.0). An octave reads as a
# flat "beep"; a fifth reads as a bell, which is what makes a reminder feel like a
# gentle prompt rather than an alarm.
TONES = {
    "crystal":   ([1200.0, 1800.0], 0.090, 0.28, [0.0]),
    "zen":       ([660.0, 990.0],   0.250, 0.60, [0.0]),
    "energetic": ([1400.0, 2100.0], 0.060, 0.32, [0.0, 0.13]),
    "classic":   ([880.0, 1320.0],  0.120, 0.35, [0.0]),
}


def render(partials, tau, duration, pulses):
    """One mono float buffer in [-1, 1]."""
    total = int(SAMPLE_RATE * duration)
    buf = [0.0] * total
    attack = max(1, int(SAMPLE_RATE * ATTACK_SECONDS))

    for pulse_start in pulses:
        offset = int(SAMPLE_RATE * pulse_start)
        for i in range(offset, total):
            t = (i - offset) / SAMPLE_RATE
            envelope = math.exp(-t / tau)
            if i - offset < attack:
                # Raised cosine, so the onset is smooth instead of a step.
                envelope *= 0.5 * (1.0 - math.cos(math.pi * (i - offset) / attack))
            # Upper partial sits lower in the mix; equal weights sound harsh.
            sample = sum(
                math.sin(2.0 * math.pi * f * t) * (1.0 if n == 0 else 0.45)
                for n, f in enumerate(partials)
            )
            buf[i] += sample * envelope

    peak = max(abs(s) for s in buf) or 1.0
    target = 10.0 ** (PEAK_DBFS / 20.0)
    return [s / peak * target for s in buf]


def write_wav(path, samples):
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SAMPLE_RATE)
        w.writeframes(
            b"".join(
                struct.pack("<h", max(-32768, min(32767, int(s * 32767))))
                for s in samples
            )
        )


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    for name, (partials, tau, duration, pulses) in TONES.items():
        path = os.path.join(OUT_DIR, f"ting_{name}_v1.wav")
        write_wav(path, render(partials, tau, duration, pulses))
        print(f"  {os.path.basename(path):<26} {os.path.getsize(path) / 1024:6.1f} KB")


if __name__ == "__main__":
    print("Generating Rhythm notification tones ->", OUT_DIR)
    main()
