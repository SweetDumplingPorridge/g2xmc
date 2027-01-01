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

    if name == 'laser_charge':
        y = .28 * hiss(2400) + .6 * osc(95 + 3100 * t * t)
        y += .38 * osc(248 + 4600 * t * t + 65 * osc(43))
        y *= np.minimum(1, .14 + 2.1 * t) * (.74 + .26 * osc(13 + t * 30))
    else:
        y = osc(81 + 1220 * tail(32)) * tail(10)
        y += (.33 * hiss(7100) + .43 * hiss(420)) * tail(8)
        y += .21 * osc(1720 * tail(9) + 145 * osc(37)) * tail(10)

    y = np.tanh(y) * np.minimum(1, t / .003) * np.minimum(1, (duration - t) / .059)
    sf.write(ROOT / (name + '.ogg'), y * (.78 / np.max(np.abs(y))), RATE, subtype='VORBIS')


if __name__ == '__main__':
    # Keep the supplied ultra_charge, ultra_burst and sustained laser_fire samples.
    synth('laser_charge', .50, 301)
    synth('exo_fire', .39, 303)
