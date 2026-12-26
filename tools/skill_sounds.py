"""Generate original mono action cues. Offline authoring only, with NumPy and SoundFile."""
from pathlib import Path

import numpy as np
import soundfile as sf

ROOT = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/g2xmc/sounds'
RATE = 48000


def synth(name, duration, seed):
    rng = np.random.default_rng(seed)
    t = np.arange(round(duration * RATE)) / RATE

    def osc(frequency):
        return np.sin(np.cumsum(frequency + t * 0) * (2 * np.pi / RATE))

    def hiss(cutoff):
        # Band-limited pressure noise. No source recordings.
        white = rng.standard_normal(len(t))
        spectrum = np.fft.rfft(white)
        spectrum *= np.exp(-(np.fft.rfftfreq(len(t), 1 / RATE) / cutoff) ** 2)
        y = np.fft.irfft(spectrum, len(t))
        return y / np.std(y)

    def tail(rate):
        return np.exp(-t * rate)

    if name == 'ultra_burst':
        # Fast shock, pitch-diving pressure wave, and an expanding, glassy wake.
        y = (.72 * hiss(10300) + .33 * hiss(2400)) * tail(47)
        y += 1.32 * osc(52 + 290 * tail(27)) * tail(6)
        y += .49 * hiss(310) * tail(3.8) + .26 * hiss(3000) * tail(5)
        for freq in [509, 811, 1163, 2117, 3149]:
            y += .092 * osc(freq * (1.13 - .65 * tail(6)) + 37 * osc(29)) * tail(3.4)
        y += .13 * hiss(7200) * (1 - tail(9)) * tail(2.7)
        for lag in (.068, .123, .206):
            n = int(RATE * lag)
            y[n:] += .17 * y[:-n].copy()
    elif name in ('slide_release', 'light_pistol_reload'):
        # Dry handling transients only. Play the release separately on confirmed empty reload.
        y = np.zeros(len(t))
        def impact(at, pitch, gain):
            d = np.maximum(0, t - at)
            click = .52 * hiss(10400) + .43 * hiss(2400)
            metal = np.sin(2 * np.pi * (pitch * d + 7 * (1 - np.exp(-74 * d))))
            return gain * (t >= at) * (click * np.exp(-134*d) + metal * .54 * np.exp(-60*d)
                + .26 * np.sin(2*np.pi*pitch*3.08*d) * np.exp(-41*d))
        if name == 'slide_release':
            y += impact(.007, 714, .54) + impact(.051, 422, 1) + impact(.067, 926, .48)
            y += .14 * hiss(5200) * np.exp(-((t - .033) / .017)**2)
        else:
            y += impact(.059, 510, .55) + impact(.118, 700, .67) + impact(.201, 282, .55)
            y += .109 * hiss(2800) * np.exp(-((t - .182)/.08)**2)
            y += .17 * hiss(2700) * np.exp(-((t - .714)/.086)**2)
            y += impact(.765, 268, .86) + impact(.796, 500, 1.) + impact(.848, 735, .32)
    elif name == 'laser_charge':
        y = .28 * hiss(2400) + .6 * osc(95 + 3100 * t * t)
        y += .38 * osc(248 + 4600 * t * t + 65 * osc(43))
        y *= np.minimum(1, .14 + 2.1 * t) * (.74 + .26 * osc(13 + t * 30))
    elif name == 'laser_fire':
        y = .45 * hiss(1200) + .17 * hiss(8100) + .46 * osc(71 + 105 * tail(19))
        y += .4 * osc(185 + 77 * osc(37) + 58 * hiss(22))
        y += .19 * osc(750 + 230 * tail(12) + 64 * osc(51))
        y *= (.88 + .12 * osc(31)) * (.57 + .56 * tail(14))
    else:
        y = osc(81 + 1220 * tail(32)) * tail(10)
        y += (.33 * hiss(7100) + .43 * hiss(420)) * tail(8)
        y += .21 * osc(1720 * tail(9) + 145 * osc(37)) * tail(10)

    y = np.tanh(y) * np.minimum(1, t / .003) * np.minimum(1, (duration - t) / .059)
    sf.write(ROOT / (name + '.ogg'), y * (.78 / np.max(np.abs(y))), RATE, subtype='VORBIS')


if __name__ == '__main__':
    synth('ultra_burst', 1.34, 2133)
    synth('laser_charge', .50, 301)
    synth('laser_fire', .46, 302)
    synth('exo_fire', .39, 303)
    synth('light_pistol_reload', 1.02, 304)
    synth('slide_release', .235, 305)
