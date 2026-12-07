import struct
import tempfile
import unittest
import zlib
from pathlib import Path

from verify_client_evidence import SIGNATURE, inspect_png, verify


def chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))


def png(seed=0, width=640, height=480, metadata=b"test"):
    header = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    row = b"\x00" + bytes((seed + x) % 256 for x in range(width * 3))
    return SIGNATURE + chunk(b"IHDR", header) + chunk(b"tEXt", b"Comment\x00" + metadata) + chunk(b"IDAT", zlib.compress(row * height)) + chunk(b"IEND", b"")


class ClientEvidenceTests(unittest.TestCase):
    def test_valid_distinct_images(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "first.png").write_bytes(png())
            (root / "third.png").write_bytes(png(seed=1))
            self.assertEqual(verify(root, ("first.png", "third.png")), (640, 480))

    def test_metadata_cannot_hide_duplicate_scanlines(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "first.png").write_bytes(png(metadata=b"one"))
            (root / "third.png").write_bytes(png(metadata=b"two"))
            with self.assertRaisesRegex(ValueError, "duplicate"):
                verify(root, ("first.png", "third.png"))

    def test_reject_corruption_and_wrong_dimensions(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "frame.png"
            broken = bytearray(png())
            broken[-1] ^= 1
            path.write_bytes(broken)
            with self.assertRaisesRegex(ValueError, "CRC"):
                inspect_png(path)
            path.write_bytes(png(width=320))
            with self.assertRaisesRegex(ValueError, "format"):
                inspect_png(path)

    def test_missing_file(self):
        with tempfile.TemporaryDirectory() as tmp:
            with self.assertRaisesRegex(ValueError, "missing"):
                inspect_png(Path(tmp) / "missing.png")
