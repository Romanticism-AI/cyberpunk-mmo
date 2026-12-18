"""Original 16px resource sprites with 32px legibility and distinct lot markers.

Silhouettes and highlight/shadow placement are explicitly authored. Only
quality, tier and retail markers reuse a family silhouette. No external art,
native inventory stack or gameplay metadata is embedded in these models.
"""
import re,struct,zlib

P={
    "o":(28,34,43,255),"d":(53,65,75,255),"m":(94,112,125,255),"l":(164,187,194,255),"h":(226,237,234,255),
    "r":(116,58,44,255),"R":(173,91,54,255),"a":(235,163,58,255),"A":(255,217,113,255),
    "g":(38,80,69,255),"G":(71,150,94,255),"n":(139,213,112,255),"N":(209,246,151,255),
    "b":(34,70,111,255),"B":(43,130,175,255),"c":(69,205,215,255),"C":(178,245,241,255),
    "v":(75,45,105,255),"V":(139,80,172,255),"p":(220,151,222,255),
    "s":(93,51,57,255),"S":(168,87,91,255),"f":(231,151,132,255),
    "w":(105,84,62,255),"W":(165,133,88,255),"e":(222,197,145,255),"E":(249,232,188,255),
    "t":(0,0,0,0)
}
class Sprite:
    def __init__(self):self.a=[["t"]*16 for _ in range(16)]
    def dot(self,x,y,k):
        if 0<=x<16 and 0<=y<16:self.a[y][x]=k
    def rect(self,x,y,X,Y,k):
        for j in range(y,Y+1):
            for i in range(x,X+1):self.dot(i,j,k)
    def poly(self,points,k):
        for y in range(16):
            for x in range(16):
                inside=False
                for (a,b),(c,d) in zip(points,points[1:]+points[:1]):
                    if (b>y+.5)!=(d>y+.5) and x+.5<(c-a)*(y+.5-b)/(d-b)+a:inside=not inside
                if inside:self.dot(x,y,k)
    def outline(self):
        old=[row[:] for row in self.a]
        for y in range(16):
            for x in range(16):
                if old[y][x]!="t":continue
                if any(0<=x+dx<16 and 0<=y+dy<16 and old[y+dy][x+dx]!="t" for dx,dy in ((1,0),(-1,0),(0,1),(0,-1))):self.dot(x,y,"o")
    def shape(self,k,points):self.poly(points,k)
    def line(self,points,k):
        for x,y in points:self.dot(x,y,k)
def shard(tier):
    s=Sprite()
    s.poly([(2,7),(5,3),(12,3),(13,9),(9,13),(3,12)],"d" if tier==1 else "r" if tier==2 else "v")
    s.poly([(3,7),(6,4),(11,4),(12,8),(8,10),(3,10)],"m" if tier==1 else "R" if tier==2 else "V")
    s.poly([(6,4),(11,4),(11,6),(6,7)],"l")
    s.poly([(2,10),(7,11),(10,9),(14,10),(12,14),(5,14)],"d")
    s.line([(4,11),(5,11),(6,12),(7,12),(10,10),(11,10)],"m")
    s.rect(8,6,9,7,"o");s.dot(9,6,"h")
    if tier>1:
        s.line([(3,8),(4,7),(5,7),(6,6)],"a" if tier==2 else "p")
        s.rect(11,10,12,11,"l")
    return s
def circuit(tier):
    s=Sprite();s.poly([(3,3),(12,3),(13,5),(13,12),(10,14),(3,13),(2,10),(2,5)],"g" if tier<3 else "b")
    s.rect(4,4,11,11,"G" if tier<3 else "B")
    for x in (4,6,8,10):s.dot(x,2,"a");s.dot(x,14,"a")
    for y in (5,7,9,11):s.dot(1,y,"a");s.dot(14,y,"a")
    s.rect(5,6,9,10,"o");s.rect(6,7,8,9,"d");s.dot(6,7,"l")
    s.line([(3,5),(4,5),(5,5),(5,4),(9,5),(10,5),(10,6),(11,8),(12,8),(10,11),(10,12),(4,11),(4,12)],"n" if tier<3 else "c")
    s.rect(10,3,11,4,"e");s.rect(3,8,4,9,"l")
    if tier>1:s.rect(10,9,11,10,"V" if tier==3 else "a")
    return s
def bottle(liquid,tube=False):
    s=Sprite();s.rect(6,2,9,3,"l" if tube else "m");s.rect(7,4,8,5,"l")
    if tube:
        s.poly([(5,5),(11,5),(11,12),(9,14),(7,14),(5,12)],"b")
        s.rect(6,7,9,11,liquid);s.rect(7,12,8,12,liquid);s.rect(6,5,6,10,"C");s.dot(8,8,"h")
        s.rect(5,6,10,6,"m");s.rect(6,10,9,10,"e");s.dot(7,10,"o")
    else:
        s.poly([(7,4),(9,4),(9,6),(12,8),(12,13),(10,14),(6,14),(4,13),(4,8),(7,6)],"d")
        s.rect(5,8,10,12,"l" if liquid=="t" else liquid);s.rect(6,7,9,7,"C")
        s.rect(5,8,5,11,"h");s.rect(10,11,11,12,"b");s.line([(6,13),(7,13),(8,13),(9,13)],"m")
        if liquid!="t":s.line([(7,9),(8,9),(9,9)],"C" if liquid=="B" else "e")
    return s
