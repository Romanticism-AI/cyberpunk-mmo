"""Assemble a closed-alpha handoff only after a successful build.
No server download, startup, hosting, credentials or EULA acceptance."""
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import zipfile

ROOT=Path(__file__).resolve().parent
TARGET=ROOT/"target"
DEST=TARGET/"closed-alpha"
FILES=("neon-district-paper-0.2.0.jar","district-01-paper.zip","nd-paper-pack.zip","nd-paper-pack.sha1","district-atlas.html")

def digest(path,kind):
    h=hashlib.new(kind)
    with path.open("rb") as stream:
        for chunk in iter(lambda:stream.read(1024*1024),b""):h.update(chunk)
    return h.hexdigest()

def verify():
    for name in FILES:
        if not (TARGET/name).is_file() or (TARGET/name).stat().st_size==0:raise ValueError("Missing "+name)
    sha=(TARGET/FILES[3]).read_text(encoding="utf-8").strip()
    if sha!=digest(TARGET/FILES[2],"sha1"):raise ValueError("Resource pack hash mismatch")
    with zipfile.ZipFile(TARGET/FILES[0]) as jar:
        if jar.testzip() is not None:raise ValueError("Plugin archive")
        config=jar.read("config.yml").decode()
        if not re.search(r"^enabled:\s*false\s*$",config,re.M):raise ValueError("Plugin must ship disabled")
        if b"main: dev.cyberspace.paper.NeonDistrict" not in jar.read("plugin.yml"):raise ValueError("Wrong plugin")
    with zipfile.ZipFile(TARGET/FILES[1]) as world:
        if world.testzip() is not None:raise ValueError("Map archive")
        for name in ("build","housing_build","frontier_build","urban_build"):
            if "data/cyberspace_map/function/"+name+".mcfunction" not in world.namelist():raise ValueError("Missing "+name)
    with zipfile.ZipFile(TARGET/FILES[2]) as pack:
        if pack.testzip() is not None:raise ValueError("Pack archive")
        if json.loads(pack.read("pack.mcmeta"))["pack"]["pack_format"]!=34:raise ValueError("Wrong pack version")
        models=json.loads(pack.read("assets/minecraft/models/item/paper.json"))["overrides"]
        if {x["predicate"]["custom_model_data"] for x in models}!={720001,720002,*range(721001,721021),*range(722001,722011),*range(723001,723094),*range(724001,724009),*range(725001,725013),*range(726001,726007),*range(727001,727065)}:raise ValueError("Missing or unexpected model IDs")
        for model in models:
            namespace,name=model["model"].split(":",1)
            if f"assets/{namespace}/models/{name}.json" not in pack.namelist():raise ValueError("Unresolved model")
    atlas=(TARGET/"district-atlas.html").read_text(encoding="utf-8")
    match=re.search(r'<script id="payload" type="application/json">(.*?)</script>',atlas,re.S)
    if not match:raise ValueError("Missing atlas geometry payload")
    data=json.loads(match.group(1))
    if data["schema"]!=1 or data["width"]!=256 or data["depth"]!=224 or len(data["layers"])!=8 or data["commit"]!=os.environ.get("GITHUB_SHA","local"):raise ValueError("Atlas revision or dimensions")
    for layer in data["layers"]:
        if len(layer["rows"])!=224 or any(sum(r[0] for r in row)!=256 for row in layer["rows"]):raise ValueError("Atlas row geometry")
    return sha

def main():
    sha=verify()
    commit=os.environ.get("GITHUB_SHA","local")
    if commit!="local" and not re.fullmatch(r"[0-9a-f]{40}",commit):raise ValueError("Invalid source commit")
    if DEST.exists():shutil.rmtree(DEST)
    DEST.mkdir()
    for name in FILES:shutil.copyfile(TARGET/name,DEST/name)
    for name in ("ALPHA_INSTALL.md","smoke_server.py"):shutil.copyfile(ROOT/name,DEST/name)
    manifest={"schema":1,"source_commit":commit,"minecraft":"1.21.1","java":21,
        "status":"closed-alpha candidate; live QA required","pack_sha1":sha,
        "files":{p.name:{"bytes":p.stat().st_size,"sha256":digest(p,"sha256")} for p in sorted(DEST.iterdir())}}
    (DEST/"manifest.json").write_text(json.dumps(manifest,indent=2,sort_keys=True)+"\n",encoding="utf-8")
    print("ND_PAPER_ALPHA_PACKAGE_PASS files="+str(len(manifest["files"])))
if __name__=="__main__":main()
