"""Assemble a private evaluation bundle; no upstream binary or copied gunpack."""
from pathlib import Path
import hashlib
import json
import zipfile
from check_tacz_export import check

ROOT=Path(__file__).resolve().parents[1]
pack=ROOT/"build/modpack/tacz-evaluation/cyberspace-tacz-evaluation.mrpack"
world=ROOT/"build/world/district-01-tacz-evaluation.zip"
guide=ROOT/"modpack/PLAYTEST.md"
check(pack)
with zipfile.ZipFile(world) as z:
    assert z.testzip() is None
    assert "pack.mcmeta" in z.namelist() and "data/cyberspace_map/function/build.mcfunction" in z.namelist()
    assert all(f"data/cyberspace_map/structure/district/tile_{x}_{y}.nbt" in z.namelist() for x in range(3) for y in range(2))
out=ROOT/"build/modpack/tacz-evaluation/neon-district-private-playtest.zip"
members={pack.name:pack,world.name:world,"LEEME.md":guide}
manifest={name:hashlib.sha512(path.read_bytes()).hexdigest() for name,path in members.items()}
with zipfile.ZipFile(out,"w",zipfile.ZIP_DEFLATED) as z:
    for name,path in members.items():z.write(path,name)
    z.writestr("sha512.json",json.dumps(manifest,indent=2))
with zipfile.ZipFile(out) as z:
    assert z.testzip() is None and set(z.namelist())==set(members)|{"sha512.json"}
    for name,digest in manifest.items():assert hashlib.sha512(z.read(name)).hexdigest()==digest
print("ND_PLAYTEST_PASS private launcher + native district + guide")