def rat():
    s=Sprite();s.poly([(3,6),(6,4),(11,5),(13,8),(11,12),(5,12),(3,10)],"w")
    s.poly([(3,7),(2,8),(2,10),(5,10),(6,7),(5,5)],"W");s.rect(3,5,4,6,"s");s.dot(3,5,"f")
    s.line([(12,10),(13,11),(13,12),(12,13),(10,13)],"S")
    s.rect(5,11,6,12,"s");s.rect(9,11,10,12,"s");s.dot(3,8,"o");s.dot(2,9,"f")
    s.line([(6,5),(7,5),(8,5),(9,6),(10,6)],"W");return s
def bat():
    s=Sprite();s.poly([(1,3),(5,5),(7,6),(9,6),(11,4),(15,3),(14,8),(12,7),(11,11),(9,10),(8,13),(6,11),(4,10),(3,8),(1,8)],"v")
    s.poly([(2,4),(6,7),(6,9),(3,6)],"V");s.poly([(14,4),(10,7),(10,9),(13,6)],"V")
    s.rect(7,5,8,11,"w");s.rect(6,4,6,6,"w");s.rect(9,4,9,6,"w");s.dot(7,6,"f");s.dot(8,6,"f");return s
def pile(kind):
    s=Sprite();dark,mid,light=("w","W","e") if kind=="dung" else ("d","m","e") if kind=="dirty" else ("w","e","E") if kind=="clean" else ("g","G","n")
    s.poly([(2,12),(3,9),(6,8),(7,5),(10,6),(11,9),(13,10),(14,13),(3,14)],dark)
    s.poly([(3,10),(7,9),(8,6),(10,7),(11,10),(13,11),(12,12),(4,12)],mid)
    s.line([(7,7),(8,7),(9,8),(4,10),(6,10),(11,10),(12,11),(8,12)],light)
    if kind=="substrate":s.rect(8,4,9,5,"N");s.dot(6,8,"n");s.dot(11,7,"G")
    return s
def meat(mutant):
    s=Sprite();s.poly([(4,4),(9,3),(13,6),(13,10),(9,13),(4,12),(2,9)],"g" if mutant else "s")
    s.poly([(4,5),(9,4),(12,7),(11,10),(8,11),(4,10)],"G" if mutant else "S")
    s.poly([(5,5),(8,4),(10,6),(8,8),(5,7)],"n" if mutant else "f")
    s.rect(8,10,10,11,"e");s.rect(10,11,12,12,"E");s.dot(12,12,"w");return s
def seed(grain):
    s=Sprite()
    for x,y in [(4,5),(8,4),(10,8),(6,10),(3,9),(11,12)]:
        s.poly([(x,y),(x+2,y-1),(x+3,y+1),(x+2,y+3),(x,y+2)],"W" if grain else "w")
        s.dot(x+1,y,"e" if grain else "G")
    return s
def beet():
    s=Sprite();s.poly([(4,6),(11,6),(13,9),(11,12),(8,14),(5,12),(3,9)],"s")
    s.poly([(5,7),(10,7),(11,9),(9,11),(5,10)],"S");s.line([(5,7),(6,7),(7,8)],"f")
    s.poly([(7,6),(4,4),(3,1),(6,2),(8,5),(9,2),(12,1),(12,4),(9,6)],"g")
    s.line([(4,2),(5,3),(6,4),(11,2),(10,3),(9,4)],"n");return s
def grain(fortified):
    s=Sprite();s.line([(5,14),(6,13),(7,12),(8,11),(9,10),(10,9),(11,8),(12,7)],"w")
    for x,y in [(4,10),(5,7),(6,4),(8,2),(9,6),(11,4),(11,8)]:
        s.poly([(x,y),(x+2,y-1),(x+3,y+1),(x+2,y+3),(x,y+2)],"W" if not fortified else "g")
        s.dot(x+1,y,"E" if not fortified else "n");s.dot(x+2,y+1,"e")
    return s
def flour():
    s=Sprite();s.poly([(5,3),(10,3),(10,5),(13,8),(12,13),(10,14),(5,14),(3,12),(3,8),(6,5)],"w")
    s.poly([(5,6),(10,6),(12,9),(11,12),(5,12),(4,9)],"e")
    s.rect(6,4,9,4,"a");s.rect(6,8,9,11,"W");s.line([(7,8),(8,8),(8,9),(7,10),(8,11)],"E");return s
