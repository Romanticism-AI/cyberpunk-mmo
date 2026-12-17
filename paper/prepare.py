"""Stage the shared, tested Java rules and the original vanilla map; no mod jars."""
import json, shutil, hashlib, zipfile
from pathlib import Path
HERE=Path(__file__).resolve().parent
ROOT=HERE.parent
manifest=json.loads((ROOT/"tools/core-test-manifest.json").read_text())
for name in ("core","cyberware","workshop"):
    shutil.rmtree(HERE/"src/main/java/dev/cyberspace"/name,ignore_errors=True)
for path in manifest["sources"]:
    if not path.startswith("src/main/java/"): continue
    src=ROOT/path
    text=src.read_text(encoding="utf-8")
    if any(s in text for s in ("import net.minecraft.","import net.neoforged.")):
        raise ValueError("Engine-dependent source: "+path)
    dest=HERE/path
    dest.parent.mkdir(parents=True,exist_ok=True)
    shutil.copyfile(src,dest)
target=HERE/"target"
target.mkdir(exist_ok=True)
maproot=ROOT/"world/district_01"
from geometry_audit import audit
audit(ROOT,target/"district-atlas.html")
# Static check of authored station cells, assuming the original air-volume preflight.
# All four geometry layers are applied in the documented installation order.
cells={(x,y,z):"minecraft:air" for x in (27,69) for y in (64,65,66) for z in (95,96,97)}
functions=maproot/"data/cyberspace_map/function"
for layer in ("geometry","housing_geometry","frontier_geometry","urban_geometry"):
    for line in (functions/(layer+".mcfunction")).read_text(encoding="utf-8").splitlines():
        words=line.split()
        if not words or words[0] not in ("fill","setblock"): continue
        if words[0]=="setblock":
            lo=hi=tuple(map(int,words[1:4])); block=words[4]; mode=words[5:]
        else:
            a=tuple(map(int,words[1:4])); b=tuple(map(int,words[4:7]))
            lo=tuple(min(a[i],b[i]) for i in range(3)); hi=tuple(max(a[i],b[i]) for i in range(3))
            block=words[7]; mode=words[8:]
        for cell,old in list(cells.items()):
            if not all(lo[i]<=cell[i]<=hi[i] for i in range(3)): continue
            if mode and mode[0]=="keep" and old!="minecraft:air": continue
            if len(mode)>1 and mode[0]=="replace" and old!=mode[1]: continue
            cells[cell]=block
for (x,y,z),block in cells.items():
    assert block==("minecraft:gray_concrete" if y==64 else "minecraft:air"), (x,y,z,block)
print("ND_PAPER_INTERVENTION_STATIONS_PASS cells="+str(len(cells)))
with zipfile.ZipFile(target/"district-01-paper.zip","w",zipfile.ZIP_DEFLATED) as z:
    for p in [maproot/"pack.mcmeta",*sorted((maproot/"data").rglob("*"))]:
        if p.is_file():
            z.write(p,p.relative_to(maproot).as_posix())
with zipfile.ZipFile(target/"district-01-paper.zip") as z:
    assert z.testzip() is None
    for key in ("build","housing_build","frontier_build","urban_build"):
        assert "data/cyberspace_map/function/"+key+".mcfunction" in z.namelist()
print("ND_PAPER_MAP_PASS sha256="+hashlib.sha256((target/"district-01-paper.zip").read_bytes()).hexdigest())
