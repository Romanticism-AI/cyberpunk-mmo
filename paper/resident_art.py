"""Original district character silhouettes and three-frame walking poses."""
from equipment_art import png,FACES
import re

ROLES=["MARA","NELA","IVO","TARO","VERA","CLINIC","SIMA","LIO","ROOK","ADA","INES","RUI","NIKA","DANTE","GUARD_NORTH","GUARD_SOUTH","GUARD_EAST","GUARD_WEST","BRONCE","DRAZIC","COBRE","TIZA","SELENE","MORROW","AGUJA","VELO","TRAUMA","WATER_CLERK","DISPATCHER","NIGHT_COOK","CUSTOMS_CLERK"]
VARIANTS=[["fixer","violet","skin2",0],["market","amber","skin1",1],["food","cream","skin3",2],["mechanic","amber","skin2",3],["civic","teal","skin1",4],["clinic","teal","skin3",5],["worker","rust","skin3",6],["worker","green","skin1",7],["courier","amber","skin2",8],["courier","green","skin3",9],["civil","violet","skin1",10],["civil","blue","skin2",11],["civil","rust","skin3",12],["civil","green","skin1",13],["guard","amber","skin2",14],["guard","amber","skin1",15],["guard","amber","skin3",16],["guard","amber","skin2",17],["salvage","amber","skin3",18],["salvage","rust","skin1",19],["salvage","amber","skin2",20],["salvage","cream","skin3",21],["chemical","violet","skin1",22],["chemical","green","skin2",23],["chemical","violet","skin3",24],["chemical","teal","skin1",25],["trauma","red","skin2",26],["water_clerk","blue","skin1",27],["dispatcher","amber","skin3",28],["night_cook","cream","skin2",29],["customs_clerk","teal","skin1",30]]
COLORS={"dark":(30,34,43),"steel":(82,96,107),"cream":(199,190,155),"amber":(215,150,56),
"violet":(153,86,188),"teal":(36,171,163),"rust":(155,78,57),"green":(99,139,80),"blue":(73,113,168),
"red":(198,47,65),"skin1":(208,161,123),"skin2":(151,104,77),"skin3":(100,70,54),"hair":(44,32,31)}
def boxes(group,accent,skin,index,phase):
    step=0 if phase==0 else 2 if phase==1 else -2
    body=[(5,0,5+step,8,12,10+step,"dark"),(8,0,5-step,11,12,10-step,"dark"),
          (4,11,4,12,22,12,"steel"),(4,18,3,12,20,4,accent),
          (1,12,5-step,4,22,11-step,"steel"),(12,12,5+step,15,22,11+step,"steel"),
          (1,9,6-step,4,12,10-step,skin),(12,9,6+step,15,12,10+step,skin),
          (4,22,4,12,30,12,skin),(4,28,4,12,30,12,"hair"),
          (5,25,3,7,26,4,"dark"),(9,25,3,11,26,4,"dark"),
          (5,11,3,11,13,4,accent)]
    if group in ("guard","salvage","chemical","trauma"):
        body.extend([(3,18,4,5,22,12,accent),(11,18,4,13,22,12,accent),(3,28,3,13,31,13,"dark"),
                     (4,25,3,12,27,4,accent),(5,14,2,11,18,4,"dark")])
    elif group in ("clinic","food","mechanic"):
        body.extend([(5,13,3,11,18,4,accent),(5,21,5,11,22,11,accent)])
    elif group in ("courier","worker"):
        body.extend([(5,12,12,11,20,15,accent),(5,19,3,6,22,4,accent),(10,19,3,11,22,4,accent)])
    else:
        body.extend([(4,15,3,6,20,4,accent),(10,15,3,12,20,4,accent)])
    # Four job-specific outfits; different outer silhouettes and functional garments.
    if group=="water_clerk":
        body.extend([(3,11,3,5,22,12,"blue"),(11,11,3,13,22,12,"blue"),(4,12,12,12,23,13,"blue"),(6,18,2,10,20,3,"cream"),(4,29,4,12,31,12,"dark")])
    elif group=="dispatcher":
        body.extend([(3,15,3,6,22,13,"amber"),(10,15,3,13,22,13,"amber"),(3,28,3,13,30,13,"steel"),(4,30,4,12,32,12,"amber"),(6,12,1,10,15,4,"dark")])
    elif group=="night_cook":
        body.extend([(4,10,2,12,21,4,"cream"),(3,19,4,13,22,12,"red"),(4,28,3,12,31,12,"cream"),(5,31,4,11,32,11,"cream"),(6,14,1,10,16,2,"dark")])
    elif group=="customs_clerk":
        body.extend([(3,12,3,5,22,13,"dark"),(11,12,3,13,22,13,"dark"),(5,19,2,11,21,4,"teal"),(4,28,3,12,31,12,"dark"),(4,27,2,12,28,4,"teal"),(9,13,1,12,17,3,"cream")])
    # Identity badge varies by role rather than duplicating a faction model.
    for bit in range(5):
        if index & (1<<bit):body.append((5+bit,16,2,6+bit,17,3,accent))
    return body
