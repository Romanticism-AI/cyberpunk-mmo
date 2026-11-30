"""Export the independent map pack, including native structures created by Minecraft CI."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import gzip

source = Path(__file__).resolve().parent
root = source.parents[1]
out = root / "build/world"
native = out / "native-baseline"
experimental = out / "native-experimental"
names = [f"tile_{x}_{z}.nbt" for z in range(2) for x in range(3)]
for name in names:
    for folder in (native, experimental):
        p = folder / name
        assert p.is_file(), f"Missing native export: {p}"
        data = gzip.decompress(p.read_bytes())
        assert data[:1] == b"\x0a" and len(data) > 1000, f"Invalid native structure: {p}"
    # Byte ordering in a native palette can vary; do not claim identity on gzip/NBT byte comparison.
out.mkdir(parents=True, exist_ok=True)
with ZipFile(out / "district-01-vanilla.zip", "w", ZIP_DEFLATED) as z:
    z.write(source / "pack.mcmeta", "pack.mcmeta")
    for p in sorted((source / "data").rglob("*")):
        if p.is_file():
            z.write(p, p.relative_to(source).as_posix())
    for name in names:
        z.write(native / name, f"data/calleviva_map/structure/district/{name}")
    lines = ["# Alternative native map placement. Empty new world ONLY.",
             "execute unless dimension minecraft:overworld run return fail",
             "execute unless block 0 64 64 minecraft:air run return fail"]
    lines.extend(f"execute unless loaded {x} 64 {k} run return fail" for x in range(0,96,16) for k in range(64,128,16))
    lines.extend(f"place template calleviva_map:district/tile_{x}_{k} {32*x} 64 {64+32*k}" for k in range(2) for x in range(3))
    lines.extend(["setworldspawn 48 65 96",
                  'tellraw @s {"text":"Distrito 01 colocado. /calleworkshop bind_map si tienes el mod.","color":"aqua"}'])
    z.writestr("data/calleviva_map/function/place_native.mcfunction", "\n".join(lines)+"\n")
    z.write(source / "layout.json", "layout.json")
with ZipFile(out / "district-01-vanilla.zip") as z:
    assert z.testzip() is None
    assert all(f"data/calleviva_map/structure/district/{n}" in z.namelist() for n in names)
print("CV_MAP_EXPORT district-01-vanilla.zip: 6 native structures + vanilla datapack")
