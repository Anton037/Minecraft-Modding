"""Builds every Soulshift sound from scratch (numpy + ffmpeg). Run: python3 tools/make_sounds.py"""
import subprocess
import tempfile
import wave
from pathlib import Path

import numpy as np

RATE = 44100
OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/soulshift/sounds"
rng = np.random.default_rng(7)


def t(sec):
    return np.arange(int(RATE * sec)) / RATE


def env(n, attack, release, curve=2.0):
    x = np.ones(n)
    a, r = int(attack * RATE), int(release * RATE)
    x[:a] = np.linspace(0, 1, a)
    x[-r:] *= np.linspace(1, 0, r) ** curve
    return x


def sweep(f0, f1, sec, power=1.0):
    x = t(sec)
    f = f0 + (f1 - f0) * (x / sec) ** power
    return np.sin(2 * np.pi * np.cumsum(f) / RATE)


def noise(sec, low, high):
    n = int(RATE * sec)
    spec = np.fft.rfft(rng.standard_normal(n))
    f = np.fft.rfftfreq(n, 1 / RATE)
    spec *= 1 / (1 + (f / high) ** 6) * (1 - 1 / (1 + (f / low) ** 6))
    y = np.fft.irfft(spec, n)
    return y / np.abs(y).max()


def moving_noise(sec, f0, f1, width=0.5):
    """Wind-like noise whose pitch glides from f0 to f1."""
    parts, step = 24, sec / 24
    n = int(RATE * sec)
    y, w = np.zeros(n), np.zeros(n)
    for i in range(parts):
        f = f0 * (f1 / f0) ** (i / (parts - 1))
        band = noise(step * 2, f * (1 - width), f * (1 + width)) * np.hanning(int(RATE * step * 2))
        a = int(i * step * RATE)
        b = min(n, a + len(band))
        y[a:b] += band[: b - a]
    return y


def bell(freq, sec, bright=1.0):
    x = t(sec)
    y = sum(a * bright**i * np.sin(2 * np.pi * freq * r * x) * np.exp(-x * d) for i, (r, a, d) in enumerate(((1, 1, 4), (2.01, 0.5, 6), (2.99, 0.3, 8), (4.2, 0.2, 11), (5.4, 0.12, 14))))
    return y * env(len(x), 0.004, 0.08)


def voice(freq, sec, vowel=(420, 900, 2400), wobble=5.0):
    """A breathy ghost choir note."""
    x = t(sec)
    y = np.zeros(len(x))
    for detune in (0.994, 1.0, 1.007):
        f = freq * detune * (1 + 0.012 * np.sin(2 * np.pi * wobble * x + detune * 40))
        ph = 2 * np.pi * np.cumsum(f) / RATE
        for k in range(1, 22):
            h = freq * k
            gain = sum(np.exp(-(((h - v) / (110 + 0.09 * v)) ** 2)) for v in vowel) + 0.03 / k
            y += gain * np.sin(k * ph)
    y += 0.7 * noise(sec, vowel[0], vowel[2])
    return y / np.abs(y).max()


def mix(length, *parts):
    y = np.zeros(int(RATE * length))
    for start, gain, s in parts:
        a = int(start * RATE)
        b = min(len(y), a + len(s))
        y[a:b] += gain * s[: b - a]
    return y


def room(y, amount=0.3, tail=0.5):
    """Small synthetic reverb."""
    n = int(tail * RATE)
    ir = rng.standard_normal(n) * np.exp(-np.arange(n) / RATE * 9)
    ir[: int(0.008 * RATE)] = 0
    size = len(y) + n
    wet = np.fft.irfft(np.fft.rfft(y, size) * np.fft.rfft(ir, size), size)
    wet *= np.abs(y).max() / np.abs(wet).max()
    out = np.zeros(size)
    out[: len(y)] = y
    return out + amount * wet


