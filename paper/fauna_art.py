"""Original stylized biological models; no upstream textures or game code."""
from equipment_art import png,FACES

PALETTE={"fur":(84,72,64),"belly":(128,107,90),"nose":(162,96,94),"eye":(34,24,29),
         "mutant":(72,91,73),"spine":(112,146,96),"glow":(166,227,79),
         "spore":(186,172,73),"sac":(101,128,61),"wing":(56,46,67),"dung":(72,46,29),"guano":(125,118,103)}
# Local coordinates. The living rat and mutant face negative Z.
RAT=[
 (4,4,5,12,10,13,"fur"),(5,3,6,11,5,12,"belly"),(5,5,1,11,10,6,"fur"),
 (6,5,0,10,8,2,"nose"),(4,9,2,6,12,5,"nose"),(10,9,2,12,12,5,"nose"),
 (4,8,3,5,9,4,"eye"),(11,8,3,12,9,4,"eye"),
 (4,2,5,6,5,8,"fur"),(10,2,5,12,5,8,"fur"),(4,2,10,6,5,13,"fur"),(10,2,10,12,5,13,"fur"),
 (7,4,12,9,6,16,"nose")]
MUTANT=[
 (3,3,4,13,11,13,"mutant"),(4,4,0,12,10,6,"mutant"),(5,4,0,11,7,2,"belly"),
 (3,7,2,4,9,4,"glow"),(12,7,2,13,9,4,"glow"),(5,10,3,7,13,6,"spine"),
 (9,10,3,11,13,6,"spine"),(6,10,6,10,14,8,"spine"),(6,10,9,10,13,11,"spine"),
 (3,1,4,6,4,7,"fur"),(10,1,4,13,4,7,"fur"),(3,1,10,6,4,13,"fur"),(10,1,10,13,4,13,"fur"),
 (6,3,12,10,6,16,"mutant")]
MODELS=[
 ("RAT",722001,"rat",RAT),
 ("MUTANT",722002,"mutant",MUTANT),
 ("DUNG",722003,"dung",[(4,5,5,9,8,9,"dung"),(8,5,8,13,7,12,"dung"),(6,7,6,10,9,10,"fur")]),
 ("GUANO",722004,"guano",[(3,5,4,12,7,13,"guano"),(5,7,6,10,9,11,"belly"),(9,6,9,13,8,12,"guano")]),
 ("BAT_BODY",722005,"bat_body",[(6,6,4,10,9,11,"fur"),(6,6,2,10,10,5,"fur"),
     (5,8,2,7,11,4,"nose"),(9,8,2,11,11,4,"nose"),(1,6,5,6,7,10,"wing"),
     (10,6,5,15,7,10,"wing"),(2,6,9,6,7,13,"wing"),(10,6,9,14,7,13,"wing")]),
 ("MUTANT_BODY",722006,"mutant_body",[(3,5,3,13,9,13,"mutant"),(4,5,0,12,8,5,"mutant"),
     (2,5,4,5,7,8,"fur"),(11,5,4,14,7,8,"fur"),(2,5,9,5,7,13,"fur"),(11,5,9,14,7,13,"fur"),
     (6,9,6,10,12,8,"spine"),(6,8,9,10,11,11,"spine"),(6,5,12,10,7,16,"mutant")])
]
# BW-03: fixed biotech scrubber, roots around the metal frame, tank/core and
# ribbed armour. Warning and shield silhouettes differ, not just a recolour.
CORE=[(2,0,2,14,2,14,"fur"),(3,2,3,13,5,13,"mutant"),(4,5,4,12,11,12,"mutant"),
      (5,7,2,11,12,5,"spine"),(6,7,1,10,10,3,"glow"),(3,5,5,5,10,11,"spine"),
      (11,5,5,13,10,11,"spine"),(5,11,5,11,15,11,"wing"),(6,12,6,10,16,10,"glow"),
      (1,1,4,5,3,7,"mutant"),(11,1,9,15,3,12,"mutant"),(4,1,11,7,3,15,"mutant")]
MODELS.extend([
 ("BW_CORE",722007,"bw_core",CORE),
 ("BW_SHIELDED",722008,"bw_shielded",CORE+[(2,4,2,4,13,14,"wing"),(12,4,2,14,13,14,"wing"),(4,4,2,12,7,4,"wing"),(4,10,2,12,13,4,"wing")]),
 ("BW_WARNING",722009,"bw_warning",CORE+[(1,8,4,3,12,12,"spine"),(13,8,4,15,12,12,"spine"),(3,11,2,5,15,5,"glow"),(11,11,2,13,15,5,"glow")]),
 ("SPORE_MUTANT",722010,"spore_mutant",[(3,3,4,13,9,13,"mutant"),(4,4,0,12,9,6,"mutant"),(5,4,0,11,6,2,"belly"),(3,7,2,4,9,4,"spore"),(12,7,2,13,9,4,"spore"),(2,8,5,7,13,10,"sac"),(9,8,5,14,13,10,"sac"),(3,12,6,6,14,9,"spore"),(10,12,6,13,14,9,"spore"),(6,9,9,10,15,14,"sac"),(7,14,10,9,16,13,"spore"),(3,1,4,6,4,7,"fur"),(10,1,4,13,4,7,"fur"),(3,1,10,6,4,13,"fur"),(10,1,10,13,4,13,"fur"),(6,3,12,10,6,16,"mutant")])
])
def append_fauna(out,overrides,js,root):
    java=(root/"src/main/java/dev/cyberspace/paper/FaunaArt.java").read_text(encoding="utf-8")
    for key,rgb in PALETTE.items():out["assets/cyberspace/textures/item/fauna/"+key+".png"]=png(rgb)
    for constant,mid,name,boxes in MODELS:
        assert f"{constant}={mid}" in java
        elements=[]
        for x,y,z,X,Y,Z,t in boxes:
            assert 0<=x<X<=16 and 0<=y<Y<=16 and 0<=z<Z<=16 and t in PALETTE
            elements.append({"from":[x,y,z],"to":[X,Y,Z],"faces":{face:{"texture":"#"+t} for face in FACES}})
        out["assets/cyberspace/models/item/fauna/"+name+".json"]=js({"parent":"minecraft:block/block",
            "textures":{k:"cyberspace:item/fauna/"+k for k in PALETTE},"elements":elements,
            "display":{"fixed":{"scale":[1,1,1]},"gui":{"rotation":[30,145,0],"scale":[.85,.85,.85]}}})
        overrides.append({"predicate":{"custom_model_data":mid},"model":"cyberspace:item/fauna/"+name})
    assert len({row[1] for row in MODELS})==10
