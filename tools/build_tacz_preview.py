"""Generate a strictly inert, original TaCZ presentation pack from native Cyberspace geometry.

No upstream assets, recipes, loot, scripts or real-world weapon data. Only the isolated profile stages it.
"""
import argparse
import json
import math
import shutil
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
NATIVE = ROOT / "src/main/resources/assets/cyberspace"
OUT = ROOT / "build/tacz-api-audit/nd_preview"
MANAGED = False
NS = "nd_preview"
GUNS = {"vector_c3": ("sidearm","Vector C-3","pistol"),
        "inductor_t4": ("tech_lance","Inductor T-4","rifle")}
AMMO = {"display_cell": ("pulse_cell","Celda de exposición","ammo")}
ALL = {**GUNS, **AMMO}
FACES = {"north":"west","south":"east","east":"north","west":"south","up":"up","down":"down"}

def write(path, data):
    p=OUT/path
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(json.dumps(data,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")

def copy(src,path):
    p=OUT/path
    p.parent.mkdir(parents=True,exist_ok=True)
    shutil.copyfile(src,p)

def png(path,width,height,rgba):
    def chunk(name,data):
        return struct.pack(">I",len(data))+name+data+struct.pack(">I",zlib.crc32(name+data))
    lines=b"".join(b"\0"+bytes(rgba[y*width*4:(y+1)*width*4]) for y in range(height))
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",width,height,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(lines))+chunk(b"IEND",b""))

def atlas_pixels(path):
    # Native atlas is the project's own RGBA texture, filter 0 on each row.
    data=path.read_bytes();pos=8;payload=b""
    while pos<len(data):
        size=struct.unpack(">I",data[pos:pos+4])[0];name=data[pos+4:pos+8]
        if name==b"IDAT":payload+=data[pos+8:pos+8+size]
        pos+=size+12
    raw=zlib.decompress(payload)
    assert len(raw)==16*65 and all(raw[y*65]==0 for y in range(16))
    return [raw[y*65+1:y*65+65] for y in range(16)]

def geometry(item,model,gun):
    cubes=[]
    moving=[]
    for i,element in enumerate(model["elements"]):
        x,y,z=element["from"];X,Y,Z=element["to"]
        uv={}
        for face,target in FACES.items():
            u,v,U,V=element["faces"][face]["uv"]
            uv[target]={"uv":[u,v],"uv_size":[U-u,V-v]}
        cube={"origin":[z-8,y-8,8-X],"size":[Z-z,Y-y,X-x],"uv":uv}
        (moving if gun and i in MOVING.get(item,()) else cubes).append(cube)
    bones=[{"name":"root","pivot":[0,0,0],"cubes":cubes}]
    if gun:
        assert moving, item
        # Named attachment points are the TaCZ model protocol; transforms are ours.
        for name,pivot in [("camera",[0,0,0]),("constraint",[0,0,0]),("idle_view",[0,3,8]),("iron_view",[0,4,6]),
                           ("thirdperson_hand",[0,-2,2]),("ground",[0,-4,0]),("fixed",[0,0,0]),
                           ("lefthand_pos",[0,-2,-3]),("righthand_pos",[0,-3,2]),("muzzle_flash",[0,2,-8])]:
            bones.append({"name":name,"parent":"root","pivot":pivot})
        bones.append({"name":"magazine","parent":"root","pivot":[0,-3,0],"cubes":moving})
    return {"format_version":"1.12.0","minecraft:geometry":[{"description":{"identifier":"geometry."+item,
        "texture_width":16,"texture_height":16,"visible_bounds_width":3,"visible_bounds_height":3,"visible_bounds_offset":[0,0,0]},"bones":bones}]}

# Index selections refer only to original model cuboids, not real equipment design.
MOVING={"vector_c3":(4,),"inductor_t4":(6,7),"sidearm":(4,),"repeater":(6,),"scatter":(5,),
        "tech_lance":(6,7),"smart_link":(4,),"ion_driver":(6,7),"compact":(4,),"precision":(4,)}
RELOAD_TICKS={}
def animations(item,kind):
    length=RELOAD_TICKS.get(item,30)/20
    # Distinct authored game motion. No upstream keyframes are copied.
    t=lambda fraction:f"{length*fraction:.3f}"
    reload_bones={
        "root":{"rotation":{"0.0":[0,0,0],t(.22):[12,0,-8],t(.72):[10,0,-6],t(1):[0,0,0]}},
        "magazine":{"position":{"0.0":[0,0,0],t(.25):[0,-4,0],t(.5):[0,-7,0],t(.78):[0,0,0],t(1):[0,0,0]}},
        "lefthand_pos":{"position":{"0.0":[0,0,0],t(.25):[0,-3,0],t(.62):[0,-4,0],t(1):[0,0,0]}}
    }
    if kind=="pistol":angle=4;offset=.5
    else:angle=2;offset=.35
    clips={
        "static_idle":{"loop":True,"animation_length":1,"bones":{"root":{"rotation":[0,0,0]}}},
        "shoot":{"animation_length":.22,"bones":{"root":{"rotation":{"0.0":[0,0,0],"0.045":[-angle,0,0],"0.12":[1,0,0],"0.22":[0,0,0]},
                                                       "position":{"0.0":[0,0,0],"0.045":[0,0,offset],"0.22":[0,0,0]}}}},
        "reload_empty":{"animation_length":length,"bones":reload_bones},
        "reload_tactical":{"animation_length":length,"bones":reload_bones},
        "inspect":{"animation_length":.85,"bones":{"root":{"rotation":{"0.0":[0,0,0],"0.35":[0,20,18],"0.85":[0,0,0]}}}},
        "inspect_empty":{"animation_length":.85,"bones":{"root":{"rotation":{"0.0":[0,0,0],"0.35":[0,-15,-10],"0.85":[0,0,0]}}}},
    }
    return {"format_version":"1.8.0","animations":clips}

def icon(item,model,texture):
    # Side orthographic icon generated from the same original geometry/materials.
    pixels=bytearray(32*32*4)
    for el in sorted(model["elements"],key=lambda el:el["to"][2]):
        x,y,_=el["from"];X,Y,_=el["to"];u,v,U,V=el["faces"]["south"]["uv"]
        px=min(15,max(0,int((u+U)/2)));py=min(15,max(0,int((v+V)/2)))
        color=texture[py][px*4:px*4+4]
        for iy in range(max(0,math.floor((16-Y)*2)),min(32,math.ceil((16-y)*2))):
            for ix in range(max(0,math.floor(x*2)),min(32,math.ceil(X*2))):
                i=(iy*32+ix)*4;pixels[i:i+4]=color
    assert any(pixels[3::4])
    return pixels

def build():
    if OUT.exists():shutil.rmtree(OUT)
    OUT.mkdir(parents=True)
    write("gunpack.meta.json",{"namespace":NS,"dependencies":{"minecraft":"[1.21.1]"}})
    atlas=NATIVE/"textures/item/arsenal_materials.png"
    pixels=atlas_pixels(atlas)
    data=Path("data")/NS; assets=Path("assets")/NS
    labels={}
    for item,(native,label,kind) in ALL.items():
        gun=item in GUNS;folder="gun" if gun else "ammo";plural="guns" if gun else "ammo"
        model=json.loads((NATIVE/"models/item"/(native+".json")).read_text(encoding="utf-8"))
        assert model["elements"] and model["textures"]["metal"]=="cyberspace:item/arsenal_materials"
        write(assets/f"geo_models/{folder}/{item}.json",geometry(item,model,gun))
        copy(atlas,assets/f"textures/{folder}/uv/{item}.png")
        png(OUT/assets/f"textures/{folder}/slot/{item}.png",32,32,icon(item,model,pixels))
        labels[f"{NS}.{item}.name"]=label+("" if MANAGED else " [exposición]")
        display={"model":f"{NS}:{folder}/{item}","texture":f"{NS}:{folder}/uv/{item}","slot":f"{NS}:{folder}/slot/{item}"}
        if gun:
            write(assets/f"animations/{item}.animation.json",animations(item,kind))
            display.update({"animation":f"{NS}:{item}","use_default_animation":kind,"show_crosshair":False,"transform":{"scale":{"thirdperson":[.7,.7,.7],"ground":[.6,.6,.6],"fixed":[.8,.8,.8]}}})
            write(data/f"index/guns/{item}.json",{"name":f"{NS}.{item}.name","tooltip":f"{NS}.preview.desc","display":f"{NS}:{item}_display","data":f"{NS}:{item}_data","type":kind,"sort":900})
            # TaCZ never delivers gameplay damage. Managed actions are resolved by native Cyberspace.
            write(data/f"data/guns/{item}_data.json",{"ammo":f"{NS}:display_cell","ammo_amount":CAPACITIES.get(item,1) if MANAGED else 1,"bolt":"open_bolt","rpm":1,"fire_mode":["semi"],"can_crawl":False,"can_slide":False,
                "bullet":{"damage":0,"life":.05,"bullet_amount":1,"knockback":0,"pierce":1},"reload":{"type":"magazine","infinite":False},"allow_attachment_types":[],"allow_ammo_unload":False})
        else:
            display["enable_bullet_hole"]=False
            write(data/f"index/ammo/{item}.json",{"name":f"{NS}.{item}.name","display":f"{NS}:{item}_display","stack_size":1,"sort":900})
        write(assets/f"display/{plural}/{item}_display.json",display)
    labels[f"{NS}.preview.desc"]="Equipamiento gestionado por NEON DISTRICT. Acción H; recarga R." if MANAGED else "Prototipo visual inerte. No habilitado para combate."
    for lang in ("es_es","en_us"):write(assets/f"lang/{lang}.json",labels)
    for item in GUNS:
        gun=json.loads((OUT/data/f"data/guns/{item}_data.json").read_text())
        assert gun["bullet"]["damage"]==0 and not gun["reload"]["infinite"]
    for item in GUNS:
        clips=json.loads((OUT/assets/f"animations/{item}.animation.json").read_text())["animations"]
        bones=json.loads((OUT/assets/f"geo_models/gun/{item}.json").read_text())["minecraft:geometry"][0]["bones"]
        names={b["name"] for b in bones}
        assert {"root","magazine","lefthand_pos","righthand_pos","idle_view","iron_view"}<=names
        assert all(set(clip["bones"])<=names for clip in clips.values())
        assert next(b for b in bones if b["name"]=="magazine")["cubes"]
        assert all(name in clips for name in ("shoot","reload_empty","reload_tactical","static_idle"))
    assert not any(p.name in {"recipe","recipes","loot_table","loot_tables","scripts"} for p in OUT.rglob("*"))
    print(f"TaCZ pack {NS}: {len(GUNS)} original devices, no external damage or recipe")

# Native catalog is the authority, not manually duplicated balance values.
CAPACITIES = {}
def managed_catalog():
    import re
    source=(ROOT/"src/main/java/dev/cyberspace/core/CombatRules.java").read_text(encoding="utf-8")
    pattern=r'^\s+[A-Z_]+\("([a-z_]+)","([^"]+)",Family\.([A-Z]+),Energy\.([A-Z]+),[^,]+,\d+,\d+,(\d+),(\d+),'
    rows=re.findall(pattern,source,re.M)
    assert len(rows)==13,rows
    guns={}
    for item,label,family,energy,capacity,reload_ticks in rows:
        if energy=="NONE":continue
        guns[item]=(item,label,"pistol" if family=="SIDEARM" else "rifle")
        CAPACITIES[item]=int(capacity)
        RELOAD_TICKS[item]=int(reload_ticks)
    assert len(guns)==8,guns
    return guns

def stage():
    # Existing regression fixtures only. Remove stale copies from playable evaluation worlds.
    for mode in ("client","server"):
        stale=ROOT/"runs"/"pack-tacz-evaluation"/mode/"tacz"/NS
        if stale.exists():shutil.rmtree(stale)
    for mode in ("gametest",):
        dest=ROOT/"runs"/"pack-tacz-evaluation"/mode/"tacz"/NS
        dest.parent.mkdir(parents=True,exist_ok=True)
        if dest.exists():shutil.rmtree(dest)
        shutil.copytree(OUT,dest)

def main():
    global NS,OUT,GUNS,ALL,MANAGED
    parser=argparse.ArgumentParser()
    parser.add_argument("--stage",action="store_true",help="Stage only in isolated evaluation game directories")
    args=parser.parse_args()
    build()
    if args.stage:stage()
    MANAGED=True;NS="nd_arsenal";OUT=ROOT/"build/tacz-api-audit"/NS;GUNS=managed_catalog();ALL={**GUNS,**AMMO}
    build()
    if args.stage:stage();print("Staged archived fixtures in GameTest only")
if __name__=="__main__":main()
