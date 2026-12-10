"""Read the NBT tags used in Minecraft structure templates."""

import gzip
import io
import struct


PAINTING_FACINGS = ("south", "west", "north", "east")


def read_structure(data):
    source = io.BytesIO(gzip.decompress(data))

    def number(fmt):
        return struct.unpack(">" + fmt, source.read(struct.calcsize(fmt)))[0]

    def string():
        return source.read(number("H")).decode("utf-8")

    def read(tag):
        if tag == 1:
            return number("b")
        if tag == 3:
            return number("i")
        if tag == 6:
            return number("d")
        if tag == 8:
            return string()
        if tag == 9:
            element, count = number("B"), number("i")
            return [read(element) for _ in range(count)]
        if tag == 10:
            result = {}
            while child := number("B"):
                key = string()
                result[key] = read(child)
            return result
        raise ValueError(f"Unsupported NBT tag {tag} in structure template")

    if number("B") != 10:
        raise ValueError("Expected a structure NBT compound")
    string()
    return read(10)
