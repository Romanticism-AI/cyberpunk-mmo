"""Conservative cell-graph proxy for the four authored construction layers.

Assumes preflight empty terrain. Block types, not exact collision shapes, are
modeled; this is NOT a server bind, NPC pathfinder, or client test.
"""
from array import array
from collections import deque
from pathlib import Path
import re

X0,Y0,Z0=-64,46,0
W,H,D=256,64,224
LAYERS=("geometry","housing_geometry","frontier_geometry","urban_geometry")

def audit(root,atlas_path=None):
    names=["air"]
    ids={"air":0}
    cells=array("H",[0])*(W*H*D)
    def base(s):
        return s.removeprefix("minecraft:").split("{")[0].split("[")[0]
    def code(s):
        s=base(s)
        if s not in ids:
            ids[s]=len(names)
            names.append(s)
        return ids[s]
    def inside(x,y,z):
        return X0<=x<X0+W and Y0<=y<Y0+H and Z0<=z<Z0+D
    def idx(x,y,z):
        return ((y-Y0)*D+z-Z0)*W+x-X0
    def block(x,y,z):
        return names[cells[idx(x,y,z)]] if inside(x,y,z) else "outside"
    folder=root/"world/district_01/data/cyberspace_map/function"
    for layer in LAYERS:
        for line in (folder/(layer+".mcfunction")).read_text(encoding="utf-8").splitlines():
            if line.startswith(("# Drenaje Sur: sealed gravity catchment","# La Fosa: food cooperative","# Mercado: automated overnight ration locker")):
                retrofit_name="south_intake_retrofit" if line.startswith("# Drenaje Sur") else "fosa_cooperative_retrofit" if line.startswith("# La Fosa") else "night_locker_retrofit"
                retrofit=(folder/(retrofit_name+".mcfunction")).read_text(encoding="utf-8")
                after=(folder/"urban_geometry.mcfunction").read_text(encoding="utf-8").split(line,1)[1]
                if retrofit_name=="south_intake_retrofit":after=after.split("# La Fosa: food cooperative",1)[0]
                if retrofit_name=="fosa_cooperative_retrofit":after=after.split("# Mercado: automated overnight ration locker",1)[0]
                assert retrofit.split(line,1)[1].strip()==after.strip(),"Retrofit and new-world build differ"
                for guard in retrofit.split(line,1)[0].splitlines():
                    v=guard.split()
                    if v[:3]!=["execute","unless","block"]:continue
                    x,y,z=map(int,v[3:6])
                    assert block(x,y,z)==base(v[6]),f"Invalid retrofit preflight {(x,y,z)}: {block(x,y,z)}"
            words=line.split()
            if not words or words[0].startswith("#") or words[0]=="tellraw":continue
            if words[0]=="setblock":
                lo=hi=tuple(map(int,words[1:4]))
                new=code(words[4]);mode=words[-1] if words[-1] in ("keep","replace") else "replace"
                filt=None
            elif words[0]=="fill":
                a=tuple(map(int,words[1:4]));b=tuple(map(int,words[4:7]))
                lo=tuple(map(min,zip(a,b)));hi=tuple(map(max,zip(a,b)))
                new=code(words[7]);mode=words[8] if len(words)>8 else "replace"
                filt=code(words[9]) if mode=="replace" and len(words)>9 else None
            else:raise ValueError("Unsupported authored command: "+line)
            if mode not in ("keep","replace"):raise ValueError("Unsupported fill mode: "+line)
            for y in range(max(lo[1],Y0),min(hi[1],Y0+H-1)+1):
                for z in range(max(lo[2],Z0),min(hi[2],Z0+D-1)+1):
                    for x in range(max(lo[0],X0),min(hi[0],X0+W-1)+1):
                        i=idx(x,y,z);old=cells[i]
                        if mode=="keep" and old!=0:continue
                        if filt is not None and old!=filt:continue
                        cells[i]=new
    passable=[b in ("air","ladder","torch") or bool(re.search(r"(_carpet|_wall_sign|_sign|_torch|rail|button|pressure_plate)$",b)) for b in names]
    floor=[not passable[i] and not re.fullmatch(r"water|lava|chain|iron_bars|.*fence.*|.*_wall|.*_trapdoor|.*_door",b) for i,b in enumerate(names)]
    def free(x,y,z):
        return inside(x,y,z) and passable[cells[idx(x,y,z)]]
    def can(x,y,z):
        return inside(x,y-1,z) and inside(x,y+1,z) and free(x,y,z) and free(x,y+1,z) and (block(x,y,z)=="ladder" or floor[cells[idx(x,y-1,z)]])
    start=(48,65,96)
    assert can(*start), "District core obstructed"
    seen={start};queue=deque([start])
    def visit(pt):
        if pt not in seen:seen.add(pt);queue.append(pt)
    while queue:
        x,y,z=queue.popleft()
        for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
            for dy in (0,1,-1):
                a,b,c=x+dx,y+dy,z+dz
                if not can(a,b,c):continue
                if dy==1 and not free(x,y+2,z):continue
                if dy==-1 and not free(a,b+2,c):continue
                visit((a,b,c))
        for dy in (1,-1):
            b=y+dy
            if can(x,b,z) and "ladder" in (block(x,y,z),block(x,b,z)):visit((x,b,z))
    surface=sum(y==65 for x,y,z in seen)
    assert surface>=30000, f"Surface connectivity regression: {surface}"
    routines=(root/"paper/src/main/java/dev/cyberspace/paper/ResidentRoutine.java").read_text(encoding="utf-8")
    roles=re.findall(r'\b([A-Z_]+)\("[^"]*","[^"]*",(-?\d+),(\d+),(\d+),(-?\d+),(\d+),(\d+)\)',routines,re.M)
    assert len(roles)>=31, "Resident roster incomplete"
    # Walking residents use the public street floor only; general player
    # reachability through stairs or a restricted territory is insufficient.
    public={start};pending=deque([start])
    while pending:
        x,y,z=pending.popleft()
        for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
            p=(x+dx,y,z+dz)
            if p in public or (105<=p[0]<128 and 87<=p[2]<112) or not can(*p):continue
            public.add(p);pending.append(p)
    assert len(public)>=30000,"Public surface disconnected"
    for name,*v in roles:
        for point in (tuple(map(int,v[:3])),tuple(map(int,v[3:]))):
            assert point in seen, f"Unreachable {name}: {point}"
            if point[1]==65:assert point in public,f"Unreachable public resident route {name}: {point}"
    for p in ((84,65,160),(48,65,109),(43,65,77),(50,65,109),(59,65,77),(54,65,78)):
        assert p in public,f"Disconnected public custody endpoint: {p}"
    print(f"ND_PAPER_PUBLIC_STREET_PASS cells={len(public)}")
    waypoints={"sewer":(86,58,117),"deep":(79,50,116),"deep_exit":(89,58,120),"ladder":(90,65,121),"garden":(59,65,77),"food_delivery":(54,65,78),"market_delivery":(43,65,77),"ada":(50,65,109),"yard_exit":(102,65,97),"trauma":(55,65,83),"municipal_pickup":(84,65,160),"municipal_delivery":(48,65,109)}
    for point in ((88,50,116),(120,50,118),(113,50,113),(119,50,120)):
        assert block(*point)=="lodestone",f"Missing Blackwater console {point}"
    for point in ((89,50,116),(96,50,116),(102,50,119),(107,50,114),(112,50,116),(118,50,119),(119,50,118),(116,50,117),(113,50,114),(119,50,119)):
        assert point in seen,f"Unreachable Blackwater chamber {point}"
    for lamp in ((103,69,36),(104,69,36),(119,69,44),(93,90,55)):
        assert block(*lamp)=="redstone_lamp",f"Missing relay lamp {lamp}"
    for terminal,approach,material in (((106,65,38),(105,65,38),"lodestone"),((120,65,40),(120,65,41),"lodestone"),((95,80,54),(94,80,54),"lodestone"),((106,65,54),(106,65,55),"lectern")):
        assert block(*terminal)==material and approach in seen,f"Unreachable Relay Commons station {terminal}"
    for point in ((103,65,35),(103,65,49),(93,65,61),(91,70,53),(91,75,53),(94,80,54),(106,65,55)):
        assert point in seen,f"Unreachable Relay Commons route {point}"
    interiors={"blue_line":((50,65,26),(50,65,27)),"foundry":((85,65,159),(84,65,160)),"night_kitchen":((-12,65,73),(-12,65,74))}
    assert block(-10,65,73)=="barrel" and (-11,65,73) in public,"Unreachable night supply receiver"
    assert block(36,65,74)=="dispenser" and (37,65,74) in public and (37,65,75) in public,"Unreachable night locker"
    assert block(20,65,199)=="water_cauldron" and (20,65,200) in public,"Unreachable south intake"
    assert block(24,65,197)=="water" and block(24,67,197)=="iron_bars","South intake basin incomplete"
    for terminal,approach,material in (((-9,65,53),(-9,65,54),"composter"),((-7,65,53),(-7,65,54),"composter"),((-10,65,59),(-10,65,58),"smoker")):
        assert block(*terminal)==material and approach in public,f"Unreachable cooperative station {terminal}"
    for name,(terminal,approach) in interiors.items():
        assert block(*terminal)=="lodestone" and approach in seen,f"Unreachable interior {name}"
    for point in ((46,70,27),(46,75,27),(46,80,27)):
        assert point in seen,f"Unreachable Blue Line floor {point}"
    assert block(139,65,128)=="lodestone" and (139,65,129) in seen,"Unreachable water project depot"
    for point in ((36,65,80),(33,65,102)):
        assert block(*point)=="composter", f"Missing cleanup site: {point}"
        assert any((point[0]+dx,point[1],point[2]+dz) in seen for dx,dz in ((1,0),(-1,0),(0,1),(0,-1))),f"Unreachable cleanup: {point}"
    for x in (25,27,29,67,69,71):
        for z in (95,97):waypoints[f"patrol_{x}_{z}"]=(x,65,z)
    for name,point in waypoints.items():
        assert point in seen,f"Unreachable {name}: {point}"
    discovery=(root/"paper/src/main/java/dev/cyberspace/paper/DistrictDiscovery.java").read_text(encoding="utf-8")
    discoveries=re.findall(r'^\s*([A-Z_]+)\("[^"]*",(-?\d+),(\d+),(-?\d+),\d+,\d+,DistrictWayfinding',discovery,re.M)
    assert len(discoveries)==12,"Discovery roster incomplete"
    for name,*v in discoveries:
        x,y,z=map(int,v)
        assert (x,y,z) in seen and block(x,y-1,z)!="ladder",f"Unreachable discovery floor {name}"
    navigation=(root/"paper/src/main/java/dev/cyberspace/paper/DistrictWayfinding.java").read_text(encoding="utf-8")
    destinations=re.findall(r'^\s*([A-Z_]+)\("[^"]*",\s*(-?\d+),\s*(\d+),\s*(-?\d+)\)',navigation,re.M)
    assert len(destinations)>=33,"Navigation roster incomplete"
    for name,*v in destinations:
        x,y,z=map(int,v)
        assert any((x+dx,y+dy,z+dz) in seen for dx in range(-2,3) for dy in range(-2,3) for dz in range(-2,3) if dx*dx+dy*dy+dz*dz<=4),f"Unreachable destination {name}"
    for unit in range(5,21):
        if unit<=8:
            x=7 if unit%2 else 19;y=75 if unit<=6 else 80
            bed=(x,y,69);barrel=(x+2,y,68);door=(10 if x==7 else 20,y,77)
        else:
            i=unit-9;x=4 if i<6 else 34;n=i%6;y=75+5*(n//2);west=n%2==0
            bed=(x+(4 if west else 19),y,49);barrel=(x+(6 if west else 17),y,48);door=(x+(10 if west else 13),y,56)
        assert door in seen, f"Unreachable housing {unit}: {door}"
        assert block(*bed)=="cyan_bed" and block(bed[0],bed[1],bed[2]-1)=="cyan_bed",f"Missing bed {unit}"
        assert block(*barrel)=="barrel",f"Missing stash {unit}"
    if atlas_path is not None:
        from map_atlas import build
        build(root,atlas_path,block,can,seen,(X0,Y0,Z0,W,H,D),names)
    print(f"ND_PAPER_CONNECTIVITY_PASS cells={len(seen)} surface={surface} resident_points={len(roles)*2} homes=16 waypoints={len(waypoints)}")

if __name__=="__main__":
    audit(Path(__file__).resolve().parent.parent)
