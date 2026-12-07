"""Staged installer used only by the disposable dedicated alpha smoke.
Uses its existing local server console; no remote RCON, account or production save.
"""
import json
import re
import time
from zipfile import ZipFile

def load_contract(pack):
    with ZipFile(pack) as z:
        layout=json.loads(z.read("metro_layout.json"))
    if layout["bounds"]!=[-448,575,-256,511] or len(layout["tiles"])!=180:
        raise ValueError("Expected V7 generated pack")
    return layout

def chunk(x,z):
    return (x//16*16,z//16*16)

def wait_chunks(console,points,timeout=120):
    points=sorted(set(chunk(x,z) for x,z in points))
    predicate="execute "+" ".join(f"if loaded {x} 64 {z}" for x,z in points)
    deadline=time.monotonic()+timeout
    while time.monotonic()<deadline:
        console.send(predicate+" run say ND_METRO_CHUNKS_READY")
        console.send("say ND_METRO_CHUNKS_CHECKED")
        outcome=console.expect(re.compile(r"(ND_METRO_CHUNKS_READY|ND_METRO_CHUNKS_CHECKED)$"),30).group(1)
        if outcome=="ND_METRO_CHUNKS_READY":
            console.expect(re.compile(r"ND_METRO_CHUNKS_CHECKED$"),30)
            return
        time.sleep(.25)
    raise RuntimeError("Metro chunks did not load")

def activation_points(layout):
    points=[(48,144),(49,145)]
    points.extend((x,z) for _,x,z,_,_ in layout["sites"])
    points.extend((x,z) for x,z,_ in layout.get("subzones",[])+layout.get("streets",[]))
    if "clinic_bench" in layout:
        x,z=layout["clinic_bench"];points.extend([(x,z),(x,z+1)])
    for x,z in layout.get("capital_frames",[]):points.extend((u,v) for u in (x-1,x,x+1) for v in (z-1,z,z+2))
    points.extend((x,z) for x,z,_ in layout["nodes"]+layout["events"]+layout["services"]+layout.get("freight",[])+layout.get("utilities",[]))
    points.extend((x,z+1) for x,z,_ in layout.get("freight",[])+layout.get("utilities",[]))
    for key in ("underpass","east_underpass"):
        if key in layout:
            west,east,z=layout[key];points.extend((x,v) for x in range(west-1,east+2) for v in (z-2,z,z+2))
    for x,z,X,Z in layout["staff"]+layout["patrols"]:points.extend([(x,z),(X,Z)])
    for _,bx,by,bz,sx,sy,sz,ex,ey,ez in layout["housing"]:
        points.extend([(bx,bz),(sx,sz),(ex,ez)])
    points.extend((x,z) for x,z,_ in layout["inner"])
    for x,z,ix,iz in layout["gates"]:points.extend([(x,z),(ix,iz)])
    return sorted(set(chunk(x,z) for x,z in points))

def load_activation(console,layout):
    points=activation_points(layout)
    for x,z in points:console.send(f"forceload add {x} {z}")
    wait_chunks(console,points)

def verify(console):
    console.send("district metro_verify_closed")
    result=console.expect(re.compile(r"ND_METRO_(?:PASS |FAIL: ).*$"),45).group()
    if result!="ND_METRO_PASS sites=9 nodes=24 events=3 gates=4":
        raise RuntimeError(result)
    print(result,flush=True)

def install(console,layout):
    # Caller already bound the fresh V6 alpha with all installation chunks held.
    console.send("execute positioned 48 65 96 run district metro_prepare")
    console.expect(re.compile(r"V7 · Instalación en curso\."),30)
    console.send("function cyberspace_metro:prepare")
    console.barrier("metro_prepared")
    # No other tickets exist in this disposable server. Do not use on a live save.
    console.send("forceload remove all")
    console.send("forceload add 48 144")
    for i,(id,(x,X,z,Z)) in enumerate(layout["tiles"].items(),1):
        console.send(f"forceload add {x} {z} {X} {Z}")
        points=[(u,v) for u in range(x,X+1,16) for v in range(z,Z+1,16)]
        wait_chunks(console,points+[(48,144)])
        console.send(f"function cyberspace_metro:{id}")
        console.send(f"execute if score {id} nd_metro matches 1 if block {x+1} 55 {z+1} minecraft:lodestone run say ND_METRO_TILE_OK_{id}")
        console.send(f"say ND_METRO_TILE_CHECKED_{id}")
        result=console.expect(re.compile(rf"ND_METRO_TILE_(OK|CHECKED)_{id}$"),120).group(1)
        if result!="OK":raise RuntimeError("Failed tile: "+id)
        console.expect(re.compile(rf"ND_METRO_TILE_CHECKED_{id}$"),30)
        console.send(f"forceload remove {x} {z} {X} {Z}")
        if i%20==0:print(f"ND_METRO_TILE_BATCH {i}/180",flush=True)
    load_activation(console,layout)
    console.send("function cyberspace_metro:finish")
    console.send("execute if block 49 64 145 minecraft:emerald_block run say ND_METRO_FINISH_OK")
    console.expect(re.compile(r"ND_METRO_FINISH_OK$"),120)
    console.send("execute positioned 48 65 96 run district metro_activate")
    console.expect(re.compile(r"V7 · 9 sectores, 24 nodos y 3 turnos vinculados\."),60)
    verify(console)
    # Reacquire the original ring for the canonical closed snapshot, then caller removes all.
    console.send("forceload add -64 0 191 223")
    console.wait_chunks()
