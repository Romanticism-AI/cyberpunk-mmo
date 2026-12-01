"""Headless validation of all original arsenal item model resources."""
import json
import pathlib
import re
import struct
import zlib

root = pathlib.Path(__file__).resolve().parents[1]
assets = root / "src/main/resources/assets/cyberspace"
source = (root / "src/main/java/dev/cyberspace/core/CombatRules.java").read_text(encoding="utf-8")
ids = set(re.findall(r'^\s+[A-Z_]+\("([a-z_]+)","[^"]+",Family\.', source, re.M))
assert len(ids) == 13, ids
ids.update(["field_guard", "kinetic_charge", "pulse_cell"])
texture = assets / "textures/item/arsenal_materials.png"
data = texture.read_bytes()
assert data[:8] == b"\x89PNG\r\n\x1a\n"
pos = 8
image = bytearray()
while pos < len(data):
    size = struct.unpack(">I", data[pos:pos+4])[0]
    name = data[pos+4:pos+8]
    payload = data[pos+8:pos+8+size]
    expected = struct.unpack(">I", data[pos+8+size:pos+12+size])[0]
    assert zlib.crc32(name + payload) == expected
    if name == b"IHDR":
        assert struct.unpack(">IIBBBBB", payload) == (16,16,8,6,0,0,0)
    if name == b"IDAT":
        image.extend(payload)
    pos += size + 12
assert len(zlib.decompress(image)) == 16 * (1+16*4)
for id in sorted(ids):
    model = json.loads((assets / f"models/item/{id}.json").read_text(encoding="utf-8"))
    assert model.get("elements") and len(model["elements"]) >= 4, id
    assert model["textures"]["metal"] == "cyberspace:item/arsenal_materials"
    assert "minecraft:item/" not in json.dumps(model)
    for el in model["elements"]:
        assert all(0 <= lo < hi <= 16 for lo,hi in zip(el["from"],el["to"])), id
        assert len(el["faces"]) == 6, id
        for face in el["faces"].values():
            assert face["texture"] == "#metal"
            assert all(0 <= v <= 16 for v in face["uv"]), id
    for mode in ["gui","firstperson_righthand","firstperson_lefthand","thirdperson_righthand","thirdperson_lefthand","ground"]:
        assert mode in model["display"], (id, mode)
    for lang in ["es_es","en_us"]:
        labels = json.loads((assets / f"lang/{lang}.json").read_text(encoding="utf-8"))
        assert f"item.cyberspace.{id}" in labels, (id,lang)
print(f"Arsenal assets OK: {len(ids)} original 3D models and valid atlas")
