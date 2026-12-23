#!/usr/bin/env python3
"""Makes the small sounds of a training. Both apps use the files in sounds/raw. Everything is calculated here, so
nothing comes from somebody else. Run it again after a change: python3 tools/make_sounds.py"""
import math
import pathlib
import struct
import wave

RATE = 44_100
OUT = pathlib.Path(__file__).resolve().parent.parent / "sounds" / "raw"
# A wooden bar: the tone itself, and above it a little that dies away at once.
PARTS = [(1.0, 1.0, 1.0), (2.0, 0.10, 0.6), (3.93, 0.16, 0.22), (9.2, 0.03, 0.08)]


def bar(pitch, long, loud):
    """One struck bar. `long` is how many seconds it takes to become three times softer."""
    out = []
    for n in range(int(RATE * long * 6)):
        t = n / RATE
        soft = 1 - math.exp(-t / 0.003)
        out.append(loud * soft * sum(a * math.sin(2 * math.pi * pitch * f * t) * math.exp(-t / (long * d)) for f, a, d in PARTS))
    return out


def together(*notes):
    """Notes as (seconds after the start, pitch in hertz, length, loudness)."""
    sounds = [(int(at * RATE), bar(pitch, long, loud)) for at, pitch, long, loud in notes]
    out = [0.0] * max(at + len(s) for at, s in sounds)
    for at, sound in sounds:
        for n, value in enumerate(sound):
            out[at + n] += value
    # A little of the room, so it does not sound dry.
    for back, share in ((0.031, 0.18), (0.047, 0.12), (0.071, 0.08)):
        d = int(back * RATE)
        out = [v + (out[n - d] * share if n >= d else 0) for n, v in enumerate(out)]
    fade = int(0.02 * RATE)
    return [v * min(1, (len(out) - n) / fade) for n, v in enumerate(out)]


SOUNDS = {
    # The last seconds before something starts.
    "tick": [(0, 523.25, 0.045, 0.34)],
    # Begin: the rest is over, or the seconds start to run.
    "go": [(0, 523.25, 0.13, 0.42), (0.15, 783.99, 0.20, 0.46)],
    # The goal is reached.
    "done": [(0, 523.25, 0.12, 0.34), (0.12, 659.26, 0.12, 0.36), (0.24, 1046.50, 0.24, 0.38)],
    # One more repetition.
    "rep": [(0, 783.99, 0.06, 0.40)],
    # Seen, but not counted.
    "miss": [(0, 392.00, 0.08, 0.40), (0.11, 329.63, 0.11, 0.40)],
}

if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for name, notes in SOUNDS.items():
        data = together(*notes)
        top = max(map(abs, data))
        assert top < 0.9, f"{name} is too loud: {top:.2f}"
        with wave.open(str(OUT / f"{name}.wav"), "wb") as file:
            file.setnchannels(1)
            file.setsampwidth(2)
            file.setframerate(RATE)
            file.writeframes(struct.pack(f"<{len(data)}h", *(round(v * 32767) for v in data)))
        print(f"{name}: {len(data) / RATE:.2f} s, peak {top:.2f}")
