#!/usr/bin/env python3
"""Validate fresh client screenshot evidence without publishing the images.

Checks PNG structure, CRCs, dimensions, bounded decoded scanlines and duplicate
pixel payloads. This is evidence integrity, not an artistic review or UI click test.
"""
import argparse
import hashlib
import struct
import sys
import zlib
from pathlib import Path

SCREENS = ("mara", "nela", "taro", "ivo", "vera", "supplies", "directory",
           "careers", "clinic", "rpg", "clinical-team", "salvage", "chemical",
           "profession-tree")
FILES = ("nd-tacz-stock-first.png", "nd-tacz-stock-third.png") + tuple(
    f"nd-ui-{screen}.png" for screen in SCREENS)
SIGNATURE = b"\x89PNG\r\n\x1a\n"
MAX_FILE = 32 * 1024 * 1024


def inspect_png(path):
    if not path.is_file() or not 1024 < path.stat().st_size <= MAX_FILE:
        raise ValueError(f"{path.name}: missing or invalid file size")
    data = path.read_bytes()
    if not data.startswith(SIGNATURE):
        raise ValueError(f"{path.name}: not a PNG")
    offset, header, payload, ended = len(SIGNATURE), None, bytearray(), False
    while offset + 12 <= len(data):
        size, kind = struct.unpack_from(">I4s", data, offset)
        end = offset + 12 + size
        if end > len(data):
            raise ValueError(f"{path.name}: truncated chunk")
        chunk = data[offset + 8:end - 4]
        crc = struct.unpack_from(">I", data, end - 4)[0]
        if zlib.crc32(kind + chunk) != crc:
            raise ValueError(f"{path.name}: bad chunk CRC")
        if header is None and kind != b"IHDR":
            raise ValueError(f"{path.name}: missing initial header")
        if kind == b"IHDR":
            if header is not None or size != 13:
                raise ValueError(f"{path.name}: invalid header")
            header = struct.unpack(">IIBBBBB", chunk)
        elif kind == b"IDAT":
            payload.extend(chunk)
        elif kind == b"IEND":
            if size or end != len(data):
                raise ValueError(f"{path.name}: invalid end")
            ended = True
            break
        offset = end
    if not ended or not payload or header is None:
        raise ValueError(f"{path.name}: incomplete PNG")
    width, height, depth, color, compression, filter_method, interlace = header
    if not (640 <= width <= 4096 and 480 <= height <= 4096
            and depth == 8 and color in (2, 6)
            and compression == filter_method == interlace == 0):
        raise ValueError(f"{path.name}: unexpected screenshot format {header}")
    stride = 1 + width * (3 if color == 2 else 4)
    expected = stride * height
    decoder = zlib.decompressobj()
    raw = decoder.decompress(payload, expected + 1)
    if len(raw) != expected or not decoder.eof or decoder.unused_data:
        raise ValueError(f"{path.name}: invalid decoded scanline length")
    if any(raw[index] > 4 for index in range(0, expected, stride)):
        raise ValueError(f"{path.name}: invalid scanline filter")
    return (width, height), hashlib.sha256(raw).hexdigest()


def verify(directory, names=FILES):
    dimensions, hashes = None, set()
    for name in names:
        shape, digest = inspect_png(directory / name)
        if dimensions is not None and dimensions != shape:
            raise ValueError(f"{name}: screenshot dimensions changed")
        if digest in hashes:
            raise ValueError(f"{name}: duplicate screenshot scanlines")
        dimensions = shape
        hashes.add(digest)
    return dimensions


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    args = parser.parse_args()
    try:
        width, height = verify(args.directory)
    except (OSError, ValueError, zlib.error, struct.error) as exc:
        print(f"ND_CLIENT_EVIDENCE_FAIL: {exc}", file=sys.stderr)
        return 1
    print(f"ND_CLIENT_EVIDENCE_PASS images={len(FILES)} width={width} height={height}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
