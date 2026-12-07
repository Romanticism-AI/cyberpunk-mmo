"""Export the independent map pack, including native structures created by Minecraft CI."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import gzip
import argparse

source = Path(__file__).resolve().parent
root = source.parents[1]
out = root / "build/world"
parser=argparse.ArgumentParser()
parser.add_argument("--profile",choices=("baseline","experimental","tacz-evaluation"))
args=parser.parse_args()
native=out/("native-"+(args.profile or "baseline"))
verification=(native,) if args.profile else (native,out/"native-experimental")
archive=out/("district-01-"+(args.profile or "vanilla")+".zip")
names = [f"tile_{x}_{z}.nbt" for z in range(2) for x in range(3)]
for name in names:
    for folder in verification:
        p = folder / name
        assert p.is_file(), f"Missing native export: {p}"
        data = gzip.decompress(p.read_bytes())
        assert data[:1] == b"\x0a" and len(data) > 1000, f"Invalid native structure: {p}"
    # Byte ordering in a native palette can vary; do not claim identity on gzip/NBT byte comparison.
out.mkdir(parents=True, exist_ok=True)
with ZipFile(archive, "w", ZIP_DEFLATED) as z:
    z.write(source / "pack.mcmeta", "pack.mcmeta")
    for p in sorted((source / "data").rglob("*")):
        if p.is_file():
            z.write(p, p.relative_to(source).as_posix())
    for name in names:
        z.write(native / name, f"data/cyberspace_map/structure/district/{name}")
    # Same positive preflight as the source constructor. Never compare only one marker.
    z.writestr("data/cyberspace_map/function/place_native.mcfunction",
               "execute if function cyberspace_map:preflight run function cyberspace_map:place_native_checked\n")
    lines = ["# Internal installer; invoke place_native instead."]
    lines.extend(f"place template cyberspace_map:district/tile_{x}_{k} {32*x} 64 {64+32*k}" for k in range(2) for x in range(3))
    geometry=(source/"data/cyberspace_map/function/geometry.mcfunction").read_text()
    lower=geometry.split("# BEGIN_U01_LOWER\n",1)[1].split("# END_U01_LOWER",1)[0]
    assert lower.strip(), "Missing U01 lower construction"
    z.writestr("data/cyberspace_map/function/u01_lower.mcfunction", lower)
    lines.append("function cyberspace_map:u01_lower")
    lines.extend(["setworldspawn 48 65 96",
                  'tellraw @s {"text":"Distrito 01 colocado. Construye H02/H03 y S03/Q03; después /district alpha_bind si tienes el mod.","color":"aqua"}'])
    z.writestr("data/cyberspace_map/function/place_native_checked.mcfunction", "\n".join(lines)+"\n")
    z.write(source / "layout.json", "layout.json")
    z.write(source / "urban_layout.json", "urban_layout.json")
with ZipFile(archive) as z:
    assert z.testzip() is None
    assert all(f"data/cyberspace_map/structure/district/{n}" in z.namelist() for n in names)
    assert z.read("data/cyberspace_map/function/u01_lower.mcfunction").decode()==lower
    assert "function cyberspace_map:u01_lower" in z.read("data/cyberspace_map/function/place_native_checked.mcfunction").decode()
print(f"CV_MAP_EXPORT {archive.name}: 6 native structures + vanilla datapack")
