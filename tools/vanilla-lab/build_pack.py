"""Reproducible, original diagnostic resource pack for Minecraft Java 1.21.1."""
import hashlib
import json
import struct
import sys
import zipfile
import zlib
from pathlib import Path

MODELS = {
    "resource": (710001, (29, 153, 152), [([5, 2, 5], [11, 14, 11]), ([4, 2, 4], [12, 4, 12]), ([4, 12, 4], [12, 14, 12])]),
    "implant": (710002, (184, 66, 215), [([3, 5, 5], [13, 11, 11]), ([6, 3, 6], [10, 13, 10]), ([5, 6, 3], [11, 10, 5])]),
    "pulse": (710003, (45, 185, 209), [([2, 7, 5], [14, 11, 11]), ([4, 2, 6], [8, 7, 10]), ([13, 8, 6], [16, 10, 10])]),
    "creature": (710004, (110, 138, 88), [([3, 3, 4], [12, 10, 13]), ([0, 4, 6], [4, 9, 11]), ([1, 9, 6], [3, 12, 8]), ([1, 9, 9], [3, 12, 11]), ([12, 4, 7], [16, 6, 9]), ([3, 1, 4], [6, 3, 7]), ([9, 1, 10], [12, 3, 13])]),
    "loot": (710005, (239, 168, 55), [([5, 1, 5], [11, 15, 11]), ([3, 5, 3], [13, 11, 13])]),
}

def png(rgb):
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xffffffff)
    rows = bytearray()
    for y in range(16):
        rows.append(0)
        for x in range(16):
            shift = -45 if x in (0,15) or y in (0,15) else (25 if (x+y)%5==0 else 0)
            rows.extend(max(0,min(255,c+shift)) for c in rgb)
            rows.append(255)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR",struct.pack(">IIBBBBB",16,16,8,6,0,0,0)) + chunk(b"IDAT",zlib.compress(rows,9)) + chunk(b"IEND",b"")

def payload():
    def js(obj):
        return (json.dumps(obj,sort_keys=True,separators=(",",":"))+"\n").encode()
    out={"pack.mcmeta":js({"pack":{"pack_format":34,"description":"NEON DISTRICT | Vanilla laboratory (diagnostic)"}})}
    overrides=[]
    for name,(number,rgb,cubes) in sorted(MODELS.items(),key=lambda entry:entry[1][0]):
        overrides.append({"predicate":{"custom_model_data":number},"model":"ndlab:item/"+name})
        elements=[{"from":lo,"to":hi,"faces":{face:{"texture":"#body","uv":[0,0,16,16]} for face in ("north","south","east","west","up","down")}} for lo,hi in cubes]
        out["assets/ndlab/models/item/"+name+".json"]=js({"textures":{"body":"ndlab:item/"+name,"particle":"ndlab:item/"+name},"elements":elements,
            "display":{"gui":{"rotation":[25,40,0],"scale":[.8,.8,.8]},"fixed":{"scale":[1,1,1]},"firstperson_righthand":{"rotation":[0,90,0],"scale":[.65,.65,.65]},"thirdperson_righthand":{"scale":[.6,.6,.6]}}})
        out["assets/ndlab/textures/item/"+name+".png"]=png(rgb)
    out["assets/minecraft/models/item/paper.json"]=js({"parent":"minecraft:item/generated","textures":{"layer0":"minecraft:item/paper"},"overrides":overrides})
    return out

def build(path):
    path=Path(path)
    path.parent.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(path,"w") as archive:
        for name,data in sorted(payload().items()):
            info=zipfile.ZipInfo(name,(1980,1,1,0,0,0))
            info.compress_type=zipfile.ZIP_DEFLATED
            archive.writestr(info,data)
    return hashlib.sha1(path.read_bytes()).hexdigest()

if __name__=="__main__":
    path=Path(sys.argv[1] if len(sys.argv)>1 else "target/nd-vanilla-pack.zip")
    print("ND_VANILLA_PACK_SHA1="+build(path))
