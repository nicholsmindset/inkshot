#!/usr/bin/env python3
"""Generate the two PLACEHOLDER alarm sounds (soft synthesized bell tones, no recitation).

These are original, programmatically generated tones released under CC0 — no third-party audio.
They stand in until licensed adhan recordings are added (see alarms/src/main/res/raw/README.md).

    python3 tools/gen_placeholder_audio.py
"""

import math
import struct
import wave
from pathlib import Path

RATE = 22050
OUT = Path(__file__).resolve().parent.parent / "alarms" / "src" / "main" / "res" / "raw"


def bell(freq: float, start: float, length: float, total: float, amp: float = 0.35) -> list[float]:
    """A bell-like tone: fundamental + soft inharmonic partials, exponential decay."""
    n_total = int(total * RATE)
    out = [0.0] * n_total
    partials = [(1.0, 1.0), (2.0, 0.35), (2.76, 0.2), (5.4, 0.06)]
    s0 = int(start * RATE)
    for i in range(int(length * RATE)):
        t = i / RATE
        env = math.exp(-3.0 * t) * min(1.0, t / 0.01)
        v = sum(a * math.sin(2 * math.pi * freq * m * t) for m, a in partials)
        if s0 + i < n_total:
            out[s0 + i] += amp * env * v
    return out


def mix(*tracks: list[float]) -> list[float]:
    return [sum(s) for s in zip(*tracks)]


def write(name: str, samples: list[float]) -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    peak = max(abs(s) for s in samples) or 1.0
    with wave.open(str(OUT / f"{name}.wav"), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(32767 * 0.8 * s / peak)) for s in samples))
    print(f"wrote {OUT / name}.wav")


def main() -> None:
    total = 8.0
    # A: three rising bells, repeated.
    a = [bell(f, s, 2.5, total) for s, f in [(0.0, 523.25), (0.6, 659.25), (1.2, 783.99), (4.0, 523.25), (4.6, 659.25), (5.2, 783.99)]]
    write("placeholder_a", mix(*a))
    # B (Fajr): slower, lower, gentler.
    b = [bell(f, s, 3.0, total, 0.3) for s, f in [(0.0, 392.0), (1.2, 493.88), (2.4, 587.33), (4.8, 392.0), (6.0, 493.88)]]
    write("placeholder_b", mix(*b))
    # Short chime for the Work profile (FR-09): two soft notes, 1.5 s.
    c = [bell(f, s, 1.2, 1.5, 0.25) for s, f in [(0.0, 659.25), (0.25, 880.0)]]
    write("chime_short", mix(*c))


if __name__ == "__main__":
    main()
