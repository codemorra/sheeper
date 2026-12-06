"""Minimal PNG encoder shared by the texture generators."""

import struct
import zlib


def _chunk(kind: bytes, data: bytes) -> bytes:
    body = kind + data
    return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body))


def encode_png(width: int, height: int, pixels: list) -> bytes:
    """Encodes an 8-bit RGBA PNG.

    Args:
        width: image width in pixels.
        height: image height in pixels.
        pixels: width * height (r, g, b, a) tuples in row-major order.

    Returns:
        The encoded file content.
    """
    rows = bytearray()
    for y in range(height):
        rows.append(0)  # filter type: none
        for r, g, b, a in pixels[y * width:(y + 1) * width]:
            rows.extend((r, g, b, a))
    header = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    return (b"\x89PNG\r\n\x1a\n" + _chunk(b"IHDR", header)
            + _chunk(b"IDAT", zlib.compress(bytes(rows), 9)) + _chunk(b"IEND", b""))