def append_residents(out,overrides,js,root):
    java=(root/"src/main/java/dev/cyberspace/paper/ResidentArt.java").read_text(encoding="utf-8")
    routine=(root/"src/main/java/dev/cyberspace/paper/ResidentRoutine.java").read_text(encoding="utf-8")
    assert ROLES==re.findall(r'^\s*([A-Z_]+)\("[^"]*","[^"]*",-?\d+,',routine,re.M)
    for key,rgb in COLORS.items():out["assets/cyberspace/textures/item/residents/"+key+".png"]=png(rgb)
    for index,role in enumerate(ROLES):
        mid=723001+3*index
        assert f"case {role} -> {mid};" in java
        group,accent,skin,identity=VARIANTS[index]
        for phase in range(3):
            elements=[]
            for x,y,z,X,Y,Z,t in boxes(group,accent,skin,identity,phase):
                assert -16<=x<X<=32 and -16<=y<Y<=32 and -16<=z<Z<=32 and t in COLORS
                elements.append({"from":[x,y,z],"to":[X,Y,Z],"faces":{face:{"texture":"#"+t} for face in FACES}})
            name=role.lower()+"_"+str(phase)
            out["assets/cyberspace/models/item/residents/"+name+".json"]=js({"parent":"minecraft:block/block","textures":{k:"cyberspace:item/residents/"+k for k in COLORS},"elements":elements,"display":{"fixed":{"scale":[1,1,1]}}})
            overrides.append({"predicate":{"custom_model_data":mid+phase},"model":"cyberspace:item/residents/"+name})

    # Distinct unnamed hostile agents, not copies of named district residents.
    combat_java=(root/"src/main/java/dev/cyberspace/paper/CombatantArt.java").read_text(encoding="utf-8")
    for index,(name,group,accent,skin,mid) in enumerate([("enforcer","salvage","rust","skin3",726001),("pulse","chemical","violet","skin2",726004)]):
        assert str(mid) in combat_java
        for phase in range(3):
            body=boxes(group,accent,skin,29+index,phase if phase<2 else 0)
            if index==0:
                body.extend([(0,17,4,4,23,12,"dark"),(12,17,4,16,23,12,"dark"),(4,12,2,12,16,4,"rust"),(4,24,2,12,27,4,"steel")])
            else:
                body.extend([(5,13,12,11,22,16,"dark"),(6,15,16,10,20,18,"violet"),(3,25,2,13,27,4,"violet"),(11,12,3,14,18,5,"teal")])
            if phase==2:
                body=[b for b in body if b[:3] not in [(12,12,5),(12,9,6)]]
                body.extend([(12,17,1,15,22,8,"steel"),(12,17,-2,15,20,1,skin)])
            elements=[{"from":[x,y,z],"to":[X,Y,Z],"faces":{face:{"texture":"#"+t} for face in FACES}} for x,y,z,X,Y,Z,t in body]
            model=name+"_"+str(phase)
            out["assets/cyberspace/models/item/residents/"+model+".json"]=js({"parent":"minecraft:block/block","textures":{k:"cyberspace:item/residents/"+k for k in COLORS},"elements":elements,"display":{"fixed":{"scale":[1,1,1]}}})
            overrides.append({"predicate":{"custom_model_data":mid+phase},"model":"cyberspace:item/residents/"+model})
