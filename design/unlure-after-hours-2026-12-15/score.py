"""After Hours. Original 10-bar score for Unlure at 100 BPM, including foley.

Run with Python, NumPy and SciPy, or use uv run --with numpy --with scipy score.py.
All voices, percussion and room responses are synthesized here from scratch.
"""
from pathlib import Path
import numpy as np
from scipy import signal, ndimage
from scipy.io.wavfile import write

RATE = 48000
N = RATE * 24
TAU = np.pi * 2
rng = np.random.default_rng(1284)


def time(duration):
    return np.arange(round(duration * RATE)) / RATE


def env(t, attack=.005, release=.05):
    edge = np.minimum(t / attack, (t[-1] - t) / release)
    return np.sin(np.minimum(1, edge) * np.pi * .5) ** 2


def band(a, lo, hi):
    return signal.sosfilt(signal.butter(2, (lo, hi), btype="bandpass",
                                       fs=RATE, output="sos"), a, axis=0)


def air(t, lo, hi):
    n = band(rng.standard_normal(len(t)), lo, hi)
    return n / np.std(n)


def pitch(note):
    return 440 * 2 ** ((note - 69) / 12)


def stereo():
    return np.zeros((N, 2))


def play(bus, at, sound, pan=0):
    offset = round(at * RATE)
    n = min(len(sound), N - offset)
    bus[offset:offset+n] += sound[:n, None] * np.sqrt([.5-.5*pan, .5+.5*pan])


drums, impacts, bass, keys, pads, motif, nature = [stereo() for _ in range(7)]
pump = np.ones(N)


def kick(at, strength=1):
    t = time(.54)
    # Pitch fall integrated from 280 Hz to a low G.
    p = TAU * (49*t + .87*(1-np.exp(-58*t)) + .72*(1-np.exp(-250*t)))
    hit = np.tanh(1.7*np.sin(p) + .24*np.sin(2*p)) * np.exp(-10*t)
    head = (.15*air(t, 900, 5200) + .24*np.sin(4*p)) * np.exp(-260*t)
    play(drums, at, .58*strength*(hit+head)*env(t, .0007))
    start = round(at*RATE)
    pump[start:start+len(t)] *= 1 - .5*strength*env(t, .002)*np.exp(-13*t)


def snap(at, v=1):
    t = time(.22)
    noise = air(t, 850, 8800)
    clap = 0
    for onset, decay in [(0, 360), (.009, 280), (.014, 140), (.022, 35)]:
        u = np.maximum(0, t-onset)
        clap += np.minimum(1, u*1800)*np.exp(-u*decay)
    stick = np.sin(TAU*(355*t + .45*(1-np.exp(-89*t))))*np.exp(-43*t)
    play(drums, at, v*(.14*clap*noise + .22*stick)*env(t, .0003), -.06)
    play(drums, at+.019, v*.075*air(t, 1900, 6900)*env(t, .001)*np.exp(-34*t), .46)


def shake(at, v, pan, length=.05):
    t = time(length)
    mix = air(t, 7200, 15600) + .38*air(t, 3600, 5500)
    play(drums, at, v*mix*np.exp(-3.2*t/length)*env(t, .003, .018), pan)


def tick(at, freq, gain, pan):
    t = time(.09)
    p = TAU*freq*t
    click = sum(np.sin(q*p)*v*np.exp(-u*t)
                for q,v,u in [(1,.58,111), (1.83,.34,90), (3.16,.22,148)])
    click += air(t, 740, 6700)*.62*np.exp(-296*t)
    play(impacts, at, gain*click*env(t,.0003,.012), pan)


def swipe(at, duration, volume, direction):
    t = time(duration)
    body = air(t, 140, 950) + .38*air(t, 840, 5400)*t/duration
    play(impacts, at, volume*body*env(t, duration*.53, duration*.47), direction)


def low(at, note, duration, v=.32):
    t = time(duration)
    p = TAU*pitch(note)*(t + .0007*(1-np.exp(-72*t)))
    body = np.sin(p)+.36*np.sin(2*p+.28)+.17*np.sin(3*p)*np.exp(-2*t)
    body += .18*np.sin(4*p+.8)*np.exp(-17*t)
    play(bass, at, v*np.tanh(body*1.35)*env(t, .018, .095)*np.exp(-t*.55))


def soft(at, note, v, duration, pan=0, reverse=False):
    """Felt instrument, with a damped hammer and two slightly detuned strings."""
    t = time(duration)
    p = TAU*pitch(note)*t
    body = np.zeros_like(t)
    for k, a in enumerate([1, .53, .24, .085, .06, .038], 1):
        ph = k*p*(1 + .00004*k*k)
        decay = (1.15+.37*k)*2**((note-65)/30)
        body += a*(.62*np.sin(ph)+.38*np.sin(ph*1.0018))*np.exp(-t*decay)
    body += .12*air(t, 240, 2600)*np.exp(-t*80)
    body *= env(t, .005, min(duration*.4, .25))
    play(keys, at, v*(body[::-1] if reverse else body), pan)


