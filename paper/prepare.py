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
with zipfile.ZipFile(target/"district-01-paper.zip","w",zipfile.ZIP_DEFLATED) as z:
    for p in [maproot/"pack.mcmeta",*sorted((maproot/"data").rglob("*"))]:
        if p.is_file():
            z.write(p,p.relative_to(maproot).as_posix())
with zipfile.ZipFile(target/"district-01-paper.zip") as z:
    assert z.testzip() is None
    for key in ("build","housing_build","frontier_build","urban_build"):
        assert "data/cyberspace_map/function/"+key+".mcfunction" in z.namelist()
print("ND_PAPER_MAP_PASS sha256="+hashlib.sha256((target/"district-01-paper.zip").read_bytes()).hexdigest())
