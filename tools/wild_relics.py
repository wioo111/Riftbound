"""Original inventory sprites for #256. Requires Python only; emits deterministic PNG/model JSON."""
from pathlib import Path
import argparse
import json
import struct
import zlib

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/riftstrata"
L = (27, 23, 33, 255)
T = (0, 0, 0, 0)
PALETTES = {
    'flesh': ((113, 49, 69), (168, 79, 86), (226, 133, 111), (255, 202, 163)),
    'bone': ((96, 75, 66), (152, 125, 102), (205, 176, 134), (243, 221, 170)),
    'brass': ((96, 55, 31), (158, 91, 50), (204, 145, 68), (248, 203, 104)),
    'ice': ((42, 60, 95), (58, 111, 142), (85, 157, 169), (188, 224, 211)),
    'iron': ((56, 66, 69), (99, 120, 116), (158, 172, 150), (208, 215, 185)),
    'star': ((68, 48, 97), (111, 70, 147), (180, 114, 181), (246, 206, 226)),
}

# Individually authored silhouettes; rows are centered on a transparent 16×16 grid.
ART = {
  'blind_eye': ('flesh', [
    '   #####   ', ' ##44321## ', '#434331211#', '#33#####12#', '#2#45#1#11#',
    '#32#5#1221#', ' #22###22# ', '  ##212##  ', '    ###    ',
  ]),
  'ash_pocket_watch': ('brass', [
    '        ## ', '       #43#', '      #3#  ', '   #####   ', '  #44321#  ',
    ' #4323321# ', ' #3235231# ', ' #3212211# ', '  #32211#  ', '   #####   ',
  ]),
  'hunter_finger': ('bone', [
    '       ### ', '      #432#', '     #4322#', '    #3421# ', '   #3321#  ',
    '  #3231#   ', ' #4321#    ', ' #321#     ', '  ###      ',
  ]),
  'silent_copper_bell': ('brass', [
    '    ###    ', '   #435#   ', '   #####   ', '  #44321#  ', '  #43221#  ',
    '  #43121#  ', ' #4322221# ', '#433222111#', ' ######### ', '    #2#    ', '     #     ',
  ]),
  'drowned_heart': ('flesh', [
    '   ## ##   ', '  #42#3#   ', ' ##33222## ', '#433333221#', '#332223111#',
    ' #3433321# ', '  #33321#  ', '   #221#   ', '    #1#    ', '     #     ',
  ]),
  'rift_featherbone': ('ice', [
    '         ##', '       ##42', '      #443#', '    ##443# ', '   #433#   ',
    '  #4322#   ', ' #3331#    ', ' #421#     ', '#32##      ', '#1#        ',
  ]),
  'blood_rosary': ('flesh', [
    '  ##   ##  ', ' #34# #43# ', ' #21# #12# ', '  ##   ##  ', ' #43# #34# ',
    ' #21# #12# ', '  ##   ##  ', '   #3#3#   ', '    #2#    ', '    #5#    ', '     #     ',
  ]),
  'old_king_seal': ('brass', [
    '   # # #   ', '  #3#3#3#  ', '  #32231#  ', ' ##43331## ', '#432222211#',
    '#431353211#', '#431222111#', ' #4323211# ', '  #######  ',
  ]),
  'miners_lamp': ('brass', [
    '    ###    ', '   #4 #    ', '    #      ', '   #####   ', '  #43221#  ',
    '  #3#5#1#  ', '  #3#5#1#  ', '  #3#4#1#  ', '  #33221#  ', ' #4312211# ', '  #######  ',
  ]),
  'star_fragment': ('star', [
    '      #    ', '     #4#   ', ' #  #54#   ', '#3##543#  #', '#443452# #2',
    ' #3333###1#', '  #4533221#', '  #43211## ', ' #321###   ', ' #1##      ', '  #        ',
  ]),
  'iron_coffin_nail': ('iron', [
    '       ##  ', '      #43# ', '     #4433#', '    #3221# ', '    #321#  ',
    '   #321#   ', '  #321#    ', ' #321#     ', ' #21#      ', '  ##       ',
  ]),
  'hollow_mask': ('bone', [
    '  ##   ##  ', ' #43###34# ', '#443333321#', '#4##33##31#', '#3##32##21#',
    '#333223211#', ' #3321221# ', '  #32121#  ', '   #211#   ', '    ###    ',
  ]),
}

def png_chunk(name, data):
    return struct.pack(">I", len(data)) + name + data + struct.pack(">I", zlib.crc32(name + data))

def sprite(identifier, palette_name, rows):
    palette = {'#': L, ' ': T, '5': (250, 231, 151, 255)}
    palette.update({str(n): (*color, 255) for n, color in enumerate(PALETTES[palette_name], 1)})
    rgba = [[T] * 16 for _ in range(16)]
    y0 = (16 - len(rows)) // 2
    for y, row in enumerate(rows, y0):
        for x, token in enumerate(row, (16 - len(row)) // 2):
            rgba[y][x] = palette[token]
    # Aqua drops on the drowned heart are original accents rather than a reused texture.
    if identifier == "drowned_heart":
        for x, y, rgba_color in ((2, 4, (103, 197, 191, 255)), (13, 7, (87, 158, 168, 255)),
                                 (12, 8, (42, 71, 86, 255)), (3, 5, (42, 71, 86, 255))):
            rgba[y][x] = rgba_color
    scanlines = b"".join(b"\0" + bytes(channel for color in row for channel in color) for row in rgba)
    return (b"\x89PNG\r\n\x1a\n" + png_chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0))
            + png_chunk(b"IDAT", zlib.compress(scanlines, 9)) + png_chunk(b"IEND", b""))

def outputs():
    for identifier, (palette, rows) in ART.items():
        yield ASSETS / f"textures/item/{identifier}.png", sprite(identifier, palette, rows)
        model = dict(parent="minecraft:item/generated", textures=dict(layer0=f"riftstrata:item/{identifier}"))
        yield ASSETS / f"models/item/{identifier}.json", (json.dumps(model, indent=2) + "\n").encode()

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true", help="Fail without writing if a tracked output is stale.")
    args = parser.parse_args()
    for path, data in outputs():
        if args.check:
            if not path.is_file() or path.read_bytes() != data:
                raise SystemExit(f"stale artifact: {path.relative_to(ROOT)}")
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data)

if __name__ == "__main__":
    main()