def glass(at, note, v, duration=1.75, pan=0):
    """Rounded FM pluck with a small, harder inharmonic bell riding the attack."""
    t = time(duration)
    p = TAU*pitch(note)*t + .025*np.sin(TAU*4.68*t)
    decay = 2.45 if duration < 2 else 1.15
    body = np.sin(p + .57*np.sin(2.001*p)*np.exp(-16*t))
    body += .42*np.sin(2*p+.12)*np.exp(-2.6*t)
    body += .19*np.sin(p*3.982)*np.exp(-9*t)
    body += .085*np.sin(p*6.112)*np.exp(-20*t)
    body += .04*air(t, 1100, 6500)*np.exp(-92*t)
    play(motif, at, v*body*np.exp(-decay*t)*env(t,.004,.15), pan)
    soft(at+.005, note-12, v*.64, duration, -pan*.7)


def swell(at, notes, duration, volume=.04):
    """Wide, slow chorus. Retain a centred partial so it folds down to mono."""
    t = time(duration)
    for j, n in enumerate(notes):
        for cents, pan, gain in [(-6,-.84,.77), (5,.84,.77), (0,.12*(-1)**j,1)]:
            p = TAU*pitch(n+cents/100)*t+rng.uniform(0,TAU)
            p += .19*np.sin(TAU*rng.uniform(.35, .76)*t)
            chord = np.sin(p)+.32*np.sin(p*2)+.18*np.sin(p*3)+.065*np.sin(p*5)
            play(pads,at,volume*gain*chord*env(t, duration*.23, duration*.43),pan)


# Midnight. The winding clock and four scrolled gestures lead up to a lock.
swell(0, [47,54,61,62,69], 3.78, .034)
for at, note in [(0,35), (1.2,35), (2.4,35), (3,35)]:
    low(at, note, .49, .245)
    kick(at, .56)
for j, n in enumerate([71,66,73,71,66,73,71,66,73,71,73,78]):
    soft(j*.30+.011, n, .081 if j%3 == 0 else .046, .47, (-1)**j*.32)
for j in range(17):
    a = 1 - j/17
    tick(.024+3.516*(1-a**2.48), 1045+(j%2)*318+11*j, .20-.003*j, .27*(-1)**j)
for onset, length, pan in [(.37,.28,.35), (1.13,.33,-.36), (1.91,.25,.4), (2.56,.21,-.4)]:
    swipe(onset, length, .044, pan)
swipe(2.84,.82,.057,.14)
for n in [54,59,61,66]:
    soft(2.78,n,.063,.815,rng.uniform(-.45,.45),True)
tick(3.60, 610, .33, -.08)
tick(3.642, 357, .32, .03)
tick(3.655, 2460, .14, .12)
kick(3.605,.59)
for n in [55,62,66,69]:
    soft(4.32,n,.049,.485,rng.uniform(-.55,.55),True)
swipe(4.31,.53,.041,.14)