def packed_ration():
    # Folded thermal wrapper with a visible pressed-protein bar and municipal seal.
    s=Sprite()
    s.poly([(2,5),(5,3),(13,3),(14,5),(14,11),(11,13),(3,13),(1,10)],"d")
    s.poly([(3,5),(12,4),(13,6),(12,10),(10,12),(3,11)],"w")
    s.poly([(4,6),(11,5),(12,7),(10,9),(4,10)],"R")
    s.line([(5,6),(6,6),(7,6),(8,5),(9,5)],"a")
    s.poly([(2,5),(4,4),(5,11),(3,12),(1,10)],"l")
    s.poly([(10,4),(13,3),(14,5),(14,11),(11,13),(10,9)],"m")
    s.rect(10,7,12,9,"e");s.rect(11,7,11,9,"g");s.dot(12,8,"n")
    s.line([(4,12),(6,12),(8,12),(10,12)],"h")
    return s
def cell(kind):
    s=Sprite();s.poly([(4,4),(6,2),(10,2),(12,4),(12,12),(10,14),(6,14),(4,12)],"d")
    s.rect(5,4,10,11,"m");s.rect(6,5,9,10,{"effort":"G","kinetic":"a","pulse":"V"}[kind]);s.rect(6,5,6,9,"h")
    s.rect(6,2,9,3,"l");s.rect(6,12,9,13,"o")
    s.line([(8,5),(7,7),(8,7),(7,9),(8,10)],"N" if kind=="effort" else "A" if kind=="kinetic" else "p")
    return s
def decode(key):
    retail=key.endswith("_retail")
    k=key.removesuffix("_retail")
    m=re.fullmatch(r"(scrap|component|substrate)_t([23])_g([123])",k)
    if m:return m[1],int(m[2]),int(m[3]),retail
    m=re.fullmatch(r"(beet|grain|fortified|flour)([123])",k)
    if m:return m[1],1,int(m[2]),retail
    if k in ("serum_t2","serum_t3"):return "serum",int(k[-1]),0,retail
    return k,1,0,retail
def sprite(kind,tier):
    if kind=="scrap":return shard(tier)
    if kind=="component":return circuit(tier)
    if kind in ("substrate","rat_dung","guano_dirty","guano_clean"):
        return pile({"substrate":"substrate","rat_dung":"dung","guano_dirty":"dirty","guano_clean":"clean"}[kind])
    if kind in ("bottle","raw_water","clean_water","serum"):
        return bottle({"bottle":"t","raw_water":"G","clean_water":"B","serum":{1:"n",2:"c",3:"p"}[tier]}[kind],kind=="serum")
    if kind=="rat_body":return rat()
    if kind=="bat_body":return bat()
    if kind in ("bat_meat","mutant_meat"):return meat(kind=="mutant_meat")
    if kind in ("seed","grain_seed"):return seed(kind=="grain_seed")
    if kind=="beet":return beet()
    if kind in ("grain","fortified"):return grain(kind=="fortified")
    if kind=="flour":return flour()
    if kind=="packed_ration":return packed_ration()
    if kind in ("effort_cell","kinetic_charge","pulse_cell"):return cell(kind.split("_")[0])
    raise ValueError("Unknown material family: "+kind)
def png32(s,tier,grade,retail):
    s.outline()
    a=[[P[s.a[y//2][x//2]] for x in range(32)] for y in range(32)]
    def rect(x,y,X,Y,k):
        for j in range(y,Y+1):
            for i in range(x,X+1):a[j][i]=P[k]
    # Tier bars and quality dots occupy only the lower corners; retail seal is amber.
    if tier>1:
        rect(0,25,7,31,"o")
        for n in range(tier):rect(1+2*n,27,2+2*n,30,"c" if tier==2 else "p")
    if grade:
        rect(22,25,31,31,"o")
        for n in range(grade):rect(23+3*n,27,24+3*n,29,"l" if grade==1 else "c" if grade==2 else "A")
    if retail:
        rect(25,0,31,6,"o");rect(26,1,30,5,"a");rect(27,2,29,4,"d");a[2][27]=P["A"]
    raw=b"".join(b"\0"+bytes(c for pixel in row for c in pixel) for row in a)
    def chunk(k,d):return struct.pack(">I",len(d))+k+d+struct.pack(">I",zlib.crc32(k+d)&0xffffffff)
    return b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",32,32,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw,9))+chunk(b"IEND",b"")
def append_materials(out,overrides,js,root):
    java=(root/"src/main/java/dev/cyberspace/paper/MaterialArt.java").read_text(encoding="utf-8")
    keys=re.findall(r'"([a-z0-9_]+)"',java)
    assert len(keys)==65 and len(set(keys))==65 and "FIRST=727001,LAST=727065" in java
    textures=set()
    for i,key in enumerate(keys):
        mid=727001+i
        kind,tier,grade,retail=decode(key)
        image=png32(sprite(kind,tier),tier,grade,retail)
        assert image not in textures, "Duplicate resource icon "+key
        textures.add(image)
        out["assets/cyberspace/textures/item/materials/"+key+".png"]=image
        out["assets/cyberspace/models/item/materials/"+key+".json"]=js({"parent":"minecraft:item/generated","textures":{"layer0":"cyberspace:item/materials/"+key}})
        overrides.append({"predicate":{"custom_model_data":mid},"model":"cyberspace:item/materials/"+key})