def save(name, y, peak=0.8):
    y = np.tanh(y / np.abs(y).max() * 1.2)
    y = y / np.abs(y).max() * peak
    y[-600:] *= np.linspace(1, 0, 600)
    with tempfile.NamedTemporaryFile(suffix=".wav") as f:
        with wave.open(f.name, "wb") as w:
            w.setparams((1, 2, RATE, 0, "NONE", ""))
            w.writeframes((y * 32767).astype("<i2").tobytes())
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", f.name, "-ac", "1", "-c:a", "libvorbis", "-q:a", "5", str(OUT / f"{name}.ogg")], check=True)
    print(f"{name}: {len(y) / RATE:.2f}s")


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    fade = lambda y, a, r: y * env(len(y), a, r)

    # A soul rushes in (rising wind), then lands with a chime.
    save("soul_collect", room(mix(1.3,
        (0.0, 0.5, fade(moving_noise(0.6, 350, 2600), 0.25, 0.12)),
        (0.05, 0.35, fade(voice(330, 0.7), 0.2, 0.3)),
        (0.5, 0.5, bell(784, 0.8)), (0.58, 0.45, bell(1175, 0.7)), (0.66, 0.35, bell(1568, 0.6)))))

    # Body tears into a new one: deep drop, crackle, ghost breath, thump.
    crackle = noise(0.5, 900, 7000) * (rng.random(int(0.5 * RATE)) > 0.985).astype(float)
    crackle = np.convolve(crackle, np.exp(-np.arange(400) / 60), "same")
    save("shift", room(mix(1.1,
        (0.0, 0.8, fade(sweep(300, 48, 0.55, 0.5), 0.01, 0.2)),
        (0.0, 0.5, fade(moving_noise(0.55, 2400, 260), 0.03, 0.2)),
        (0.05, 0.5, crackle / np.abs(crackle).max()),
        (0.1, 0.45, fade(voice(147, 0.8, (350, 700, 2100)), 0.1, 0.45)),
        (0.42, 0.9, fade(sweep(110, 38, 0.35, 0.4), 0.004, 0.25))), 0.35))

    # The same idea backwards and lighter.
    save("unshift", room(mix(0.8,
        (0.0, 0.5, fade(sweep(70, 420, 0.4, 1.8), 0.05, 0.12)),
        (0.0, 0.5, fade(moving_noise(0.45, 300, 2800), 0.1, 0.12)),
        (0.05, 0.35, fade(voice(294, 0.5), 0.1, 0.3)),
        (0.36, 0.35, bell(988, 0.4))), 0.3))

    # Glass-like shatter over a falling wail.
    shards = [(0.02 + rng.random() * 0.45, 0.2 + rng.random() * 0.25, bell(rng.uniform(1400, 4200), rng.uniform(0.2, 0.5), 1.2)) for _ in range(22)]
    wail = t(1.1)
    wail_f = 620 * (0.32 ** (wail / 1.1)) * (1 + 0.02 * np.sin(2 * np.pi * 7 * wail))
    save("soul_break", room(mix(1.5,
        (0.0, 1.0, fade(noise(0.12, 500, 9000), 0.001, 0.11)),
        (0.0, 0.9, fade(sweep(160, 35, 0.6, 0.5), 0.002, 0.4)),
        (0.05, 0.3, fade(np.sin(2 * np.pi * np.cumsum(wail_f) / RATE), 0.05, 0.6)),
        (0.05, 0.3, fade(voice(196, 1.0), 0.05, 0.7)), *shards), 0.35, 0.8))

    # Proud rising arpeggio with a choir under it.
    save("mastery", room(mix(1.5,
        *((0.11 * i, 0.5, bell(f, 1.0)) for i, f in enumerate((523, 659, 784, 1047))),
        (0.3, 0.35, fade(voice(262, 1.1), 0.2, 0.5)), (0.3, 0.3, fade(voice(392, 1.1), 0.2, 0.5))), 0.35, 0.7))

    # Old pages and a whisper.
    save("book_open", room(mix(0.65,
        (0.0, 0.6, fade(noise(0.14, 700, 5000), 0.03, 0.1)), (0.13, 0.5, fade(noise(0.18, 500, 3500), 0.05, 0.12)),
        (0.05, 0.25, fade(voice(220, 0.55), 0.15, 0.3))), 0.2, 0.3), 0.55)


if __name__ == "__main__":
    main()
