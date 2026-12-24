#!/usr/bin/env python3
"""Tests for make_ico.py, which makes the Windows icon of the installer from the application's PNG images.

IzPack passes the icon of a Windows shortcut to the shell as it is, so it has to be an .ico; the repository
had none. The .ico is not drawn by hand: make_ico.py packs the committed PNGs into it, and the last test
here fails when the committed file is not what the script makes of them, so the two cannot drift.

The format is the one of Microsoft's description of the ICO structures (ICONDIR, ICONDIRENTRY) with the
image data of an entry in PNG form, which Windows reads since Vista ("The evolution of the ICO file format,
part 4: PNG images", Raymond Chen, The Old New Thing, 2010-10-22).

Run: python3 scripts/make_ico_test.py
"""

import struct
import subprocess
import sys
import unittest
import zlib
from pathlib import Path

import make_ico

ROOT = Path(__file__).resolve().parent.parent
SCRIPT = ROOT / "scripts" / "make_ico.py"
PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"


def png(width, height, color_type=6, bit_depth=8):
    """A PNG of one colour, as small as the format allows, with the given header values"""

    def chunk(kind, body):
        return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body))

    header = struct.pack(">IIBBBBB", width, height, bit_depth, color_type, 0, 0, 0)
    row = b"\x00" + b"\x10\x20\x30\x40" * width
    return PNG_SIGNATURE + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(row * height)) + chunk(b"IEND", b"")


class BuildIcoTest(unittest.TestCase):
    def test_header_and_directory_entries_describe_every_image(self):
        images = [png(16, 16), png(32, 32), png(256, 256)]

        ico = make_ico.build_ico(images)

        reserved, kind, count = struct.unpack_from("<HHH", ico, 0)
        self.assertEqual((0, 1, 3), (reserved, kind, count), "ICONDIR: reserved 0, type 1 for icons, three images")
        offset = 6 + 16 * 3
        for index, (size, image) in enumerate(zip((16, 32, 0), images)):
            width, height, colors, reserved, planes, bits, length, position = struct.unpack_from(
                "<BBBBHHII", ico, 6 + 16 * index
            )
            self.assertEqual((size, size), (width, height), "a width of 0 stands for 256")
            self.assertEqual((0, 0, 1, 32), (colors, reserved, planes, bits))
            self.assertEqual(len(image), length)
            self.assertEqual(offset, position, "the images follow the directory one after another")
            self.assertEqual(image, ico[position : position + length], "the entry holds the PNG bytes as they are")
            offset += length
        self.assertEqual(offset, len(ico), "nothing follows the last image")

    def test_a_png_that_is_not_32_bit_with_alpha_is_refused(self):
        for color_type in (0, 2, 3):
            with self.subTest(color_type=color_type):
                with self.assertRaises(ValueError):
                    make_ico.build_ico([png(16, 16, color_type=color_type)])

    def test_a_png_wider_than_256_is_refused(self):
        with self.assertRaises(ValueError):
            make_ico.build_ico([png(257, 257)])

    def test_a_non_square_png_is_refused(self):
        with self.assertRaises(ValueError):
            make_ico.build_ico([png(16, 32)])

    def test_bytes_that_are_no_png_are_refused(self):
        with self.assertRaises(ValueError):
            make_ico.build_ico([b"not a png at all, just text"])

    def test_no_image_is_refused(self):
        with self.assertRaises(ValueError):
            make_ico.build_ico([])


class CommittedIconTest(unittest.TestCase):
    def test_the_application_images_are_the_four_sizes_with_alpha(self):
        names = [path.name for path in make_ico.SOURCES]
        self.assertEqual(
            ["mystic-crypt-ui-16.png", "mystic-crypt-ui-32.png", "mystic-crypt-ui-48.png", "mystic-crypt-ui-256.png"],
            names,
        )
        for path in make_ico.SOURCES:
            self.assertTrue(path.is_file(), f"{path} is committed")

    def test_the_committed_icon_is_what_the_script_makes_of_the_png_images(self):
        self.assertTrue(make_ico.TARGET.is_file(), f"{make_ico.TARGET} is committed: run python3 scripts/make_ico.py")

        made = make_ico.build_ico([path.read_bytes() for path in make_ico.SOURCES])

        self.assertEqual(
            made,
            make_ico.TARGET.read_bytes(),
            "the committed .ico differs from the PNG images: run python3 scripts/make_ico.py and commit the result",
        )

    def test_check_mode_exits_zero_when_the_icon_is_current(self):
        result = subprocess.run(
            [sys.executable, "-I", str(SCRIPT), "--check"], capture_output=True, text=True, cwd=ROOT
        )

        self.assertEqual(0, result.returncode, result.stdout + result.stderr)


if __name__ == "__main__":
    unittest.main()
