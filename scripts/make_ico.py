#!/usr/bin/env python3
"""Makes the Windows icon of the installer, src/main/izpack/mystic-crypt-ui.ico, from the application's PNG images.

A shortcut on Windows shows the icon the installer names with iconFile; IzPack hands that path to the shell
as it is (Win_Shortcut.setIconLocation), so it has to be an .ico, and the PNG images of the application are
no use there. The repository has no ICO writer anywhere in the family, so this script writes the container
and puts the committed PNG bytes into it unchanged: one entry for each of the 16, 32, 48 and 256 px images.

The layout is the one Microsoft describes for icon files: an ICONDIR (reserved 0, type 1, image count), one
16 byte ICONDIRENTRY for each image (width and height in pixels, 0 standing for 256; colour count 0; reserved
0; planes 1; bits per pixel 32; size of the image data; its offset in the file), then the image data. An
entry may hold a PNG instead of a bitmap since Windows Vista; the PNG must be 32 bit with an alpha channel
and has no bitmap header and no mask of its own ("The evolution of the ICO file format, part 4: PNG images",
Raymond Chen, The Old New Thing, 2010-10-22, and "Icons" in the MSDN library for the two structures).

Usage: python3 scripts/make_ico.py          writes the .ico
       python3 scripts/make_ico.py --check  exits 1 when the committed .ico is not what the PNG images make

The result is the same on every machine, since nothing in it depends on the time or on the system.
"""

import struct
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
IMAGES = ROOT / "src" / "main" / "resources" / "img" / "app-icon"
SOURCES = [IMAGES / f"mystic-crypt-ui-{size}.png" for size in (16, 32, 48, 256)]
TARGET = ROOT / "src" / "main" / "izpack" / "mystic-crypt-ui.ico"

PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"
HEADER_LENGTH = 6
ENTRY_LENGTH = 16
RGBA = 6
EIGHT_BITS = 8


def png_size(image):
    """The side of a square PNG image of 8 bit RGBA, which is what an ICO entry in PNG form must be"""
    if not image.startswith(PNG_SIGNATURE) or image[12:16] != b"IHDR" or len(image) < 33:
        raise ValueError("an icon image is a PNG file")
    width, height, bit_depth, color_type = struct.unpack(">IIBB", image[16:26])
    if width != height:
        raise ValueError(f"an icon image is square, this one is {width} x {height}")
    if not 1 <= width <= 256:
        raise ValueError(f"an icon image is at most 256 px, this one is {width}")
    if (bit_depth, color_type) != (EIGHT_BITS, RGBA):
        raise ValueError("an icon image in PNG form is 32 bit with an alpha channel (8 bit RGBA)")
    return width


def build_ico(images):
    """The bytes of an .ico that holds the given PNG images, in the order given"""
    if not images:
        raise ValueError("an icon holds at least one image")
    directory = struct.pack("<HHH", 0, 1, len(images))
    offset = HEADER_LENGTH + ENTRY_LENGTH * len(images)
    for image in images:
        side = png_size(image) % 256
        directory += struct.pack("<BBBBHHII", side, side, 0, 0, 1, 32, len(image), offset)
        offset += len(image)
    return directory + b"".join(images)


def main(arguments):
    made = build_ico([path.read_bytes() for path in SOURCES])
    if arguments == ["--check"]:
        if TARGET.is_file() and TARGET.read_bytes() == made:
            print(f"{TARGET.relative_to(ROOT)}: {len(SOURCES)} images, {len(made)} bytes, as the PNG images make it")
            return 0
        print(f"{TARGET.relative_to(ROOT)} is not what the PNG images make: run python3 scripts/make_ico.py", file=sys.stderr)
        return 1
    if arguments:
        print(__doc__, file=sys.stderr)
        return 2
    TARGET.write_bytes(made)
    print(f"wrote {TARGET.relative_to(ROOT)}: {len(SOURCES)} images, {len(made)} bytes")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
