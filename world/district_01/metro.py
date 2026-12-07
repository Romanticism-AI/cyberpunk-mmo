"""Build a deterministic, staged V7 expansion datapack. Python 3.10+, stdlib only.
Install after V6 urban_build and alpha_bind, before any survival admission.
No load/tick hooks, no permanent chunk tickets, no edits outside authored bounds.
"""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import argparse, json

MIN_X, MAX_X, MIN_Z, MAX_Z = -448, 575, -256, 511
SITES = [
 ("reservoir",32,-160,"Reservorio","water"),
 ("residential",-160,-32,"Los Bloques","none"),
 ("exchange",-352,96,"Mercado de las Calderas","food"),
 ("sump",-288,352,"Sumidero","scrap"),
 ("waste",32,416,"Vertedero de Escorias","scrap"),
 ("works",352,288,"Fundicion Este","industry"),
 ("docks",480,32,"Puerto Seco","electronics"),
 ("corporate",288,-160,"Cordon Corporativo","electronics"),
 ("clinic",-288,-160,"Bajo Puente","none"),
]
# Ground-level destination in the road intersection; markers off the carriageway.
NODES=[(x+6,z+6,k) for _,x,z,_,k in SITES if k in ("scrap","electronics")]
NODES += [(-346,102,"scrap"),(358,294,"electronics"),(38,-154,"scrap"),(-218,358,"electronics")]
EVENTS=[(x+2,z,k) for _,x,z,_,k in SITES if k in ("water","food","industry")]
GATES=[(48,-256,48,-248),(48,511,48,503),(-448,96,-440,96),(575,144,567,144)]
INNER=[(48,0,"x"),(48,223,"x"),(-64,96,"z"),(191,144,"z")]
NS="cyberspace_metro"
def tile_id(i,j): return f"t{i:02}_{j:02}"
def tile_bounds(i,j):
    x,z=MIN_X+64*i,MIN_Z+64*j
    if -64<=x<=128 and 0<=z<=128:return None
    if -64<=x<=128 and z==192:z=224
    return x,MIN_X+64*i+63,z,MIN_Z+64*j+63
TILES={tile_id(i,j):b for j in range(12) for i in range(16) if (b:=tile_bounds(i,j))}
def fill(x,y,z,X,Y,Z,block,mode=""):
    assert x<=X and y<=Y and z<=Z
    assert (X-x+1)*(Y-y+1)*(Z-z+1)<=32768
    return f"fill {x} {y} {z} {X} {Y} {Z} minecraft:{block}"+(" "+mode if mode else "")
def setb(x,y,z,block):return f"setblock {x} {y} {z} minecraft:{block}"
def sign(x,y,z,lines):
    return setb(x,y,z,"oak_sign[rotation=8]{front_text:{messages:["+",".join("'"+json.dumps({"text":s},ensure_ascii=True)+"'" for s in lines)+"]}}")
def preflight(b):
    x,X,z,Z=b
    a=["execute unless dimension minecraft:overworld run return fail",
       "execute unless score #ready nd_metro matches 1 run return fail",
       "execute unless loaded 48 64 144 run return fail",
       "execute unless block 48 64 144 minecraft:lodestone run return fail"]
    # A verified all-air reference layer on the same tile. No destructive comparison.
    for u in range(x,x+16):
        for v in range(z,z+16):a.append(f"execute unless block {u} 120 {v} minecraft:air run return fail")
    for u in range(x,X+1,16):
        for v in range(z,Z+1,16):
            a.append(f"execute unless loaded {u} 64 {v} run return fail")
            for y in range(55,111):
                a.append(f"execute unless blocks {u} {y} {v} {u+15} {y} {v+15} {x} 120 {z} all run return fail")
    return a+["return 1"]
def zone(x,z):
    if z<-96:return "reservoir" if x<128 else "corporate"
    if z>256:return "sump" if x<0 else "works"
    if x<-128:return "exchange"
    if x>192:return "docks"
    return "residential"
PALETTE={
 "reservoir":("prismarine_bricks","cyan_stained_glass","waxed_oxidized_cut_copper"),
 "corporate":("light_gray_concrete","blue_stained_glass","polished_blackstone"),
 "sump":("cracked_deepslate_bricks","lime_stained_glass","weathered_cut_copper"),
 "works":("bricks","orange_stained_glass","polished_deepslate"),
 "exchange":("waxed_weathered_cut_copper","magenta_stained_glass","gray_concrete"),
 "docks":("gray_concrete","yellow_stained_glass","waxed_cut_copper"),
 "residential":("terracotta","cyan_stained_glass","deepslate_tiles"),
}
def clear_lot(a,b,c,d):
    # Continuous connector avenues to the four V6 gateways and future outer crossings.
    return not any(a<=n+5 and b>=n-5 for n in (48,)) and not any(c<=n+5 and d>=n-5 for n in (96,144))
