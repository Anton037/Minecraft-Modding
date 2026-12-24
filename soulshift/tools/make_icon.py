"""Draws the mod icon: a face that is half human, half soul. Run: python3 tools/make_icon.py"""
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/soulshift/icon.png"
PALETTE = {
    ".": (9, 18, 28), ",": (14, 30, 43), "o": (20, 48, 62),
    # human
    "h": (62, 38, 24), "H": (86, 54, 33), "s": (198, 144, 108), "S": (222, 170, 132), "d": (160, 108, 80),
    "w": (240, 240, 240), "b": (58, 82, 160), "m": (134, 78, 62),
    # soul
    "1": (12, 74, 86), "2": (24, 128, 138), "3": (52, 190, 190), "4": (95, 245, 232), "5": (206, 255, 250), "k": (5, 20, 30),
}
ART = """
................................
....................4...........
...............4...43...........
..........,,,,,4,.434..4........
........,,,,,,,43,443.43........
.......,,,,,,,,443443344..4.....
......,,,hhhhhh3444443443.43....
.....,,hhHhHhhh34454444434433...
....,,hhHHHHHhh344554444444443..
....,,hHHHHHHhh2344554444444432.
...,,,hHHhHHHhh23444444444444322
...,,,hHhhhHhhh2333444444443332.
...,,,hhSSSSSSs23333333333333321
...,,,hSSSSSSSs2333333333333322.
...,,,hSSSSSSSs233kkkk333kk3322.
...,,,hSSSSSSSs23kkkkk33kkkk321.
...,,,sSwwbbSSs23kk55k33k55k321.
...,,,sSwwbbSSs23kk55k33k55k321.
...,,,sSSSSSSSs23kkkkk33kkkk321.
...,,,sSSSSSSds233kkk3333kk3321.
...,,,dSSSSSdds23333332333333211
...,,,dSSSSSSSs2333333k3333332..
....,,dSSSmmmms23k33k33k33k321..
....,,ddSSSmmms233kkkkkkkk3321..
.....,,dsSSSSSs2333k33k33k321...
.....,,ddsssSSs23333333333221...
......,,dddssss2233333333221....
.......,,,ddddd122222222211.....
........,,,,,,,o1112221111......
.........,,,,,,,oo1111oo........
............,,,,ooooo...........
................................
""".split()

rows = [row.ljust(32, ".")[:32] for row in ART]
image = Image.new("RGB", (32, 32))
for y, row in enumerate(rows):
    for x, c in enumerate(row):
        image.putpixel((x, y), PALETTE[c])
image.resize((256, 256), Image.NEAREST).save(OUT, optimize=True)
print(OUT, len(rows))
