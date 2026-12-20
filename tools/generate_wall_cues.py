"""Original Wall of Flesh directional cues. Python 3 and ffmpeg with libvorbis.

Use python tools/generate_wall_cues.py to regenerate repository assets, or
python tools/generate_wall_cues.py warning --stdout to emit one Ogg.
No recorded samples or downloaded assets are required.
"""
from argparse import ArgumentParser
from array import array
from math import exp, pi, sin
from pathlib import Path
from random import Random
import subprocess
import sys

RATE = 32000
LENGTH = {"warning": .86, "strike": .34, "finish": .93}
SEED = {"warning": 113, "strike": 127, "finish": 137}


def sweep(t, start, pace, offset=0):
    return sin(2 * pi * (start*t + .5*pace*t*t) + offset)


def sample(cue, t, n, slow):
    if cue == "warning":
        # Two low stone-and-flesh pulses with a rising upper partial.
        def pulse(rel):
            return exp(-rel * 8) * min(1, rel * 64) if rel >= 0 else 0
        beat = pulse(t) + .85 * pulse(t-.28)
        return beat * (.54 * sweep(t, 73, 46) + .19*sweep(t, 144, 55, .35)
                       + .12*sweep(t, 286, 83, .8) + .23*slow)
    if cue == "strike":
        # Brief bright snap followed by a falling, noisy slash.
        return (.48*n*exp(-t*38) + .49*sweep(t, 595, -1270)*exp(-t*11)
                + .24*sweep(t, 245, -395, .4)*exp(-t*9))
    # Less bright than the strike: low resonance falls away without a second attack cue.
    return (.48*sweep(t, 91, -54)*exp(-t*5)
            + .22*sweep(t, 172, -97, .27)*exp(-t*4.6)
            + .27*slow*exp(-t*11))


def pcm(cue):
    rng = Random(SEED[cue])
    count = round(RATE * LENGTH[cue])
    out = array("h")
    slow = 0.0
    for i in range(count):
        t = i / RATE
        noise = rng.uniform(-1, 1)
        slow = .88*slow + .12*noise
        env = min(1.0, t / .009, (count-i-1) / (RATE*.026))
        x = .81 * env * sample(cue, t, noise, slow)
        out.append(round(32767 * max(-.92, min(.92, x))))
    if sys.byteorder != "little":
        out.byteswap()
    return out.tobytes()


def ogg_page_crc(page):
    crc = 0
    for byte in page:
        crc ^= byte << 24
        for _ in range(8):
            crc = ((crc << 1) ^ (0x04C11DB7 if crc & 0x80000000 else 0)) & 0xffffffff
    return crc


def canonical_pages(stream, serial):
    # ffmpeg gives otherwise identical Vorbis payloads random per-stream Ogg serials.
    # Normalize page headers and repair the format's required, non-reflected CRC.
    stream = bytearray(stream)
    i = 0
    while i < len(stream):
        if stream[i:i+4] != b"OggS" or i + 27 > len(stream):
            raise ValueError("Invalid Ogg page")
        segs = stream[i+26]
        end = i+27+segs+sum(stream[i+27:i+27+segs])
        if end > len(stream):
            raise ValueError("Truncated Ogg page")
        stream[i+14:i+18] = serial.to_bytes(4,"little")
        stream[i+22:i+26] = b"\0"*4
        stream[i+22:i+26] = ogg_page_crc(stream[i:end]).to_bytes(4,"little")
        i = end
    return bytes(stream)


def ogg(cue):
    completed = subprocess.run(
        ["ffmpeg", "-hide_banner", "-loglevel", "error", "-fflags", "+bitexact",
         "-f", "s16le", "-ar", str(RATE), "-ac", "1", "-i", "-",
         "-flags:a", "+bitexact", "-map_metadata", "-1",
         "-c:a", "libvorbis", "-q:a", "4", "-f", "ogg", "-"],
        input=pcm(cue), capture_output=True, check=True)
    assert completed.stdout.startswith(b"OggS")
    return canonical_pages(completed.stdout, 0x52425700 + SEED[cue])


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("cue", nargs="?", choices=tuple(LENGTH))
    parser.add_argument("--stdout", action="store_true")
    args = parser.parse_args()
    if args.stdout:
        if args.cue is None:
            parser.error("--stdout requires a single cue")
        sys.stdout.buffer.write(ogg(args.cue))
        return
    dest = Path(__file__).resolve().parents[1] / "src/main/resources/assets/riftstrata/sounds/entity"
    dest.mkdir(parents=True, exist_ok=True)
    for cue in ((args.cue,) if args.cue else LENGTH):
        (dest / ("wall_"+cue+".ogg")).write_bytes(ogg(cue))


if __name__ == "__main__":
    main()
