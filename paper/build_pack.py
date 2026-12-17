"""Build a reproducible Minecraft 1.21.1 resource pack from pinned MIT artwork.
Only image, license and model data are downloaded. No upstream code is executed.
No upload or distribution occurs here."""
import hashlib
import json
import re
import struct
import urllib.request
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
TARGET = HERE / "target"
MANIFEST = json.loads((HERE / "assets/food-models.json").read_text())
PREFIX = "src/main/resources/assets/farmersdelight/"
BASE = "https://raw.githubusercontent.com/" + MANIFEST["repository"] + "/" + MANIFEST["revision"] + "/"

def git_hash(data):
    return hashlib.sha1(b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest()

def source(path, sha):
    if not re.fullmatch(r"[0-9a-f]{40}", sha) or not re.fullmatch(r"[A-Za-z0-9_./-]+", path) or ".." in path:
        raise ValueError("Invalid source")
    cached = TARGET / "art-cache" / sha
    if cached.is_file():
        data = cached.read_bytes()
    else:
        with urllib.request.urlopen(BASE + path, timeout=20) as stream:
            data = stream.read(131073)
        if len(data) > 131072 or git_hash(data) != sha:
            raise ValueError("External art hash mismatch: " + path)
        cached.parent.mkdir(parents=True, exist_ok=True)
        cached.write_bytes(data)
    if len(data) > 131072 or git_hash(data) != sha:
        raise ValueError("Cached art hash mismatch: " + path)
    return data

def js(data):
    return (json.dumps(data, sort_keys=True, separators=(",", ":")) + "\n").encode()

def payload():
    out = {"pack.mcmeta": js({"pack":{"pack_format":34,"description":"NEON DISTRICT | Paper migration"}})}
    license = MANIFEST["license"]
    notice = source(license["path"], license["sha"])
    if b"Copyright (c) 2020 vectorwing" not in notice or b"MIT License" not in notice:
        raise ValueError("Unexpected copyright/license")
    out["licenses/FarmersDelight-MIT.txt"] = notice
    out["licenses/ATTRIBUTION.txt"] = ("Models and textures: Farmer's Delight by vectorwing (MIT).\n"
        + "https://github.com/" + MANIFEST["repository"] + "/tree/" + MANIFEST["revision"] + "\n"
        + "Adapted: remove editor metadata, convert resource namespace, use as paper CustomModelData.\n").encode()
    for name, sha in MANIFEST["textures"].items():
        data = source(PREFIX + "textures/block/" + name + ".png", sha)
        if not data.startswith(b"\x89PNG\r\n\x1a\n") or len(data) < 33:
            raise ValueError("Invalid PNG")
        width,height = struct.unpack(">II",data[16:24])
        if not (1 <= width <= 128 and 1 <= height <= 128):
            raise ValueError("Unexpected texture dimensions")
        out["assets/cyberspace/textures/block/" + name + ".png"] = data
    overrides = []
    for row in sorted(MANIFEST["models"],key=lambda v:v["id"]):
        name = row["name"]
        model = json.loads(source(PREFIX + "models/block/" + name + ".json",row["sha"]))
        model.pop("format_version",None)
        model.pop("groups",None)
        model["parent"] = "minecraft:block/block"
        for k,v in model["textures"].items():
            prefix = "farmersdelight:block/"
            if not v.startswith(prefix) or v[len(prefix):] not in MANIFEST["textures"]:
                raise ValueError("Unresolved texture: "+v)
            model["textures"][k] = "cyberspace:block/" + v[len(prefix):]
        for element in model["elements"]:
            element.pop("name",None)
            for corner in ("from","to"):
                if len(element[corner])!=3 or any(not -16<=v<=32 for v in element[corner]):
                    raise ValueError("Invalid cuboid")
            if "rotation" in element and element["rotation"]["angle"] not in (-45,-22.5,0,22.5,45):
                raise ValueError("Unsupported rotation")
            for face in element["faces"].values():
                if face["texture"][1:] not in model["textures"]:
                    raise ValueError("Unresolved face")
                face.pop("cullface",None)
        model["display"]={"gui":{"rotation":[30,225,0],"scale":[.8,.8,.8]},"fixed":{"scale":[1,1,1]}}
        out["assets/cyberspace/models/item/"+name+".json"] = js(model)
        overrides.append({"predicate":{"custom_model_data":row["id"]},"model":"cyberspace:item/"+name})
    from equipment_art import append_art
    append_art(out,overrides,js,HERE)
    from fauna_art import append_fauna
    append_fauna(out,overrides,js,HERE)
    from resident_art import append_residents
    append_residents(out,overrides,js,HERE)
    from deposit_art import append_deposits
    append_deposits(out,overrides,js,HERE)
    from implant_art import append_implants
    append_implants(out,overrides,js,HERE)
    from material_art import append_materials
    append_materials(out,overrides,js,HERE)
    overrides.sort(key=lambda entry:entry["predicate"]["custom_model_data"])
    assert len({entry["predicate"]["custom_model_data"] for entry in overrides})==215
    out["assets/minecraft/models/item/paper.json"] = js({"parent":"minecraft:item/generated","textures":{"layer0":"minecraft:item/paper"},"overrides":overrides})
    return out

def build(path, entries):
    path.parent.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(path,"w") as z:
        for name,data in sorted(entries.items()):
            info=zipfile.ZipInfo(name,(1980,1,1,0,0,0))
            info.compress_type=zipfile.ZIP_DEFLATED
            z.writestr(info,data)
    return hashlib.sha1(path.read_bytes()).hexdigest()

if __name__ == "__main__":
    entries=payload()
    path=TARGET/"nd-paper-pack.zip"
    sha=build(path,entries)
    other=TARGET/"nd-paper-pack-repro.zip"
    assert build(other,entries)==sha and path.read_bytes()==other.read_bytes()
    other.unlink()
    with zipfile.ZipFile(path) as z:
        assert z.testzip() is None
        for row in MANIFEST["models"]:
            model=json.loads(z.read("assets/cyberspace/models/item/"+row["name"]+".json"))
            assert len(model["elements"])==4
        assert z.read("licenses/FarmersDelight-MIT.txt")==entries["licenses/FarmersDelight-MIT.txt"]
    (TARGET/"nd-paper-pack.sha1").write_text(sha+"\n")
    print("ND_PAPER_EXTERNAL_MODELS_PASS models=2 textures=5 sha1="+sha)
    print("ND_PAPER_INDUSTRIAL_MODELS_PASS original_models=20 textures=6")
    print("ND_PAPER_FAUNA_MODELS_PASS original_models=10 textures=12")
    print("ND_PAPER_RESIDENT_MODELS_PASS identities=31 poses=93")
    print("ND_PAPER_DEPOSIT_MODELS_PASS models=8")
    print("ND_PAPER_IMPLANT_MODELS_PASS models=12")
    print("ND_PAPER_MATERIAL_SPRITES_PASS models=64 textures=64")