def building(a,b,c,d,wall,glass,roof,h):
    r=[fill(a,65,c,b,65,d,wall),fill(a,65,c,b,h,c,wall),fill(a,65,d,b,h,d,wall),
       fill(a,65,c,a,h,d,wall),fill(b,65,c,b,h,d,wall),fill(a,h,c,b,h,d,roof),
       fill(a+1,65,c+1,b-1,65,d-1,"air"),
       fill((a+b)//2-1,65,c,(a+b)//2+1,67,c,"air")]
    # Multiple accessible floors and an actual ladder shaft, not empty inaccessible towers.
    for y in range(70,h,5):
        r += [fill(a+1,y,c+1,b-1,y,d-1,roof),setb(a+1,y,c+2,"air")]
        r += [fill(a+2,y-2,c,b-2,y-1,c,glass),fill(a+2,y-2,d,b-2,y-1,d,glass)]
    r += [fill(a+1,65,c+2,a+1,h-1,c+2,"ladder[facing=east]"),
          setb(b-2,66,d-2,"sea_lantern"),setb(b-2,65,d-3,"crafting_table")]
    # Light every upper landing; floors remain public architecture, not rental units.
    for y in range(71,h,5):r.append(setb(b-2,y,d-2,"sea_lantern"))
    return r
def geometry(id,b):
    x,X,z,Z=b; w=zone(x+32,z+16); wall,glass,roof=PALETTE[w]
    r=[fill(x,64,z,X,64,Z,"deepslate_tiles")]
    # Each tile has orthogonal connected avenues; skip intersections with old footprint.
    cx=x+32; cz=Z-31 if Z-z==31 else z+32
    # Partial strip: keep through movement open without placing housing against the V6 wall.
    r += [fill(cx-4,64,z,cx+4,64,Z,"gray_concrete")]
    if z+4<=cz<=Z-4:r += [fill(x,64,cz-4,X,64,cz+4,"gray_concrete")]
    for n in (48,):
        if x<=n-5 and n+5<=X:r.append(fill(n-5,64,z,n+5,64,Z,"gray_concrete"))
    for n in (96,144):
        if z<=n-5 and n+5<=Z:r.append(fill(x,64,n-5,X,64,n+5,"gray_concrete"))
    for p in range(z+6,Z-5,12):r.append(setb(cx,64,p,"yellow_concrete"))
    if Z-z==63:
        # Varied parcels: two opposite buildings, an open yard and a covered public stall.
        # Dedicated road shoulders at offsets 6 and 38 are reserved for landmarks/nodes.
        lots=[(x+8,x+23,z+9,z+23),(x+42,x+55,z+41,z+55),
              (x+8,x+23,z+41,z+55),(x+42,x+55,z+9,z+23)]
        n=int(id[1:3])+int(id[4:])
        for k,(a,b0,c,d) in enumerate(lots):
            if not clear_lot(a,b0,c,d):continue
            if k in (n%4,(n+1)%4):
                height=(85 if w=="corporate" else 80 if w=="residential" else 75)+(5 if n%3==0 else 0)
                r+=building(a,b0,c,d,wall,glass,roof,height)
            elif k==(n+2)%4:
                r += [fill(a,64,c,b0,64,d,roof),fill(a,65,c,a,68,c,wall),
                      fill(b0,65,c,b0,68,c,wall),fill(a,65,d,a,68,d,wall),
                      fill(b0,65,d,b0,68,d,wall),fill(a,69,c,b0,69,d,roof),
                      setb(a+1,68,c+1,"sea_lantern")]
            else:
                r += [fill(a,64,c,b0,64,d,"polished_andesite"),
                      fill(a+2,65,c+2,b0-2,65,c+2,"polished_deepslate"),
                      setb(a+2,66,c+2,"sea_lantern")]
                # Lower public chambers in industrial/sump sectors; ladder reaches ground.
                if w in ("sump","works") and n%3==0:
                    r += [fill(a,56,c,b0,56,d,wall),fill(a,57,c,a,63,d,wall),
                          fill(b0,57,c,b0,63,d,wall),fill(a,57,c,b0,63,c,wall),
                          fill(a,57,d,b0,63,d,wall),fill(a+1,57,c+3,a+1,64,c+3,"ladder[facing=east]"),
                          setb(a+2,59,c+4,"sea_lantern")]
        for u,v in [(x+26,z+26),(x+40,z+26),(x+26,z+40),(x+40,z+40)]:
            r += [fill(u,65,v,u,69,v,"polished_deepslate"),setb(u,70,v,"sea_lantern")]
    # Physical outer ring: retaining walls on west/south, concrete security wall elsewhere.
    if x==MIN_X:r.append(fill(x,55,z,x,77,Z,"deepslate_bricks"))
    if X==MAX_X:r.append(fill(X,55,z,X,77,Z,"gray_concrete"))
    if z==MIN_Z:r.append(fill(x,55,z,X,77,z,"gray_concrete"))
    if Z==MAX_Z:r.append(fill(x,55,Z,X,77,Z,"deepslate_bricks"))
    for gx,gz,ix,iz in GATES:
        if x<=gx<=X and z<=gz<=Z:
            if gx in (MIN_X,MAX_X):r.append(fill(gx,65,gz-4,gx,70,gz+4,"iron_bars"))
            else:r.append(fill(gx-4,65,gz,gx+4,70,gz,"iron_bars"))
            r += [sign(ix+(2 if gx in (MIN_X,MAX_X) else -3),65,iz+3,["MILITECH","CONTROL","ACCESO CERRADO","V7"]),setb(ix,68,iz+3,"sea_lantern")]
    for _,sx,sz,label,k in SITES:
        if x<=sx<=X and z<=sz<=Z:
            r += [sign(sx-6,65,sz+6,[label,"SECTOR V7","",""]),setb(sx-6,66,sz+6,"sea_lantern")]
    for sx,sz,k in NODES:
        if x<=sx<=X and z<=sz<=Z:r.append(setb(sx,65,sz,"raw_iron_block" if k=="scrap" else "redstone_block"))
    for sx,sz,k in EVENTS:
        if x<=sx<=X and z<=sz<=Z:r.append(setb(sx,65,sz,"lodestone"))
    r += [setb(x+1,55,z+1,"lodestone"),f"scoreboard players set {id} nd_metro 1"]
    return r
def make():
    files={}
    def put(name,lines):files[f"data/{NS}/function/{name}.mcfunction"]="\n".join(lines)+"\n"
    put("prepare",["scoreboard objectives add nd_metro dummy","scoreboard players set #ready nd_metro 1"])
    for id,b in TILES.items():
        put(id,[f"execute if function {NS}:check/{id} run function {NS}:build/{id}"])
        put("check/"+id,preflight(b))
        put("build/"+id,geometry(id,b))
    # Never open the inner border until every independent tile has been installed.
    ready=["execute unless dimension minecraft:overworld run return fail",
           "execute unless block 48 64 144 minecraft:lodestone run return fail"]
    ready += [f"execute unless score {id} nd_metro matches 1 run return fail" for id in TILES]
    ready += ["execute unless block 49 64 145 minecraft:gray_concrete run return fail"]
    for x,z,axis in INNER:
        ready += [f"execute unless loaded {x} 65 {z} run return fail",
                  f"execute unless block {x} 66 {z} minecraft:iron_bars run return fail"]
    ready += ["return 1"]
    put("finish", [f"execute if function {NS}:ready run function {NS}:connect"])
    put("ready",ready)
    con=[]
    for x,z,axis in INNER:
        if axis=="x":con.append(fill(x-2,65,z,x+2,69,z,"air"))
        else:con.append(fill(x,65,z-2,x,69,z+2,"air"))
    # Bridge the original west canal at the same Y as the approach, with safe retaining rails.
    # V6 already provides a crossing at Z95..97; keep that crossing intact.
    con += [setb(49,64,145,"emerald_block")]
    put("connect",con)
    files["pack.mcmeta"]=json.dumps({"pack":{"pack_format":48,"description":"NEON DISTRICT V7 staged metropolitan extension"}},indent=2)
    files["metro_layout.json"]=json.dumps({"bounds":[MIN_X,MAX_X,MIN_Z,MAX_Z],"area":1024*768,"tiles":TILES,
        "sites":SITES,"nodes":NODES,"events":EVENTS,"gates":GATES,"inner":INNER},indent=2,ensure_ascii=False)
    return files
def verify(files):
    assert len(TILES)==180
    area=sum((X-x+1)*(Z-z+1) for x,X,z,Z in TILES.values())
    assert area+256*224==1024*768
    for x,X,z,Z in TILES.values():
        assert X-x==63 and Z-z in (31,63)
    def inside(x,z):return sum(a<=x<=b and c<=z<=d for a,b,c,d in TILES.values())==1
    for _,x,z,_,_ in SITES:assert inside(x,z)
    for x,z,_ in NODES+EVENTS:assert inside(x,z)
    assert len({(x,z) for x,z,_ in NODES+EVENTS})==len(NODES+EVENTS)
    assert all(len(v.splitlines())<65536 for v in files.values())
    assert not any("/load." in p or "/tick." in p for p in files)
    assert len([p for p in files if "/check/" in p])==len(TILES)
    return area
if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("--out",type=Path,default=Path("build/world/district-01-metro-v7.zip"))
    p.add_argument("--check",action="store_true")
    a=p.parse_args();files=make();area=verify(files)
    if not a.check:
        a.out.parent.mkdir(parents=True,exist_ok=True)
        with ZipFile(a.out,"w",ZIP_DEFLATED) as z:
            for name,value in sorted(files.items()):z.writestr(name,value)
        with ZipFile(a.out) as z:assert z.testzip() is None
    print(f"METRO_V7_STATIC_PASS tiles={len(TILES)} new_area={area} files={len(files)}")
