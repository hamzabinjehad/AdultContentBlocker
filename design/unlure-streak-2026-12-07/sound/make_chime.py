"""Makes streak_chime.wav: a soft rising whoosh then a bright two-note chime (G5, D6), as in the mockup.
Run: python3 make_chime.py  -> streak_chime.wav (44.1 kHz mono 16-bit). Our own sound, no samples."""
import math, random, struct, wave
SR = 44100; N = int(SR * 1.15); random.seed(7)
out = [0.0] * N
# whoosh: noise through a resonant band-pass sweeping 400 -> 2400 Hz over 0.4 s
y1 = y2 = 0.0
for i in range(int(SR * 0.5)):
    t = i / SR
    f = 400 * (2400 / 400) ** min(t / 0.4, 1)
    r = 0.97; w = 2 * math.pi * f / SR
    a1, a2 = -2 * r * math.cos(w), r * r
    x = random.uniform(-1, 1)
    y = (1 - r) * x - a1 * y1 - a2 * y2
    y2, y1 = y1, y
    env = (0.35 * (t / 0.15)) if t < 0.15 else 0.35 * math.exp(-(t - 0.15) * 14)
    out[i] += y * env * 6
# chime: triangle tones with a soft second harmonic, fast attack, exponential tail
def tri(p): return 2 / math.pi * math.asin(math.sin(p))
for f, at in ((784, 0.42), (1175, 0.56)):
    s = int(at * SR)
    for k in range(int(0.65 * SR)):
        t = k / SR
        env = (t / 0.02) if t < 0.02 else math.exp(-(t - 0.02) * 7.5)
        v = 0.25 * env * (tri(2 * math.pi * f * t) + 0.25 * math.sin(4 * math.pi * f * t))
        if s + k < N: out[s + k] += v
peak = max(abs(v) for v in out) or 1
fade = int(0.03 * SR)
with wave.open("streak_chime.wav", "wb") as w:
    w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
    w.writeframes(b"".join(struct.pack("<h", int(32767 * 0.8 * v / peak * (min(1, (N - i) / fade)))) for i, v in enumerate(out)))
