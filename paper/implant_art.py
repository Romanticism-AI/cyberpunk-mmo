"""Original cybernetic device models. Separate exterior overlays from internal devices."""
from equipment_art import png,FACES
import re
PARTS=["arm_r1","leg_r1","eye_scrap","hands_civil","os_deck","arm_r2","leg_r2","hands_scrap","skeleton_mil","os_scrap","os_mil","circulatory_chem"]
COLORS={"steel":(100,115,125),"dark":(31,39,47),"amber":(206,145,61),"cyan":(47,186,179),"white":(202,214,211),"violet":(155,86,192),"red":(185,53,69)}
MODELS=[
[(5,1,5,11,15,11,"steel"),(4,9,4,12,13,12,"dark"),(4,2,6,12,5,10,"amber"),(7,5,4,9,12,5,"amber")],
[(5,1,5,11,15,11,"steel"),(4,1,3,12,4,12,"dark"),(4,7,4,12,10,12,"cyan"),(6,10,4,10,14,5,"white")],
[(3,5,5,13,11,11,"dark"),(4,6,4,12,10,5,"amber"),(6,7,3,10,9,4,"cyan")],
[(4,4,5,12,11,11,"steel"),(4,1,5,6,5,8,"white"),(7,1,5,9,5,8,"white"),(10,1,5,12,5,8,"white"),(3,6,5,5,10,8,"cyan")],
[(3,4,3,13,12,13,"dark"),(4,5,2,12,11,3,"steel"),(5,7,1,11,10,2,"cyan"),(4,3,6,6,4,10,"white")],
[(4,1,4,12,15,12,"steel"),(3,9,3,13,13,13,"dark"),(3,3,5,5,12,11,"amber"),(11,3,5,13,12,11,"amber"),(5,5,3,11,8,4,"white")],
[(4,1,4,12,15,12,"steel"),(3,1,2,13,4,13,"dark"),(3,6,4,13,9,12,"amber"),(5,10,3,11,13,5,"white")],
[(3,4,4,13,12,12,"dark"),(3,1,4,6,5,8,"steel"),(7,1,4,10,5,8,"steel"),(11,1,4,13,5,8,"steel"),(4,9,3,12,12,4,"amber")],
[(6,1,6,10,15,10,"steel"),(2,3,5,14,5,11,"dark"),(2,7,5,14,9,11,"steel"),(2,11,5,14,13,11,"white")],
[(3,3,3,13,13,13,"dark"),(4,5,2,12,10,3,"amber"),(5,6,1,11,9,2,"white"),(3,11,6,13,14,10,"steel")],
[(2,4,4,14,12,12,"steel"),(4,2,5,12,4,11,"dark"),(5,6,3,11,10,4,"white"),(3,6,3,4,10,4,"cyan")],
[(4,3,4,12,13,12,"dark"),(5,4,3,11,12,4,"violet"),(6,5,2,10,11,3,"red"),(3,9,6,5,14,10,"steel"),(11,2,6,13,8,10,"steel")]]
def append_implants(out,overrides,js,root):
    clinic=(root/"src/main/java/dev/cyberspace/paper/Clinic.java").read_text(encoding="utf-8")
    assert PARTS==re.findall(r'"([^"]+)"',re.search(r'AVAILABLE=List.of\((.*?)\);',clinic).group(1))
    java=(root/"src/main/java/dev/cyberspace/paper/ImplantArt.java").read_text(encoding="utf-8")
    for k,rgb in COLORS.items():out["assets/cyberspace/textures/item/implants/"+k+".png"]=png(rgb)
    for i,(name,boxes) in enumerate(zip(PARTS,MODELS)):
        mid=725001+i
        assert f'case "{name}" -> {mid};' in java
        elements=[]
        for x,y,z,X,Y,Z,t in boxes:
            assert 0<=x<X<=16 and 0<=y<Y<=16 and 0<=z<Z<=16 and t in COLORS
            elements.append({"from":[x,y,z],"to":[X,Y,Z],"faces":{face:{"texture":"#"+t} for face in FACES}})
        out["assets/cyberspace/models/item/implants/"+name+".json"]=js({"parent":"minecraft:block/block","textures":{k:"cyberspace:item/implants/"+k for k in COLORS},"elements":elements,"display":{"fixed":{"scale":[1,1,1]},"gui":{"rotation":[25,40,0],"scale":[.9,.9,.9]}}})
        overrides.append({"predicate":{"custom_model_data":mid},"model":"cyberspace:item/implants/"+name})
