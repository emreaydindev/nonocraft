#!/usr/bin/env python3
"""Synthesizes Nonocraft's sound effects and ambient loop (D§17).

Every sound is made here from plain oscillators, so the audio is our own work with
no third-party licence. Run from `nonocraft_mobile/`:

    python3 audio/generate_audio.py

Writes WAV masters to `audio/build/`, then converts them with ffmpeg (Ogg Vorbis for
Android, `androidApp/src/main/res/raw/`) and afconvert (CAF/IMA4 for effects and AAC
`.m4a` for the loop on iOS, `iosApp/Resources/Audio/`). Needs ffmpeg and macOS.
"""

import math
import os
import random
import struct
import subprocess
import wave

RATE = 44100
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BUILD = os.path.join(ROOT, "audio", "build")
ANDROID_RAW = os.path.join(ROOT, "androidApp", "src", "main", "res", "raw")
IOS_AUDIO = os.path.join(ROOT, "iosApp", "Resources", "Audio")


def silence(seconds):
    return [0.0] * int(seconds * RATE)


def tone(freq, seconds, attack=0.004, decay=8.0, harmonics=((1, 1.0),), freq_end=None, vibrato=0.0):
    """A note with a short attack and an exponential decay; [decay] is per second."""
    n = int(seconds * RATE)
    out = []
    phase = [0.0] * len(harmonics)
    for i in range(n):
        t = i / RATE
        f = freq if freq_end is None else freq + (freq_end - freq) * (i / n)
        if vibrato:
            f *= 1 + vibrato * math.sin(2 * math.pi * 5.5 * t)
        env = min(1.0, t / attack) * math.exp(-decay * t)
        # A short fade-out so no effect ends with a click.
        tail = min(1.0, (n - i) / (0.006 * RATE))
        s = 0.0
        for k, (mult, amp) in enumerate(harmonics):
            phase[k] += 2 * math.pi * f * mult / RATE
            s += amp * math.sin(phase[k])
        out.append(s * env * tail)
    return out


def mix(*parts):
    """Each part is (start_seconds, samples, gain)."""
    length = max(int(start * RATE) + len(samples) for start, samples, _ in parts)
    out = [0.0] * length
    for start, samples, gain in parts:
        offset = int(start * RATE)
        for i, s in enumerate(samples):
            out[offset + i] += s * gain
    return out


def lowpass(samples, cutoff):
    a = 1 - math.exp(-2 * math.pi * cutoff / RATE)
    y = 0.0
    out = []
    for s in samples:
        y += a * (s - y)
        out.append(y)
    return out


def normalize(samples, peak):
    top = max(abs(s) for s in samples) or 1.0
    return [s * peak / top for s in samples]


SOFT = ((1, 1.0), (2, 0.18), (3, 0.06))
BELL = ((1, 1.0), (2.01, 0.35), (3.98, 0.12))


def effects():
    rnd = random.Random(7)
    click = [rnd.uniform(-1, 1) * math.exp(-i / (0.004 * RATE)) for i in range(int(0.03 * RATE))]
    return {
        # Cell fill: a soft pluck.
        "fill": normalize(tone(880, 0.09, decay=38, harmonics=SOFT), 0.55),
        # Cross mark: a muted wooden tick.
        "cross": normalize(mix((0, lowpass(click, 2200), 1.0), (0, tone(520, 0.045, decay=70), 0.6)), 0.45),
        # Mistake: two gentle falling notes, rounded off, never harsh.
        "mistake": normalize(lowpass(mix(
            (0, tone(392, 0.12, decay=16, harmonics=SOFT), 1.0),
            (0.09, tone(294, 0.16, decay=14, harmonics=SOFT), 1.0),
        ), 1800), 0.5),
        # Line complete: a quick rising fifth.
        "line_complete": normalize(mix(
            (0, tone(660, 0.1, decay=22, harmonics=BELL), 1.0),
            (0.06, tone(990, 0.16, decay=18, harmonics=BELL), 0.9),
        ), 0.55),
        # Puzzle complete: a short C major arpeggio with a bell on top.
        "puzzle_complete": normalize(mix(
            (0.00, tone(523.25, 0.3, decay=9, harmonics=BELL), 1.0),
            (0.07, tone(659.25, 0.3, decay=9, harmonics=BELL), 0.9),
            (0.14, tone(783.99, 0.3, decay=9, harmonics=BELL), 0.9),
            (0.21, tone(1046.5, 0.3, decay=7, harmonics=BELL), 0.8),
        ), 0.6),
        # Star earned: a high sparkle.
        "star": normalize(mix(
            (0, tone(1567.98, 0.16, decay=20, harmonics=BELL), 1.0),
            (0.04, tone(2093.0, 0.14, decay=24), 0.5),
        ), 0.45),
        # Hint: a glassy ding with a little shimmer.
        "hint": normalize(tone(1174.66, 0.26, decay=12, harmonics=BELL, vibrato=0.004), 0.45),
        # Button tap: a tiny blip.
        "tap": normalize(tone(1250, 0.03, decay=90), 0.3),
        # Revive: an upward sweep.
        "revive": normalize(lowpass(tone(300, 0.26, attack=0.02, decay=6, harmonics=SOFT, freq_end=900), 3000), 0.5),
        # Chapter unlock: a G major chord that swells and fades.
        "chapter_unlock": normalize(mix(
            (0, tone(392.0, 0.3, attack=0.03, decay=6, harmonics=BELL), 1.0),
            (0.02, tone(493.88, 0.28, attack=0.03, decay=6, harmonics=BELL), 0.8),
            (0.04, tone(587.33, 0.26, attack=0.03, decay=6, harmonics=BELL), 0.8),
            (0.06, tone(783.99, 0.24, attack=0.03, decay=6, harmonics=BELL), 0.6),
        ), 0.55),
    }


