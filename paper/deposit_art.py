"""Original recovery deposit props: seven material/tier variants and depleted tray."""
from equipment_art import png,FACES
COLORS={"iron":(100,111,118),"rust":(134,71,48),"dark":(39,47,56),"amber":(196,143,54),"cyan":(34,177,169),"violet":(148,84,191),"substrate":(86,103,66)}
MODELS=[
("SCRAP1",724001,"scrap1",[(2,3,3,8,8,12,"rust"),(7,3,5,14,6,13,"iron"),(4,8,6,10,10,10,"dark")]),
("SCRAP2",724002,"scrap2",[(2,3,2,12,7,10,"iron"),(5,7,4,14,11,13,"iron"),(3,5,10,8,10,14,"rust"),(8,11,7,12,12,10,"amber")]),
("SCRAP3",724003,"scrap3",[(2,2,2,14,7,14,"dark"),(3,7,3,13,12,13,"iron"),(2,11,5,14,14,11,"iron"),(4,8,2,12,11,3,"amber")]),
("EL1",724004,"el1",[(2,4,3,14,6,13,"dark"),(4,6,5,8,9,9,"iron"),(10,6,5,13,8,12,"amber"),(4,6,10,9,7,12,"cyan")]),
("EL2",724005,"el2",[(2,3,2,14,6,14,"dark"),(4,6,4,12,8,12,"cyan"),(5,8,5,9,12,9,"iron"),(10,8,5,12,10,11,"amber")]),
("EL3",724006,"el3",[(2,3,2,14,7,14,"dark"),(3,7,3,13,9,13,"iron"),(5,9,5,11,14,11,"violet"),(4,9,4,5,13,12,"cyan"),(11,9,4,12,13,12,"cyan")]),
("SUB3",724007,"substrate3",[(2,3,3,14,6,13,"dark"),(4,6,4,12,11,12,"substrate"),(6,11,6,10,14,10,"substrate"),(3,7,6,5,10,10,"violet")]),
("EMPTY",724008,"empty",[(2,3,2,14,5,14,"dark"),(2,5,2,14,6,4,"iron"),(2,5,12,14,6,14,"iron"),(2,5,4,4,6,12,"iron"),(12,5,4,14,6,12,"iron")])]
def append_deposits(out,overrides,js,root):
    java=(root/"src/main/java/dev/cyberspace/paper/DepositDisplays.java").read_text(encoding="utf-8")
    for k,rgb in COLORS.items():out["assets/cyberspace/textures/item/deposits/"+k+".png"]=png(rgb)
    for constant,mid,name,boxes in MODELS:
        assert f"{constant}={mid}" in java
        elements=[]
        for x,y,z,X,Y,Z,t in boxes:
            assert 0<=x<X<=16 and 0<=y<Y<=16 and 0<=z<Z<=16 and t in COLORS
            elements.append({"from":[x,y,z],"to":[X,Y,Z],"faces":{face:{"texture":"#"+t} for face in FACES}})
        out["assets/cyberspace/models/item/deposits/"+name+".json"]=js({"parent":"minecraft:block/block","textures":{k:"cyberspace:item/deposits/"+k for k in COLORS},"elements":elements,"display":{"fixed":{"scale":[1,1,1]}}})
        overrides.append({"predicate":{"custom_model_data":mid},"model":"cyberspace:item/deposits/"+name})
