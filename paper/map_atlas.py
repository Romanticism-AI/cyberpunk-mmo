"""Offline map inspector from the canonical authored block array, not a world render."""
import json, os, re
from pathlib import Path

# Roof + exact feet-level cross sections. A passable cell uses its actual floor
# color; nonpassable cells show the obstructing block, not a fictitious room.
SLICES=[("roof","Roofs and heights",None),("ground","Street · Y65",65),
        ("floor70","Upper · Y70",70),("floor75","Upper · Y75",75),
        ("floor80","Upper · Y80",80),("floor85","Upper · Y85",85),
        ("sewer","U01 / U02 · Y58",58),("deep","Q03 · Y50",50)]
def palette(name):
    # Semantic material palettes, deliberately not a claim of vanilla texture rendering.
    if name=="air" or name=="outside":return "#172027"
    colors={"white":"#d9d9cf","light_gray":"#aab0b2","gray":"#777d83","black":"#343843",
            "brown":"#8c6451","red":"#b15849","orange":"#c88a4b","yellow":"#d6b55a",
            "lime":"#98bc66","green":"#5c8c64","cyan":"#4d9ca4","light_blue":"#75b0ce",
            "blue":"#5278b1","purple":"#906bb1","magenta":"#ad72a5","pink":"#c28fa5"}
    if name=="water":return "#34677f"
    if name=="lava":return "#ce6839"
    if "copper" in name:return "#4e8b7e" if "oxidized" in name else "#6c9a84" if "weathered" in name else "#b18a67" if "exposed" in name else "#b9744b"
    if "deepslate" in name:return "#4d545e" if "polished" in name or "tile" in name else "#444b55"
    if "blackstone" in name:return "#45414c"
    if "stone_bricks" in name or "smooth_stone" in name or "andesite" in name:return "#909a9d"
    if name.startswith("raw_iron"):return "#b4997e"
    if name.startswith("redstone"):return "#b75951"
    if name=="lodestone":return "#e9b65c"
    if name=="lectern":return "#c49b59"
    if name=="sea_lantern" or name=="shroomlight":return "#e1e9ad"
    if "iron" in name or name in ("chain","observer","blast_furnace","smithing_table"):return "#9ba6ac"
    if "moss" in name or "leaves" in name or "grass" in name:return "#668a5d"
    if "dirt" in name or "farmland" in name:return "#8b7056"
    if "barrel" in name or "oak" in name or "wood" in name or "planks" in name or "bookshelf" in name:return "#a38867"
    if "brick" in name:return "#985a4d"
    if "terracotta" in name or "concrete" in name or "glass" in name or "wool" in name or "bed" in name or "carpet" in name:
        for key in sorted(colors,key=len,reverse=True):
            if name.startswith(key+"_"):return colors[key]
    if name=="ladder":return "#d0b57e"
    if "sign" in name:return "#bea16d"
    return "#707985"

def compress(entries):
    result=[]
    for item in entries:
        if result and result[-1][1:]==list(item):result[-1][0]+=1
        else:result.append([1,*item])
    return result

def expand_count(runs):
    return sum(r[0] for r in runs)

def build(root,output,block,can,seen,bounds,names):
    x0,y0,z0,w,h,d=bounds
    ids={name:i for i,name in enumerate(names)}
    layers=[]
    for key,label,level in SLICES:
        rows=[]
        for z in range(z0,z0+d):
            row=[]
            for x in range(x0,x0+w):
                if level is None:
                    top=next((y for y in range(y0+h-1,63,-1) if block(x,y,z)!="air"),64)
                    material=block(x,top,z)
                    row.append((ids[material],top,0,ids["air"]))
                else:
                    feet=block(x,level,z);walk=(x,level,z) in seen
                    material=block(x,level-1,z) if can(x,level,z) or feet=="air" else feet
                    row.append((ids[material],level-1 if material!=feet else level,int(walk),ids[feet]))
            runs=compress(row)
            assert expand_count(runs)==w
            rows.append(runs)
        layers.append({"id":key,"label":label,"level":level,"rows":rows})
    src=root/"paper/src/main/java/dev/cyberspace/paper"
    destinations=re.findall(r'^\s*([A-Z_]+)\("([^"]*)",\s*(-?\d+),\s*(\d+),\s*(-?\d+)\)',(src/"DistrictWayfinding.java").read_text(encoding="utf-8"),re.M)
    discoveries=re.findall(r'^\s*([A-Z_]+)\("([^"]*)",(-?\d+),(\d+),(-?\d+),\d+,\d+,DistrictWayfinding\.Destination\.[A-Z_]+,"([^"]*)"\)',(src/"DistrictDiscovery.java").read_text(encoding="utf-8"),re.M)
    markers=[{"id":key,"label":label,"x":int(x),"y":int(y),"z":int(z),"type":"service"} for key,label,x,y,z in destinations]
    markers.extend({"id":"atlas_"+key,"label":label,"x":int(x),"y":int(y),"z":int(z),"type":"discovery","lore":lore} for key,label,x,y,z,lore in discoveries)
    assert len(discoveries)==12 and len(destinations)>=32, (len(discoveries),len(destinations))
    assert len({m["id"] for m in markers})==len(markers)
    assert all(x0<=m["x"]<x0+w and z0<=m["z"]<z0+d for m in markers)
    commit=os.environ.get("GITHUB_SHA","local")
    if not re.fullmatch(r"local|[0-9a-f]{40}",commit):raise ValueError("Invalid source revision")
    data={"schema":1,"commit":commit,"x0":x0,"z0":z0,"width":w,"depth":d,"materials":[[n,palette(n)] for n in names],"layers":layers,"markers":markers,"reachable":len(seen)}
    template=(root/"paper/atlas_template.html").read_text(encoding="utf-8")
    assert template.count("__ATLAS_PAYLOAD__")==1
    payload=json.dumps(data,ensure_ascii=False,separators=(",",":")).replace("</","<\\/")
    output.parent.mkdir(parents=True,exist_ok=True)
    output.write_text(template.replace("__ATLAS_PAYLOAD__",payload),encoding="utf-8")
    assert output.stat().st_size>20000
    print(f"ND_PAPER_MAP_ATLAS_PASS layers={len(layers)} markers={len(markers)} cells={w*d} bytes={output.stat().st_size}")