def ambient_loop():
    """A calm 64 s pad (Am9 – Fmaj7 – Cmaj7 – G6, twice) with sparse bells; loops seamlessly."""
    rate = 22050
    seconds = 64
    n = seconds * rate
    out = [0.0] * n
    chords = [
        (110.0, [220.0, 261.63, 329.63, 392.0, 493.88]),
        (87.31, [174.61, 220.0, 261.63, 329.63, 440.0]),
        (130.81, [196.0, 246.94, 261.63, 329.63, 392.0]),
        (98.0, [196.0, 246.94, 293.66, 329.63, 392.0]),
    ]
    chord_len = 8.0
    rnd = random.Random(11)
    # Each chord fades in and out over 4 s on either side, written circularly so the end runs into the start.
    for index in range(8):
        bass, notes = chords[index % 4]
        start = index * chord_len
        span = chord_len + 4.0
        voices = [(bass, 0.5)] + [(f * (1 + d), 0.22) for f in notes for d in (-0.0025, 0.0025)]
        phases = [rnd.uniform(0, 2 * math.pi) for _ in voices]
        steps = int(span * rate)
        for i in range(steps):
            t = i / rate
            env = math.sin(math.pi * t / span) ** 2
            s = 0.0
            for k, (f, amp) in enumerate(voices):
                s += amp * math.sin(phases[k] + 2 * math.pi * f * t)
            idx = (int((start - 2.0) * rate) + i) % n
            out[idx] += s * env
    # Soft pentatonic bells, a few per chord.
    scale = [440.0, 523.25, 587.33, 659.25, 783.99, 880.0]
    for beat in range(0, seconds * 2):
        if rnd.random() < 0.28:
            f = rnd.choice(scale)
            start = int(beat * 0.5 * rate)
            length = int(2.5 * rate)
            for i in range(length):
                t = i / rate
                env = min(1.0, t / 0.01) * math.exp(-1.6 * t)
                s = math.sin(2 * math.pi * f * t) + 0.25 * math.sin(2 * math.pi * f * 2.01 * t)
                out[(start + i) % n] += 0.35 * s * env
    # Gentle low-pass, applied circularly (two passes so the start carries the end's state).
    a = 1 - math.exp(-2 * math.pi * 2400 / rate)
    y = 0.0
    for _ in range(2):
        for i in range(n):
            y += a * (out[i] - y)
            out[i] = y
    return normalize(out, 0.5), rate


def write_wav(path, samples, rate=RATE):
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(rate)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, s)) * 32767)) for s in samples))


def run(*args):
    subprocess.run(args, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def main():
    for folder in (BUILD, ANDROID_RAW, IOS_AUDIO):
        os.makedirs(folder, exist_ok=True)
    for name, samples in effects().items():
        wav = os.path.join(BUILD, f"sfx_{name}.wav")
        write_wav(wav, samples)
        run("ffmpeg", "-y", "-i", wav, "-c:a", "vorbis", "-strict", "-2", "-ac", "2", "-q:a", "4",
            os.path.join(ANDROID_RAW, f"sfx_{name}.ogg"))
        run("afconvert", "-f", "caff", "-d", "ima4", wav, os.path.join(IOS_AUDIO, f"sfx_{name}.caf"))
    samples, rate = ambient_loop()
    wav = os.path.join(BUILD, "music_ambient.wav")
    write_wav(wav, samples, rate)
    run("ffmpeg", "-y", "-i", wav, "-c:a", "vorbis", "-strict", "-2", "-ac", "2", "-q:a", "1",
        os.path.join(ANDROID_RAW, "music_ambient.ogg"))
    run("afconvert", "-f", "m4af", "-d", "aac", "-b", "64000", wav, os.path.join(IOS_AUDIO, "music_ambient.m4a"))


if __name__ == "__main__":
    main()