# Four-bar groove then two lighter forest bars. Sixteenths are slightly swung.
changes = [
    (31,[55,59,62,66,69]),   # Gmaj9
    (35,[54,57,62,66,71]),   # Bm7
    (30,[54,57,62,64,69]),   # Dadd9/F#
    (33,[52,57,61,66,71]),   # A6/9
    (31,[55,59,62,66,69]),
    (33,[52,57,62,64,71]),   # Asus4 add9
]
for i,(root, chord) in enumerate(changes):
    at = 4.8 + i*2.4
    swell(at-.175, chord, 3.22, .029 if i<4 else .039)
    for j,n in enumerate(chord):
        soft(at+j*.010, n, .105-j*.007, 2.25, (j-2)*.24)
        if i not in (2,5):
            soft(at+1.052+j*.008,n,.048,1.05,(2-j)*.24)
    if i < 4:
        low(at, root, .835)
        low(at+.91, root+12, .28, .22)
        low(at+1.212, root, .492)
        low(at+1.81, root, .35, .245)
    else:
        low(at,root,1.54,.32)
        low(at+1.5,root+12,.58,.21)
    kick(at)
    if i != 5:
        kick(at+1.20,.85 if i < 4 else .59)
    if i in (0,1,3):
        kick(at+.91,.57)
    for tap in [.61,1.81]:
        if i not in (2,5) or tap > 1:
            snap(at+tap, .9 if i < 4 else .58)
    for j in range(1,16):
        if j%4 == 2:
            shake(at+j*.15+.008,.060 if i<4 else .038,.20*(-1)**(j//4),.142)
        elif j%2 and (j+i)%3:
            shake(at+j*.15+.017,.022 if i<4 else .015,-.52*(-1)**(j//2),.050)

# The rising fourth and third recur on the logo.
for start, line in [
    (4.8, [(0,69,1),(.45,74,.86),(.90,78,.92),(1.65,76,.75),(2.10,74,.51)]),
    (7.2, [(0,71,.95),(.45,66,.64),(.90,69,.79),(1.50,74,.69),(1.80,71,.56)]),
    (9.6, [(0,69,.96),(.45,74,.85),(.90,76,.93),(1.8,74,.60)]),
    (12., [(0,73,.92),(.45,71,.67),(.90,69,.85),(1.50,64,.55),(2.1,69,.61)])
]:
    for j,(offset,n,v) in enumerate(line):
        glass(start+offset,n,.191*v,1.52, .13*(-1)**j)
for hit in [4.8,9.6,14.4,19.2]:
    swipe(hit,.60,.024,-.36)
    shake(hit,.064,.38,.72)
for hit in [9.6,14.4,19.2]:
    swipe(hit-.50,.57,.035,.23)

# A bright harp run, feathered leaves and distant two-syllable birds.
for j,n in enumerate([67,71,74,78,81,78,74,71, 69,74,76,81,83,81,76,74]):
    glass(14.4+j*.30,n, .138 if j%4 == 0 else .092,1.65,.45*np.sin(j*.83))
    if j in (3,4,10,11,12):
        glass(14.4+j*.30+.162,n-12,.057,1.1,-.38)
for side in [-.84,.84]:
    t = time(7.5)
    leaves = .006*air(t,350,2400) + .004*air(t,3400,7000)
    play(nature,13.7,leaves*env(t,1.1,2.4)*(1+.24*np.sin(4*t+side)),side)
for at,pan,f in [(14.97,-.62,2050), (16.15,.59,2400), (17.59,-.34,1630)]:
    for d, length, offset in [(0,.143,1),(.183,.092,1.18)]:
        t = time(length)
        freq = f*offset*(1+.31*np.sin(3.5*t/length)+.016*np.sin(132*t))
        play(nature,at+d,.016*np.sin(TAU*np.cumsum(freq)/RATE)*env(t,.03,.066),pan)

# Logo cadence. Let the D and the room ring out together.
kick(19.2,1.04)
low(19.2,38,2.34,.31)
swell(19.025,[50,57,62,66,69],4.37,.035)
for j, note in enumerate([50,57,62,66,69]):
    soft(19.2+j*.009,note,.093,3.8,(j-2)*.21)
for at, note, v in [(19.2,69,.174),(19.65,74,.164),(20.1,78,.157)]:
    glass(at,note,v,3.64)
    glass(at+.018,note+12,.044,2.25,.25)
soft(20.1,50,.137,3.84)

# Early reflections, stereo dotted-eighth echoes, and a diffuse, dark room.
def room(source, length, decay, lowcut, highcut):
    t = time(length)
    result = stereo()
    for c in range(2):
        ir = air(t, lowcut, highcut)*np.exp(-decay*t)*env(t,.029,.10)
        ir[:845] = 0
        ir /= np.linalg.norm(ir)
        result[:,c] = signal.oaconvolve(source[:,c],ir)[:N]
    return result


for j,gain in enumerate([.17,.085,.045],1):
    offset = round(.45*j*RATE)
    keys[offset:] += gain*band(motif[:-offset,::-1],400,4800)
space = room(.18*keys+.28*motif+.21*pads+.38*nature,3.10,2.6,340,5400)
near = room(.12*drums+.20*impacts+.08*keys,.37,23,750,6500)
music = .93*bass+.86*keys+.82*pads+motif+space
mix = music*pump[:,None] + nature + drums + impacts + near

# Linked lookahead across both channels to keep transients and stereo positioning.
mix = signal.sosfilt(signal.butter(2,29,fs=RATE,btype='highpass',output='sos'),mix,axis=0)
mix *= env(time(24),.002,1.45)[:,None]
mix += .22 * band(mix,1050,3900)
mix = np.tanh(1.48*mix)
peak = ndimage.maximum_filter1d(np.max(np.abs(mix),axis=1), 1393)
gain = ndimage.uniform_filter1d(np.minimum(1,.803/np.maximum(peak,1e-8)),863)
mix *= gain[:,None]
out = Path('/tmp/unlure-after-hours/score.wav')
out.parent.mkdir(exist_ok=True,parents=True)
write(out,RATE,np.rint(mix*32767).astype('<i2'))
print(out)
