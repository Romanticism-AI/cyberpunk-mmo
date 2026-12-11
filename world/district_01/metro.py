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
NODES=[(-282,358,"scrap"),(38,422,"scrap"),(-346,102,"scrap"),(38,-154,"scrap"),(-350,90,"scrap"),(-346,90,"scrap"),(-282,346,"scrap"),(-218,346,"scrap"),(38,410,"scrap"),(102,422,"scrap"),(358,282,"scrap"),(294,282,"scrap"),
       (486,38,"electronics"),(294,-154,"electronics"),(358,294,"electronics"),(-218,358,"electronics"),(486,26,"electronics"),(422,38,"electronics"),(422,26,"electronics"),(294,-166,"electronics"),(358,-154,"electronics"),(358,-166,"electronics"),(350,282,"electronics"),(38,-166,"electronics")]
TIER2=[(38,422,"scrap"),(102,422,"scrap"),(-218,346,"scrap"),(294,-154,"electronics"),(358,-154,"electronics"),(486,38,"electronics")]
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
def facility(id,a,b,c,d,wall,glass,roof):
    """A distinct public landmark within a reserved parcel; no fake economic machines."""
    if id=="reservoir":
        r=[fill(a,64,c,b,64,d,"prismarine_bricks")]
        for x in (a+1,b-5):
            r += [fill(x,65,c+2,x+4,72,d-2,"waxed_oxidized_cut_copper"),
                  fill(x+1,68,c+2,x+3,70,c+2,"cyan_stained_glass"),
                  fill(x+1,73,c+3,x+3,73,d-3,"dark_prismarine")]
        return r+[fill(a+3,74,c+4,b-3,74,c+4,"waxed_cut_copper")]
    if id=="exchange":
        r=[fill(a,64,c,b,64,d,"polished_andesite")]
        for x in (a,b):
            for z in (c,d):
                r.append(fill(x,65,z,x,70,z,wall))
        r += [fill(a,71,c,b,71,d,roof)]
        for z in range(c+2,d-1,4):
            r += [fill(a+2,65,z,a+5,65,z,"polished_andesite"),setb(a+2,68,z,"sea_lantern")]
        return r
    if id in ("waste","docks"):
        r=[fill(a,64,c,b,64,d,roof)]
        for i,x in enumerate(range(a+1,b-3,5)):
            material=("waxed_cut_copper","blue_terracotta","red_terracotta")[i%3] if id=="docks" else ("deepslate_bricks","iron_block","cut_copper")[i%3]
            r += [fill(x,65,c+1,x+3,68,d-2,material),fill(x+1,66,c+1,x+2,67,c+1,"iron_bars")]
            if i%2==0:r.append(fill(x,69,c+2,x+3,72,d-3,material))
        return r
    if id=="works":
        r=building(a,b,c,d,wall,glass,roof,80)
        r += [fill(a+2,81,c+2,a+3,89,c+3,"bricks"),fill(b-3,81,d-3,b-2,87,d-2,"polished_blackstone")]
        return r
    if id=="sump":
        # An open descent, with the first lower chamber accessible from the surface.
        r=[fill(a,56,c,b,56,d,"deepslate_bricks"),fill(a,57,c,a,64,d,"deepslate_bricks"),
           fill(b,57,c,b,64,d,"deepslate_bricks"),fill(a,57,c,b,64,c,"deepslate_bricks"),
           fill(a,57,d,b,64,d,"deepslate_bricks"),fill(a+1,64,c+1,b-1,64,d-1,"air"),
           fill(a+1,57,c+2,a+1,65,c+2,"ladder[facing=east]")]
        # Open hatch only at the ladder, with floor covering the rest.
        r += [fill(a+1,64,c+1,b-1,64,d-1,"deepslate_tiles"),
              setb(a+1,64,c+2,"ladder[facing=east]"),setb(a+2,59,c+3,"sea_lantern")]
        return r
    if id=="clinic":
        r=building(a,b,c,d,wall,glass,roof,75)
        return r+[setb(a+3,65,c+3,"white_bed[facing=south,part=foot]"),setb(a+3,65,c+4,"white_bed[facing=south,part=head]"),
                  setb(b-3,65,c+3,"white_bed[facing=south,part=foot]"),setb(b-3,65,c+4,"white_bed[facing=south,part=head]")]
    if id=="corporate":
        return building(a,b,c,d,wall,glass,roof,95)+[fill(a+2,96,c+2,b-2,96,d-2,"polished_blackstone")]
    return building(a,b,c,d,wall,glass,roof,90)

# V8 public superblocks and industrial retaining barriers.
HOUSING=[(-192,-64,21,6),(-320,-192,45,1),(448,0,49,1),(-128,-128,53,2)]
SERVICES=[(-158,-32,"housing"),(-160,-36,"food"),(-160,-28,"armory"),
          (-286,-160,"housing"),(482,32,"housing"),(-352,100,"market"),
          (-288,356,"cache"),(480,36,"cache"),(-352,92,"cache")]
STAFF=[(-157,-32,-151,-32),(-159,-36,-153,-36),(-159,-28,-153,-28),(-351,100,-351,108),(-285,-160,-279,-160),(483,32,489,32)]
PATROLS=[(48,-248,48,-240),(48,503,48,495),(-440,96,-432,96),(567,144,559,144),(-300,352,-292,352),(480,32,480,24),(-352,96,-352,88),(527,29,535,29)]
BARRIERS=[(-192,(-160,96,352)),(256,(-96,144,416))]
# V9 dispatch, weighbridges and regional freight infrastructure. All markers sit on road shoulders.
FREIGHT=[(-352,104,"dispatch_west"),(480,40,"dispatch_east"),(-160,160,"weigh_west"),(416,224,"weigh_east"),(352,292,"receiving")]
INFRA=[(-192,128,"aqueduct_interchange"),(384,192,"switchyard"),(0,-128,"pumpworks"),(-256,320,"demolition"),(256,-192,"transformers"),(384,0,"crossdock")]
SUBZONES=[(-224,352,"Patio Desmontaje"),(288,-160,"Transformadores"),(416,32,"Patio Transbordo")]
UTILITIES=[(32,-92,"pump"),(242,34,"east_relay"),(480,44,"works_depot"),(416,228,"works_scale")]
WORK_SECTIONS=(246,254,262,270)
CAPITAL_DEPOTS=[(-288,416),(352,-96),(480,96)]
CAPITAL_STAFF=[(-287,416,-282,416),(353,-96,358,-96),(481,96,486,96)]
CAPITAL_FRAMES=[(x+dx,z+dz) for x,z in CAPITAL_DEPOTS for dz in (-18,14) for dx in (-24,-14,12,22)]
UNDERPASS=(-208,-180,-32)
EAST_UNDERPASS=(240,274,32)
INFRA += [(x-32,z-32,k) for (x,z),k in zip(CAPITAL_DEPOTS,("capital_demolition","capital_corporate","capital_cargo"))]
STREET_PARCELS=[(-256,-64,"smoke_passage"),(-128,-64,"shift_courts"),(320,320,"furnace_lane")]
INFRA += STREET_PARCELS+[(-384,64,"market_basin"),(512,64,"customs_yard"),(64,-192,"regulation_gallery"),(-384,320,"sorting_chamber"),(384,-192,"substation_09"),(-320,-128,"triage_ward"),(512,0,"bonded_store"),(-384,128,"player_market"),(320,-256,"trauma_post")]
STREETS=[(-224,-32,"Pasaje del Humo"),(-96,-32,"Patios de Turno"),(352,352,"Calle de los Hornos"),(-96,-96,"Patio de Ventilacion"),(544,96,"Patio de Aduana")]
UTILITIES += [(x,z,"capital_depot") for x,z in CAPITAL_DEPOTS]+[(-160,164,"works_scale_west")]
IMPORTS=[(480,104,"import_origin"),(-160,168,"import_scale_west"),(416,232,"import_scale_east"),(-288,340,"import_sumidero"),(32,424,"import_escorias"),(352,-100,"import_corporativo"),(480,48,"import_puerto")]
UTILITIES += IMPORTS+[(352,300,"foundry_bench"),(352,312,"meals_foundry"),(480,112,"meals_dock"),(-369,110,"meals_calderas")]
STAFF += CAPITAL_STAFF+ [(-287,-152,-282,-152),(35,-160,39,-160),(33,-92,38,-92),(355,288,359,288),(417,228,422,228),(33,420,36,420),(-287,348,-282,348)]
STAFF += [(481,104,486,104),(481,48,485,48),(353,300,357,300),(353,312,357,312),(481,112,486,112),(-93,-96,-87,-96)]
STAFF += [(80,-166,84,-166),(95,-158,95,-152),(99,-158,99,-152),(-354,96,-358,96),(476,104,476,108)]
CIVIL_ROUTES=[(-160,-16,-160,-8,-163,-19),(-164,-16,-164,-8,-157,-18),(-96,-78,-96,-74,-93,-80),(-288,-140,-288,-144,-291,-143),(-352,80,-352,76,-354,79),(-288,368,-288,372,-291,368),(32,432,32,436,29,431),(288,-176,288,-180,285,-176),(352,276,352,272,349,274),(480,16,480,12,477,16),(-373,356,-369,356,-371,354),(417,-158,421,-158,432,-169),(-279,-92,-275,-92,-273,-80),(-235,-12,-235,-8,-210,-50)]
STAFF += [(x,z,X,Z) for x,z,X,Z,_,_ in CIVIL_ROUTES]
STAFF += [(-366,351,-363,351),(-368,110,-369,116)]
STAFF += [(402,-161,407,-161)]
STAFF += [(-300,-98,-295,-98)]
STAFF += [(528,28,533,28),(550,29,554,29)]
STAFF += [(-111,-47,-108,-47),(-111,-42,-108,-42),(-241,-13,-246,-9),(-365,150,-371,152),(-341,150,-335,152),(339,-230,343,-230),(339,-239,343,-239),(-265,-110,-263,-108),(-74,-105,-73,-107),(-204,-54,-201,-56)]
WALKWAY_GATES=[[(x,z) for x in range(-115,-112)] for z in (-49,-44)]
CUSTOMS_GATE=[(x,25) for x in range(526,529)]
CUSTOMS_INTERIOR=[(528,15),(533,15)]
TRIAGE_GATE=[(x,-101) for x in range(-302,-299)]
TRIAGE_INTERIOR=[(-300,-112),(-295,-112)]
SUBSTATION_GATE=[(x,-165) for x in range(400,403)]
SUBSTATION_INTERIOR=[(402,-175),(407,-175)]
SORTING_GATE=[(x,348) for x in range(-368,-365)]
SORTING_INTERIOR=[(-366,334),(-363,334)]
GALLERY_GATE=[(x,-169) for x in range(78,81)]
GALLERY_INTERIOR_STAFF=[(80,-177),(84,-177)]
SERVICES += [(-94,-96,"court_admin"),(-288,-152,"clinic_desk"),(32,420,"waste_guide"),(-288,348,"sump_guide")]

def infrastructure(x,z,kind):
    r=[]
    if kind=="trauma_post":
        # Corporate stabilization building: no residential overlap, separate reception and treatment bays.
        # The south opening meets the plaza; an internal divider has a three-block passage.
        r += [fill(328,64,-245,348,64,-225,"smooth_quartz"),
              fill(328,65,-245,348,69,-245,"white_concrete"),
              fill(328,65,-225,348,69,-225,"white_concrete"),
              fill(328,65,-245,328,69,-225,"white_concrete"),
              fill(348,65,-245,348,69,-225,"white_concrete"),
              fill(328,70,-245,348,70,-225,"light_gray_concrete"),
              fill(337,65,-225,339,68,-225,"air"),
              fill(330,67,-225,335,68,-225,"red_stained_glass"),
              fill(341,67,-225,346,68,-225,"red_stained_glass"),
              fill(328,67,-242,328,68,-228,"cyan_stained_glass"),
              fill(348,67,-242,348,68,-228,"cyan_stained_glass"),
              fill(329,65,-235,336,68,-235,"white_concrete"),
              fill(340,65,-235,347,68,-235,"white_concrete"),
              fill(337,68,-235,339,68,-235,"white_concrete"),
              fill(330,65,-242,333,65,-240,"smooth_quartz"),
              fill(330,66,-242,333,66,-240,"white_carpet"),
              fill(330,65,-232,333,65,-231,"smooth_stone"),
              fill(345,65,-242,346,66,-240,"light_gray_concrete"),
              fill(345,65,-232,346,66,-230,"white_concrete"),
              fill(329,69,-245,347,69,-245,"red_concrete"),
              fill(329,69,-225,347,69,-225,"red_concrete"),
              setb(338,69,-240,"sea_lantern"),setb(338,69,-230,"sea_lantern"),
              setb(338,65,-230,"lodestone"),setb(338,65,-239,"lodestone"),
              sign(334,65,-224,["TRAUMA TEAM","PUESTO PRIVADO","65 CR","SIN RESCATE"]),
              sign(335,65,-231,["NADIA","RECEPCION","LOTE SANITARIO",""]),
              sign(335,65,-240,["KEIRA","ESTABILIZACION","BANCO CLINICO",""]),
              fill(330,71,-225,346,71,-225,"red_concrete"),
              fill(333,72,-225,343,72,-225,"white_concrete")]
    elif kind=="player_market":
        # Two covered halls; the central cargo street stays open and the stock is server escrow, not a loot chest.
        for a,b in ((-379,-359),(-345,-325)):
            r += [fill(a,64,137,b,64,155,"polished_andesite"),
                  fill(a,71,137,b,71,155,"waxed_weathered_cut_copper"),
                  fill(a,65,137,a,70,137,"gray_concrete"),fill(b,65,137,b,70,137,"gray_concrete"),
                  fill(a,65,155,a,70,155,"gray_concrete"),fill(b,65,155,b,70,155,"gray_concrete"),
                  fill(a+2,68,137,b-2,69,137,"magenta_stained_glass"),
                  fill(a+2,68,155,b-2,69,155,"magenta_stained_glass"),
                  fill(a+3,65,139,a+6,67,143,"polished_deepslate"),
                  fill(b-6,65,139,b-3,67,143,"gray_concrete"),
                  fill(a+3,68,139,a+6,68,143,"iron_bars"),
                  fill(b-6,68,139,b-3,68,143,"iron_bars"),
                  setb((a+b)//2,70,146,"sea_lantern")]
        r += [setb(-366,65,150,"lodestone"),setb(-342,65,150,"lodestone"),
              sign(-368,65,148,["LONJA","ALMA","DEPOSITO","LOTES DE JUGADORES"]),
              sign(-344,65,148,["LONJA","EREN","ENTREGAS","COMISION 5%"]),
              fill(-358,74,146,-346,74,149,"gray_concrete"),
              fill(-358,65,146,-358,73,146,"iron_block"),fill(-346,65,149,-346,73,149,"iron_block"),
              setb(-352,73,148,"sea_lantern")]
    elif kind=="bonded_store":
        # Heavy bonded depot with inspection windows, separate external truck staging, no exterior exit.
        r += [fill(517,64,5,537,64,25,"polished_andesite"),
              fill(517,65,5,537,69,5,"gray_concrete"),fill(517,65,25,537,69,25,"gray_concrete"),
              fill(517,65,5,517,69,25,"gray_concrete"),fill(537,65,5,537,69,25,"gray_concrete"),
              fill(517,70,5,537,70,25,"waxed_cut_copper"),fill(526,65,25,528,69,25,"iron_block"),
              fill(519,65,7,523,67,12,"blue_terracotta"),fill(519,68,7,523,68,12,"iron_bars"),
              fill(531,65,7,535,67,12,"waxed_cut_copper"),fill(531,68,7,535,68,12,"iron_bars"),
              fill(519,65,17,522,66,21,"polished_deepslate"),fill(532,65,18,535,67,22,"yellow_terracotta"),
              fill(519,67,25,523,68,25,"yellow_stained_glass"),fill(531,67,25,535,68,25,"yellow_stained_glass"),
              setb(527,68,10,"sea_lantern"),setb(527,68,20,"sea_lantern"),
              setb(527,65,28,"lodestone"),setb(527,65,15,"lodestone"),
              sign(524,65,28,["ADUANA","BELEN","DEPOSITO","ACCESO CERRADO"]),
              sign(524,65,15,["DARIO","CONSIGNACION","EL T2","CONTROL"]),
              fill(551,64,5,569,64,24,"polished_andesite"),
              fill(552,65,6,557,69,15,"blue_terracotta"),fill(563,65,6,568,69,15,"waxed_cut_copper"),
              fill(552,70,6,557,70,15,"iron_bars"),fill(563,70,6,568,70,15,"iron_bars"),
              fill(551,70,19,569,70,24,"gray_concrete"),fill(551,65,19,551,69,19,"iron_block"),
              fill(569,65,24,569,69,24,"iron_block"),setb(560,69,22,"sea_lantern"),
              fill(551,64,40,569,64,58,"gray_concrete"),fill(556,65,44,564,68,49,"yellow_terracotta"),
              fill(556,69,44,564,69,49,"waxed_cut_copper"),fill(559,65,50,561,66,53,"black_concrete")]
    elif kind=="triage_ward":
        # Former emergency shelter, adapted to a ward: light washable interior, privacy screens and beds.
        # Both arterials (-288 and -96) remain unobstructed except the ordinary public information desk.
        r += [fill(-312,64,-122,-290,64,-101,"smooth_stone"),
              fill(-312,65,-122,-290,68,-122,"white_concrete"),fill(-312,65,-101,-290,68,-101,"white_concrete"),
              fill(-312,65,-122,-312,68,-101,"white_concrete"),fill(-290,65,-122,-290,68,-101,"white_concrete"),
              fill(-312,69,-122,-290,69,-101,"gray_concrete"),fill(-302,65,-101,-300,68,-101,"iron_block"),
              fill(-311,67,-120,-311,68,-114,"cyan_stained_glass"),fill(-291,67,-120,-291,68,-114,"cyan_stained_glass"),
              fill(-309,65,-119,-308,65,-117,"white_concrete"),fill(-309,66,-119,-308,66,-117,"white_carpet"),
              fill(-309,65,-112,-308,65,-110,"white_concrete"),fill(-309,66,-112,-308,66,-110,"white_carpet"),
              fill(-305,65,-119,-305,67,-116,"cyan_stained_glass"),fill(-305,65,-112,-305,67,-109,"cyan_stained_glass"),
              fill(-294,65,-119,-292,65,-116,"smooth_quartz"),fill(-294,66,-119,-292,66,-116,"white_carpet"),
              fill(-293,65,-107,-292,66,-104,"light_gray_concrete"),
              setb(-301,68,-116,"sea_lantern"),setb(-301,68,-105,"sea_lantern"),
              setb(-301,65,-98,"lodestone"),setb(-301,65,-112,"lodestone"),
              sign(-304,65,-98,["TRIAJE","AMAL","REFUGIO PUBLICO","SALA CLAUSURADA"]),
              sign(-304,65,-115,["SOREN","ATENCION","CONSENTIMIENTO","28 CR"]),
              fill(-283,64,-89,-263,64,-72,"polished_andesite"),
              fill(-282,70,-88,-264,70,-74,"waxed_weathered_cut_copper"),
              fill(-282,65,-88,-282,69,-88,"gray_concrete"),fill(-264,65,-88,-264,69,-88,"gray_concrete"),
              fill(-282,65,-74,-282,69,-74,"gray_concrete"),fill(-264,65,-74,-264,69,-74,"gray_concrete"),
              fill(-280,65,-83,-276,65,-83,"smooth_stone"),fill(-272,65,-83,-268,65,-83,"smooth_stone"),
              setb(-273,69,-81,"sea_lantern"),sign(-273,65,-87,["REFUGIO","BAJO PUENTE","DESCANSO","PASO LIBRE"])]
    elif kind=="substation_09":
        # Decommissioned corporate testing bay: distinct pale concrete, cable trays and insulated cabinets.
        # Preserve both nine-block arterial roads at X416 and Z-160.
        r += [fill(389,64,-187,409,64,-165,"smooth_stone"),
              fill(389,65,-187,409,69,-187,"light_gray_concrete"),fill(389,65,-165,409,69,-165,"light_gray_concrete"),
              fill(389,65,-187,389,69,-165,"light_gray_concrete"),fill(409,65,-187,409,69,-165,"light_gray_concrete"),
              fill(389,70,-187,409,70,-165,"polished_blackstone"),
              fill(400,65,-165,402,69,-165,"iron_block"),
              fill(390,67,-185,390,68,-177,"blue_stained_glass"),
              fill(408,67,-185,408,68,-177,"blue_stained_glass"),
              fill(392,65,-184,395,67,-174,"gray_concrete"),fill(392,68,-184,395,68,-174,"waxed_cut_copper"),
              fill(405,65,-185,407,67,-179,"black_concrete"),fill(405,68,-185,407,68,-179,"yellow_stained_glass"),
              fill(396,69,-185,404,69,-185,"iron_bars"),fill(396,69,-185,396,69,-171,"iron_bars"),
              fill(394,71,-184,397,75,-181,"gray_concrete"),fill(394,76,-184,397,76,-181,"iron_bars"),
              setb(397,68,-165,"redstone_lamp"),setb(405,68,-165,"redstone_lamp"),setb(401,69,-176,"redstone_lamp"),
              setb(401,65,-161,"lodestone"),setb(401,65,-175,"lodestone"),
              sign(398,65,-161,["SUBESTACION 09","MAEL","DIAGNOSTICO","ACCESO CERRADO"]),
              sign(398,65,-175,["IRIA","CERTIFICACION","EL T1","SEGUN DEMANDA"]),
              fill(420,64,-185,441,64,-168,"polished_andesite"),
              fill(422,65,-184,428,68,-180,"gray_concrete"),fill(422,69,-184,428,69,-180,"waxed_cut_copper"),
              fill(434,65,-184,440,68,-180,"gray_concrete"),fill(434,69,-184,440,69,-180,"waxed_cut_copper"),
              fill(422,65,-172,440,65,-172,"iron_bars"),
              fill(423,70,-168,440,70,-168,"polished_blackstone"),fill(423,65,-168,423,69,-168,"iron_block"),
              fill(440,65,-168,440,69,-168,"iron_block"),setb(432,69,-168,"sea_lantern"),
              fill(421,64,-158,428,64,-153,"polished_andesite"),
              fill(424,65,-154,427,65,-154,"smooth_stone"),setb(426,66,-154,"sea_lantern")]
    elif kind=="sorting_chamber":
        # Salvage hall with recessed loading gate, elevated exhaust, separate public yard.
        r += [fill(-378,64,326,-354,64,348,"polished_deepslate"),
              fill(-378,65,326,-354,69,326,"cracked_deepslate_bricks"),fill(-378,65,348,-354,69,348,"cracked_deepslate_bricks"),
              fill(-378,65,326,-378,69,348,"cracked_deepslate_bricks"),fill(-354,65,326,-354,69,348,"cracked_deepslate_bricks"),
              fill(-378,70,326,-354,70,348,"waxed_weathered_cut_copper"),fill(-368,65,348,-366,69,348,"iron_block"),
              fill(-376,65,328,-372,67,338,"iron_block"),fill(-375,68,329,-373,68,337,"iron_bars"),
              fill(-360,65,328,-356,67,338,"waxed_oxidized_cut_copper"),fill(-359,68,329,-357,68,337,"lime_stained_glass"),
              fill(-370,65,329,-363,65,330,"polished_andesite"),fill(-376,71,329,-373,77,332,"deepslate_bricks"),
              fill(-376,78,329,-373,78,332,"iron_bars"),setb(-367,68,336,"sea_lantern"),setb(-367,68,344,"sea_lantern"),
              setb(-367,65,334,"lodestone"),setb(-367,65,351,"lodestone"),
              sign(-370,65,351,["CLASIFICACION","VESTA","OBRA PUBLICA","SIN ACCESO"]),
              sign(-370,65,334,["NADIR","BANCO T2","TRATAMIENTO","4 CR / LOTE"]),
              fill(-378,64,353,-362,64,361,"polished_andesite"),
              fill(-378,70,354,-362,70,361,"waxed_weathered_cut_copper"),
              fill(-378,65,354,-378,69,354,"iron_block"),fill(-362,65,361,-362,69,361,"iron_block"),
              fill(-377,65,358,-375,65,360,"cobbled_deepslate"),setb(-370,69,358,"sea_lantern"),
              fill(-340,64,333,-327,64,345,"gray_concrete"),fill(-337,65,333,-329,68,336,"waxed_oxidized_cut_copper"),
              fill(-337,65,342,-329,68,345,"blue_terracotta"),fill(-337,69,333,-329,69,336,"iron_bars")]
    elif kind=="regulation_gallery":
        # Sealed water reserve: roof, solid enclosure and one irreversible shutter.
        r += [fill(70,64,-181,88,64,-169,"smooth_stone"),fill(70,65,-181,88,68,-181,"deepslate_bricks"),
              fill(70,65,-169,88,68,-169,"deepslate_bricks"),fill(70,65,-181,70,68,-169,"deepslate_bricks"),
              fill(88,65,-181,88,68,-169,"deepslate_bricks"),fill(70,69,-181,88,69,-169,"waxed_cut_copper"),
              fill(78,65,-169,80,68,-169,"iron_block"),fill(72,65,-179,75,67,-172,"waxed_oxidized_cut_copper"),
              fill(86,65,-179,86,67,-172,"light_blue_stained_glass"),setb(79,68,-175,"sea_lantern"),
              setb(79,65,-177,"lodestone"),setb(79,65,-166,"lodestone"),
              sign(77,65,-166,["GALERIA","CLAUSURADA","LAZARO","DIAGNOSTICO"]),
              sign(77,65,-177,["RESERVA","AGUA POTABLE","ELENA","REPARTO"]),
              fill(92,70,-159,102,70,-151,"waxed_weathered_cut_copper"),fill(92,65,-159,92,69,-159,"iron_block"),
              fill(102,65,-151,102,69,-151,"iron_block"),fill(93,64,-158,101,64,-152,"polished_andesite"),
              setb(96,69,-155,"sea_lantern"),fill(106,65,-180,117,71,-171,"gray_concrete"),
              fill(108,72,-178,115,74,-173,"waxed_cut_copper"),fill(110,75,-176,113,77,-175,"iron_bars")]
    elif kind.startswith("capital_"):
        # Finite-stock yards: separate demolition, corporate retirement and cargo identities.
        for a,b in ((5,25),(39,59)):
            r += [fill(x+a,64,z+5,x+b,64,z+24,"polished_andesite"),fill(x+a,64,z+39,x+b,64,z+58,"polished_andesite"),
                  fill(x+a,65,z+5,x+b,68,z+5,"iron_bars"),fill(x+a,65,z+58,x+b,68,z+58,"iron_bars")]
        r += [fill(x+24,72,z+27,x+39,72,z+37,"waxed_weathered_cut_copper"),fill(x+24,65,z+27,x+24,71,z+27,"iron_block"),fill(x+39,65,z+37,x+39,71,z+37,"iron_block")]
        if kind=="capital_demolition":
            for a,b,h in ((7,15,67),(19,24,69),(41,48,68),(51,57,66)):
                r += [fill(x+a,65,z+7,x+b,h,z+9,"cobbled_deepslate"),fill(x+a,h+1,z+7,x+b,h+1,z+7,"weathered_cut_copper")]
        elif kind=="capital_corporate":
            for a,b in ((7,16),(40,48)):
                r += [fill(x+a,65,z+7,x+b,72,z+10,"light_gray_concrete"),fill(x+a+2,68,z+7,x+b-2,70,z+7,"blue_stained_glass"),fill(x+a,73,z+7,x+b,73,z+10,"polished_blackstone")]
            r += [fill(x+25,77,z+27,x+38,77,z+37,"iron_bars"),fill(x+24,72,z+27,x+24,77,z+27,"iron_block")]
        else:
            for a,b in ((7,17),(41,51)):
                r += [fill(x+a,65,z+7,x+b,68,z+10,"waxed_weathered_cut_copper"),fill(x+a+1,69,z+7,x+b-1,71,z+10,"blue_terracotta")]
        for i,(u,v) in enumerate(CAPITAL_FRAMES):
            if not x<=u<=x+63 or not z<=v<=z+63:continue
            r += [setb(u,65,v,"lodestone"),fill(u-1,65,v+2,u-1,67,v+2,"iron_block"),fill(u+1,65,v+2,u+1,67,v+2,"iron_block"),fill(u-1,68,v+2,u+1,68,v+2,"iron_block"),sign(u+2,65,v,["BASTIDOR",f"ND-{i+1:02}","LOTE FINITO","NO REPUESTO"])]
    elif kind=="market_basin":
        # Two public halls share a central plaza with a physically separate delivery yard.
        # Keep the market and patrol spine at x+32 / z+32 unblocked.
        for a,b,c,d,material in [(4,25,5,24,"waxed_weathered_cut_copper"),(4,25,39,58,"dark_oak_planks")]:
            r += [fill(x+a,70,z+c,x+b,70,z+d,material)]
            for u,v in ((a,c),(b,c),(a,d),(b,d)):
                r.append(fill(x+u,65,z+v,x+u,69,z+v,"polished_blackstone"))
            for u in (a+2,b-3):
                for v in (c+3,c+10,d-3):
                    r += [fill(x+u,65,z+v,x+u+2,65,z+v+2,"polished_andesite"),setb(x+u+1,69,z+v,"sea_lantern")]
            r += [fill(x+a+5,64,z+c+1,x+b-5,64,z+d-1,"smooth_stone")]
        for c,d in ((6,24),(39,58)):
            a,b=40,59
            r += [fill(x+a,65,z+c,x+a,68,z+d,"iron_bars"),fill(x+b,65,z+c,x+b,68,z+d,"iron_bars"),
                  fill(x+a,65,z+c,x+b,68,z+c,"iron_bars"),fill(x+a,65,z+d,x+b,68,z+d,"iron_bars"),
                  fill(x+a,65,z+c+10,x+a,68,z+c+12,"air"),fill(x+48,65,z+d,x+52,68,z+d,"air")]
            for v in (c+3,d-5):r += [fill(x+49,65,z+v,x+56,68,z+v+3,"waxed_oxidized_cut_copper")]
            r += [fill(x+43,64,z+c+1,x+46,64,z+d-1,"gray_concrete"),fill(x+a+1,64,z+c+10,x+b-1,64,z+c+12,"gray_concrete")]
        # A public street-food counter occupies the southern hall, with a separate worker aisle.
        r += [fill(-374,65,106,-373,65,109,"polished_andesite"),fill(-374,66,106,-373,66,109,"waxed_cut_copper"),
              fill(-375,67,106,-372,67,109,"iron_trapdoor"),fill(-372,65,115,-371,65,117,"spruce_slab[type=bottom]"),
              fill(-367,65,117,-365,65,118,"polished_andesite"),setb(-366,66,117,"lantern"),
              setb(-369,69,110,"sea_lantern"),sign(-371,65,110,["LUMA","RACIONES","5 CR","SEGUN STOCK"])]
    elif kind=="customs_yard":
        # Container lanes aligned toward the eastern perimeter; separate sidewalk and cargo gates.
        for a,b,c,d in [(4,23,5,24),(4,23,39,58),(41,59,5,24),(41,59,39,58)]:
            r += [fill(x+a,64,z+c,x+b,64,z+d,"polished_andesite"),
                  fill(x+a,65,z+c,x+a,69,z+d,"iron_bars"),
                  fill(x+b,65,z+c,x+b,69,z+d,"iron_bars"),
                  fill(x+a,65,z+c,x+b,69,z+c,"iron_bars"),
                  fill(x+a,65,z+d,x+b,69,z+d,"iron_bars"),
                  fill(x+a,65,z+c+8,x+a,69,z+c+11,"air"),
                  fill(x+a+7,65,z+d,x+a+11,69,z+d,"air")]
            for v,mat in ((c+3,"blue_terracotta"),(d-7,"waxed_cut_copper")):
                r += [fill(x+a+10,65,z+v,x+b-2,69,z+v+4,mat),fill(x+a+11,67,z+v,x+b-3,68,z+v,"iron_bars")]
        r += [fill(x+25,74,z+26,x+39,74,z+38,"gray_concrete"),fill(x+25,65,z+26,x+25,73,z+26,"iron_block"),fill(x+39,65,z+38,x+39,73,z+38,"iron_block"),
              fill(x+27,64,z+26,x+37,64,z+38,"smooth_stone")]
    elif kind in ("smoke_passage","shift_courts","furnace_lane"):
        # A continuous arterial road and deliberately staggered secondary paths. No invisible collision.
        wall,glass,roof=PALETTE["exchange" if kind=="smoke_passage" else "residential" if kind=="shift_courts" else "works"]
        for a,b,gap in ((4,25,18),(39,59,46)):
            for v,g in ((20,gap),(43,gap-5)):
                r += [fill(x+a,65,z+v,x+b,68,z+v,wall),fill(x+g,65,z+v,x+g+3,68,z+v,"air"),fill(x+g,64,z+v,x+g+3,64,z+v,"gray_concrete")]
        if kind=="smoke_passage":
            for a,b in ((5,24),):
                r += [fill(x+a,70,z+5,x+b,70,z+15,"waxed_weathered_cut_copper"),fill(x+a,65,z+5,x+a,69,z+5,wall),fill(x+b,65,z+15,x+b,69,z+15,wall)]
                for u in range(a+2,b-1,6):r += [fill(x+u,65,z+8,x+u+2,65,z+11,"polished_andesite"),setb(x+u,69,z+9,"sea_lantern")]
            # Frecuencia Cero: the eastern maintenance bay becomes a public night lounge.
            r += [fill(-216,64,-59,-197,64,-48,"polished_blackstone"),
                  fill(-216,65,-59,-197,69,-59,"gray_concrete"),
                  fill(-216,65,-59,-216,69,-48,"gray_concrete"),
                  fill(-197,65,-59,-197,69,-48,"gray_concrete"),
                  fill(-216,70,-59,-197,70,-48,"waxed_weathered_cut_copper"),
                  fill(-213,67,-59,-210,68,-59,"magenta_stained_glass"),
                  fill(-204,67,-59,-200,68,-59,"cyan_stained_glass"),
                  fill(-214,65,-57,-211,65,-57,"polished_andesite"),
                  fill(-214,65,-51,-211,65,-51,"polished_andesite"),
                  fill(-200,65,-51,-199,65,-50,"smooth_stone"),
                  fill(-213,69,-55,-211,69,-55,"sea_lantern"),
                  fill(-204,69,-55,-202,69,-55,"sea_lantern"),
                  fill(-211,64,-53,-207,64,-50,"magenta_concrete"),
                  fill(-206,64,-53,-204,64,-50,"cyan_concrete"),
                  setb(-205,65,-54,"lodestone"),sign(-208,65,-54,["FRECUENCIA CERO","LEX","CIRCUITO A PIE","SIN APUESTAS"]),
                  setb(-212,65,-55,"lodestone"),setb(-200,65,-54,"lodestone"),
                  setb(-212,64,-54,"magenta_concrete"),setb(-200,64,-53,"cyan_concrete"),
                  sign(-214,65,-55,["SINCRONIA","CONSOLA OESTE","6 RONDAS","SIN APUESTAS"]),
                  sign(-198,65,-54,["SINCRONIA","CONSOLA ESTE","6 RONDAS","SIN APUESTAS"]),
                  fill(-214,70,-48,-199,70,-48,"magenta_concrete")]
            # Small repair stall in the old maintenance court. The alley remains public in all shifts.
            r += [fill(-251,64,-19,-234,64,-5,"polished_andesite"),
                  fill(-251,70,-19,-234,70,-5,"waxed_weathered_cut_copper"),
                  fill(-251,65,-19,-251,69,-19,"gray_concrete"),fill(-234,65,-19,-234,69,-19,"gray_concrete"),
                  fill(-251,65,-5,-251,69,-5,"gray_concrete"),fill(-234,65,-5,-234,69,-5,"gray_concrete"),
                  fill(-250,65,-17,-248,66,-14,"polished_deepslate"),fill(-250,67,-17,-248,67,-14,"iron_bars"),
                  fill(-247,65,-17,-245,65,-15,"waxed_cut_copper"),fill(-249,65,-7,-247,65,-7,"smooth_stone"),
                  fill(-236,65,-6,-234,65,-6,"smooth_stone"),setb(-242,69,-13,"sea_lantern"),
                  setb(-242,65,-13,"lodestone"),sign(-244,65,-12,["REPARACIONES","RISCO","PASAJE DEL HUMO","TURNO NOCTURNO"])]
        elif kind=="shift_courts":
            for a,b in ((5,24),(40,59)):
                r+=building(x+a,x+b,z+5,z+15,wall,glass,roof,85)
                r += [fill(x+a,64,z+48,x+b,64,z+57,"polished_andesite"),fill(x+a+3,65,z+51,x+a+7,65,z+53,"spruce_slab[type=bottom]")]
            # Reopen a service corridor through the existing public northern building.
            r += [fill(-115,64,-61,-113,64,-19,"polished_andesite"),
                  fill(-115,65,-49,-113,68,-49,"iron_block"),fill(-115,65,-44,-113,68,-44,"iron_block"),
                  fill(-116,70,-48,-112,70,-45,"waxed_weathered_cut_copper"),
                  fill(-116,69,-48,-116,69,-45,"iron_bars"),fill(-112,69,-48,-112,69,-45,"iron_bars"),
                  setb(-114,68,-54,"sea_lantern"),setb(-114,69,-46,"sea_lantern"),
                  setb(-114,69,-33,"sea_lantern"),
                  setb(-112,65,-47,"lodestone"),setb(-112,65,-42,"lodestone"),
                  sign(-119,65,-60,["PASAJE SERVICIO","CIERRES AVERIADOS","OBRA VECINAL","TANIA"]),
                  sign(-118,65,-46,["TRAMO 1","LIOR","UN KIT","65 CR"]),
                  sign(-118,65,-42,["TRAMO 2","DALIA","UN KIT","65 CR"])]
        else:
            for a,b in ((5,24),(40,59)):
                r += [fill(x+a,65,z+5,x+b,75,z+14,"bricks"),fill(x+a+2,68,z+14,x+b-2,72,z+14,"orange_stained_glass"),fill(x+a,76,z+5,x+b,76,z+14,"polished_deepslate"),fill(x+a+2,77,z+7,x+a+4,86,z+9,"deepslate_bricks")]
        for u,v in ((x+27,z+17),(x+37,z+47)):
            r += [fill(u,65,v,u,69,v,"polished_deepslate"),setb(u,70,v,"sea_lantern")]
    elif kind=="aqueduct_interchange":
        # Broad freight arch with sidewalk and covered scales; pedestrian alleys remain open.
        for u in (x+18,x+46):
            r += [fill(u,65,z+8,u+3,76,z+25,"deepslate_bricks"),
                  fill(u,65,z+39,u+3,76,z+55,"deepslate_bricks")]
        r += [fill(x+18,77,z+18,x+49,79,z+45,"waxed_oxidized_cut_copper"),
              fill(x+21,64,z+18,x+42,64,z+45,"smooth_stone"),
              fill(x+10,65,z+10,x+15,70,z+25,"iron_bars")]
    elif kind=="switchyard":
        # Rail beds outside the main concourse, two stationary freight wagons.
        for u in (x+12,x+48):
            r += [fill(u-2,64,z+5,u+2,64,z+58,"gravel")]
            for v in range(z+6,z+59,3):r.append(fill(u-2,64,v,u+2,64,v,"dark_oak_planks"))
            r += [fill(u,65,z+6,u,65,z+58,"rail[shape=north_south]"),
                  fill(u-3,66,z+9,u+3,70,z+23,"waxed_cut_copper"),
                  fill(u-3,66,z+39,u+3,70,z+53,"gray_concrete"),
                  fill(u-2,68,z+9,u+2,69,z+9,"yellow_stained_glass")]
        r += [fill(x+23,72,z+18,x+41,72,z+46,"polished_blackstone"),
              fill(x+23,65,z+18,x+23,71,z+18,"iron_block"),
              fill(x+41,65,z+46,x+41,71,z+46,"iron_block")]
    elif kind in ("demolition","transformers","crossdock"):
        # Working industrial compounds: perimeter fences, a west pedestrian gate and a south loading gate.
        # Two recovery pads at x+38,z+26/38 are served by an interior north-south aisle.
        r += [fill(x+35,65,z+8,x+35,68,z+56,"iron_bars"),
              fill(x+58,65,z+8,x+58,68,z+56,"iron_bars"),
              fill(x+35,65,z+8,x+58,68,z+8,"iron_bars"),
              fill(x+35,65,z+56,x+58,68,z+56,"iron_bars"),
              fill(x+35,65,z+29,x+35,68,z+35,"air"),
              fill(x+44,65,z+56,x+52,68,z+56,"air"),
              fill(x+36,64,z+9,x+57,64,z+55,"polished_andesite"),
              fill(x+37,64,z+10,x+40,64,z+55,"gray_concrete"),
              fill(x+36,64,z+29,x+55,64,z+35,"gray_concrete")]
        if kind=="demolition":
            # Stacked beams and irregular demolition spoil; sheltered cutting area.
            for a,c,b,d,h in [(6,8,21,17,68),(10,18,25,23,67),(8,41,19,53,69),(43,12,54,23,69),(44,39,55,50,70)]:
                r += [fill(x+a,65,z+c,x+b,h,z+d,"cobbled_deepslate"),
                      fill(x+a+2,h+1,z+c+1,x+b-2,h+1,z+d-1,"iron_block")]
            r += [fill(x+43,73,z+10,x+55,73,z+25,"waxed_weathered_cut_copper"),
                  fill(x+43,70,z+10,x+43,72,z+10,"iron_block"),fill(x+55,70,z+25,x+55,72,z+25,"iron_block")]
        elif kind=="transformers":
            # Isolated transformers and overhead cable gantries, no invented live electrical hazards.
            for a,c in ((7,10),(7,43),(44,12),(44,42)):
                r += [fill(x+a,65,z+c,x+a+9,70,z+c+9,"polished_blackstone"),
                      fill(x+a+2,71,z+c+2,x+a+7,74,z+c+7,"waxed_cut_copper"),
                      fill(x+a+4,75,z+c+4,x+a+5,79,z+c+5,"iron_bars"),
                      fill(x+a+1,67,z+c,x+a+8,67,z+c,"yellow_stained_glass")]
            r += [fill(x+11,80,z+14,x+49,80,z+14,"iron_bars"),fill(x+11,80,z+47,x+49,80,z+47,"iron_bars")]
        else:
            # Cross-dock warehouse, stacked pallets and separated vehicle/pedestrian aisles.
            r += [fill(x+5,65,z+8,x+24,75,z+8,"gray_concrete"),fill(x+5,65,z+8,x+5,75,z+24,"gray_concrete"),
                  fill(x+24,65,z+8,x+24,75,z+24,"gray_concrete"),fill(x+5,75,z+8,x+24,75,z+24,"waxed_cut_copper")]
            for a,c in ((8,12),(16,12),(44,12),(44,43)):
                r += [fill(x+a,65,z+c,x+a+5,65,z+c+7,"spruce_planks"),
                      fill(x+a+1,66,z+c+1,x+a+4,68,z+c+6,"brown_terracotta")]
            r += [fill(x+43,72,z+10,x+56,72,z+25,"gray_concrete"),
                  fill(x+43,65,z+10,x+43,71,z+10,"iron_block"),fill(x+56,65,z+25,x+56,71,z+25,"iron_block")]
    else:
        # Dry pumpworks: tanks, piping and catwalks with public center spine.
        for u in (x+7,x+43):
            r += [fill(u,65,z+7,u+12,77,z+23,"waxed_oxidized_cut_copper"),
                  fill(u+2,70,z+7,u+10,73,z+7,"cyan_stained_glass"),
                  fill(u,65,z+43,u+12,73,z+56,"prismarine_bricks")]
        r += [fill(x+10,79,z+16,x+53,81,z+18,"waxed_cut_copper"),
              fill(x+10,76,z+48,x+53,76,z+49,"iron_bars")]
    for u,v in ((x+25,z+25),(x+39,z+39)):
        r += [fill(u,65,v,u,69,v,"polished_deepslate"),setb(u,70,v,"sea_lantern")]
    return r
def underpass(x,X,z,Z,passage=UNDERPASS,gate=None):
    west,east,v=passage
    if not z<=v-2<=v+2<=Z or X<west-1 or x>east+1:return []
    r=[]
    def clip(a,y,c,b,Y,d,block):
        lo,hi=max(x,a),min(X,b)
        if lo<=hi:r.append(fill(lo,y,c,hi,Y,d,block))
    # Maintenance culvert, closed dry conduit, no external connection or teleport.
    clip(west-1,57,v-2,east+1,57,v+2,"deepslate_tiles")
    clip(west-1,58,v-2,east+1,62,v-2,"deepslate_bricks")
    clip(west-1,58,v+2,east+1,62,v+2,"deepslate_bricks")
    clip(west-1,62,v-1,east+1,62,v+1,"deepslate_bricks")
    clip(west,58,v-1,east,61,v+1,"air")
    clip(west-1,58,v-1,west-1,61,v+1,"deepslate_bricks")
    clip(east+1,58,v-1,east+1,61,v+1,"deepslate_bricks")
    for u in (west,east):
        if x<=u<=X:
            r += [fill(u-1,58,v,u-1,65,v,"deepslate_bricks"),
                  fill(u,58,v,u,65,v,"ladder[facing=east]"),
                  setb(u,66,v,"air"),setb(u,67,v,"air"),
                  setb(u,64,v+1,"waxed_cut_copper"),
                  sign(u,65,v+2,["SERVICIO","PASO INFERIOR","MANTENIMIENTO",""])]
    if gate is not None:
        for section in gate:
            if x<=section<=X:r.append(fill(section,58,v-1,section,61,v+1,"cobbled_deepslate"))
            if x<=section-2<=X:r.append(setb(section-2,59,v-2,"lodestone"))
    for u in range(west+3,east,6):
        if x<=u<=X:r.append(setb(u,61,v+1,"sea_lantern"))
    return r
def homes():
    for x,z,first,floors in HOUSING:
        for f in range(floors):
            for room in range(4):
                bx=x+(16 if room%2==0 else 48)
                bz=z+(14 if room<2 else 52)
                y=70+f*5
                yield (first+4*f+room,bx,y,bz,bx+3,y,bz-2,bx,y,z+(20 if room<2 else 44))
def superblock(x,z,floors):
    a,b,c,d=x+6,x+58,z+6,z+58
    top=70+5*floors
    r=[fill(a,65,c,b,top,c,"gray_concrete"),fill(a,65,d,b,top,d,"gray_concrete"),
       fill(a,65,c,a,top,d,"gray_concrete"),fill(b,65,c,b,top,d,"gray_concrete"),
       fill(a,top,c,b,top,d,"polished_deepslate")]
    for v in (c,d):r.append(fill(x+27,65,v,x+37,68,v,"air"))
    for u in (a,b):r.append(fill(u,65,z+27,u,68,z+37,"air"))
    for u,v in [(x+28,z+25),(x+36,z+39)]:
        r.append(fill(u-1,65,v,u-1,top-1,v,"polished_blackstone"))
    for v in (z+12,z+52):
        r += [fill(x+10,65,v,x+23,65,v,"polished_andesite"),fill(x+40,65,v,x+53,65,v,"polished_andesite"),
              fill(x+11,68,v,x+22,68,v,"sea_lantern"),fill(x+41,68,v,x+52,68,v,"sea_lantern")]
    for f in range(floors):
        y=70+f*5
        r += [fill(a+1,y-1,c+1,b-1,y-1,d-1,"polished_deepslate")]
        for u in (x+7,x+24,x+40,x+57):
            for z1,z2 in ((z+7,z+20),(z+44,z+57)):
                r.append(fill(u,y,z1,u,y+3,z2,"light_gray_concrete"))
        for v in (z+20,z+44):
            for l,h in ((x+7,x+24),(x+40,x+57)):
                r.append(fill(l,y,v,h,y+3,v,"light_gray_concrete"))
            for u in (x+16,x+48):
                r.append(fill(u,y,v,u+1,y+2,v,"air"))
        for u in (x+16,x+48):
            for v in (z+14,z+52):
                r += [setb(u,y,v,"cyan_bed[facing=north,part=foot]"),setb(u,y,v-1,"cyan_bed[facing=north,part=head]"),
                      setb(u+3,y,v-2,"barrel"),setb(u+3,y+1,v-2,"sea_lantern"),
                      setb(u-3,y,v-3,"polished_andesite_slab[type=bottom]")]
        for v in (c,d):
            r.append(fill(x+11,y+1,v,x+53,y+2,v,"cyan_stained_glass"))
        for u,v in [(x+28,z+25),(x+36,z+39)]:
            r += [setb(u,y-1,v,"air"),setb(u+1,y+1,v,"sea_lantern")]
        r += [fill(x+30,y+3,z+22,x+34,y+3,z+42,"sea_lantern")]
    for u,v in [(x+28,z+25),(x+36,z+39)]:
        r.append(fill(u,65,v,u,top-1,v,"ladder[facing=east]"))
    return r
def courtyard_housing(x,z):
    r=superblock(x,z,2)
    # A low-rise courtyard, open to daylight, with guarded galleries and two public stair flights.
    r.append(fill(x+27,69,z+27,x+37,80,z+36,"air"))
    for y in (69,74):
        for u in (x+26,x+38):r.append(fill(u,y+1,z+26,u,y+1,z+37,"iron_bars"))
        for v in (z+26,z+37):r.append(fill(x+27,y+1,v,x+37,y+1,v,"iron_bars"))
    r += [fill(x+28,64,z+28,x+36,64,z+35,"polished_andesite"),
          fill(x+28,65,z+30,x+28,65,z+33,"spruce_slab[type=bottom]"),
          fill(x+36,65,z+30,x+36,65,z+33,"spruce_slab[type=bottom]")]
    for i in range(5):
        y=65+i;v=z+26+i
        r += [fill(x+9,y,v,x+11,y,v,"polished_andesite_stairs[facing=south,half=bottom,shape=straight]"),
              fill(x+9,y+1,v,x+11,y+3,v,"air")]
        y=70+i;v=z+30-i
        r += [fill(x+14,y,v,x+16,y,v,"polished_andesite_stairs[facing=north,half=bottom,shape=straight]"),
              fill(x+14,y+1,v,x+16,y+3,v,"air")]
    r += [fill(x+9,69,z+31,x+16,69,z+32,"polished_andesite"),
          fill(x+14,74,z+24,x+16,74,z+25,"polished_andesite"),
          fill(x+8,70,z+26,x+8,70,z+29,"iron_bars"),
          fill(x+12,70,z+26,x+12,70,z+29,"iron_bars"),
          fill(x+13,75,z+27,x+13,75,z+30,"iron_bars"),
          fill(x+17,75,z+27,x+17,75,z+30,"iron_bars")]
    for v in (z+6,z+58):
        r += [fill(x+7,66,v,x+57,67,v,"brown_terracotta"),fill(x+7,78,v,x+57,79,v,"waxed_weathered_cut_copper")]
        r.append(fill(x+27,65,v,x+37,68,v,"air"))
    return r
def v8_barriers(x,X,z,Z):
    r=[]
    for wall,crossings in BARRIERS:
        if not x<=wall<=X:continue
        r += [fill(wall,57,z,wall+2,63,Z,"deepslate_bricks"),
              fill(wall,65,z,wall+2,76,Z,"deepslate_bricks"),
              fill(wall,77,z,wall+2,77,Z,"waxed_oxidized_cut_copper" if wall<0 else "polished_blackstone"),
              fill(wall+1,78,z,wall+1,78,Z,"waxed_cut_copper" if wall<0 else "iron_block")]
        for bridge in crossings:
            lo=max(z,bridge-4);hi=min(Z,bridge+4)
            if lo<=hi:r += [fill(wall,65,lo,wall+2,76,hi,"air"),
                            fill(wall,64,lo,wall+2,64,hi,"gray_concrete")]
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
    housing=next((h for h in HOUSING if h[0]==x and h[1]==z),None)
    if housing:r+=courtyard_housing(x,z) if housing[2]==53 else superblock(x,z,housing[3])
    infra=next((h[2] for h in INFRA if h[0]==x and h[1]==z),None)
    if infra:r+=infrastructure(x,z,infra)
    if Z-z==63 and not housing and not infra:
        # Varied parcels: two opposite buildings, an open yard and a covered public stall.
        # Dedicated road shoulders at offsets 6 and 38 are reserved for landmarks/nodes.
        lots=[(x+4,x+24,z+5,z+24),(x+40,x+59,z+40,z+59),
              (x+5,x+24,z+40,z+59),(x+40,x+59,z+5,z+24)]
        n=int(id[1:3])+int(id[4:])
        special=next((s[0] for s in SITES if x<=s[1]<=X and z<=s[2]<=Z),None)
        for k,(a,b0,c,d) in enumerate(lots):
            if not clear_lot(a,b0,c,d):continue
            if special:
                r+=facility(special,a,b0,c,d,wall,glass,roof);special=None;continue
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
    r+=v8_barriers(x,X,z,Z)
    r+=underpass(x,X,z,Z)
    r+=underpass(x,X,z,Z,EAST_UNDERPASS,WORK_SECTIONS)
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
    for sx,sz,label in SUBZONES+STREETS:
        if x<=sx<=X and z<=sz<=Z:r.append(sign(sx-3,65,sz+5,[label,"SECTOR URBANO","ACCESO PEATONAL",""]))
    for sx,sz,k in NODES:
        if x<=sx<=X and z<=sz<=Z:r.append(setb(sx,65,sz,"raw_iron_block" if k=="scrap" else "redstone_block"))
    for sx,sz,k in EVENTS:
        if x<=sx<=X and z<=sz<=Z:r.append(setb(sx,65,sz,"lodestone"))
    for sx,sz,k in SERVICES+FREIGHT+UTILITIES:
        if x<=sx<=X and z<=sz<=Z:r.append(setb(sx,65,sz,"lodestone"))
    for sx,sz,k in SERVICES:
        if k=="cache" and x<=sx-2<=X and z<=sz+1<=Z:r += [sign(sx-2,65,sz+1,["MILITECH","DEPOSITO","CONTROL LOCAL","ACCESO PUBLICO"]),setb(sx-2,67,sz+1,"sea_lantern")]
    for sx,sz,k in FREIGHT+UTILITIES:
        if x<=sx<=X and z<=sz<=Z:
            label="OBRA PUBLICA" if k.startswith(("works_","capital_","east_relay")) else "AGUA" if k=="pump" else "IMPORTACION" if k.startswith("import_") else "FUNDICION" if k=="foundry_bench" else "COMEDOR" if k.startswith("meals_") else "LOGISTICA"
            action="relay" if label=="OBRA PUBLICA" else "pump" if label=="AGUA" else "supply" if label=="IMPORTACION" else "foundry" if label=="FUNDICION" else "meals" if label=="COMEDOR" else "freight"
            r += [sign(sx+2,65,sz,[label,k.replace("_"," "),"/district metro",action]),setb(sx+2,67,sz,"sea_lantern")]
    for ux,uz in ((352,312),(480,112)):
        if x<=ux-5<=ux+7<=X and z<=uz-4<=uz+4<=Z:
            r += [fill(ux-5,69,uz-4,ux+7,69,uz+4,"dark_oak_planks"),fill(ux-5,65,uz-4,ux-5,68,uz-4,"iron_block"),fill(ux+7,65,uz+4,ux+7,68,uz+4,"iron_block"),fill(ux-4,65,uz-2,ux-2,65,uz-2,"polished_andesite"),fill(ux-4,65,uz+2,ux-2,65,uz+2,"spruce_slab"),setb(ux-2,68,uz,"sea_lantern")]
    if x<=352<=X and z<=300<=Z:
        # Covered machining station on the loading lane; clear pedestrian approach at south.
        r += [fill(348,69,298,358,69,302,"waxed_cut_copper"),fill(348,65,298,348,68,298,"iron_block"),fill(358,65,302,358,68,302,"iron_block"),setb(350,65,299,"smithing_table"),setb(350,65,298,"blast_furnace")]
    # Colored ground marks leave public paths walkable and never obstruct ordinary services.
    for sx,sz,color in ((-273,-80,"magenta_concrete"),(-352,96,"magenta_concrete"),(-96,-32,"cyan_concrete"),(-224,-32,"yellow_concrete")):
        if x<=sx<=X and z<=sz<=Z:r.append(setb(sx,64,sz,color))
    if x<=-266<=X and z<=-110<=Z:
        # Bajo Puente: sheltered water collection with a visible supply tank and open southern approach.
        r += [fill(-272,64,-114,-262,64,-106,"polished_andesite"),
              fill(-272,65,-114,-272,68,-114,"waxed_weathered_cut_copper"),
              fill(-262,65,-114,-262,68,-114,"waxed_weathered_cut_copper"),
              fill(-272,65,-106,-272,68,-106,"gray_concrete"),
              fill(-262,65,-106,-262,68,-106,"gray_concrete"),
              fill(-272,69,-114,-262,69,-106,"waxed_weathered_cut_copper"),
              fill(-270,65,-114,-268,67,-112,"dark_prismarine"),
              fill(-270,68,-114,-268,68,-112,"cyan_stained_glass"),
              fill(-263,65,-114,-263,66,-112,"smooth_stone"),
              setb(-267,68,-108,"sea_lantern"),
              setb(-266,65,-110,"lodestone"),
              sign(-269,65,-110,["AGUA VECINAL","ASHA","STOCK LOCAL","8 CR"])]
    if x<=-75<=X and z<=-105<=Z:
        # Ventilation: adapted ground-floor gallery, not a new obstruction in the residential courtyard.
        r += [fill(-81,64,-110,-72,64,-102,"polished_andesite"),
              fill(-81,65,-110,-81,67,-110,"waxed_cut_copper"),
              fill(-72,65,-110,-72,67,-110,"waxed_cut_copper"),
              fill(-81,68,-110,-72,68,-102,"waxed_weathered_cut_copper"),
              fill(-80,65,-109,-78,66,-108,"prismarine_bricks"),
              fill(-80,67,-109,-78,67,-108,"cyan_stained_glass"),
              fill(-72,65,-108,-72,65,-106,"smooth_stone"),
              setb(-76,67,-103,"sea_lantern"),
              setb(-75,65,-105,"lodestone"),
              sign(-78,65,-105,["AGUA VECINAL","YUN","STOCK LOCAL","8 CR"])]
    if x<=-288<=X and z<=-150<=Z:
        r += [setb(-288,65,-150,"smithing_table"),sign(-291,65,-152,["CLINICA","IRIS VEGA","IMPLANTES","STOCK C01"]),
              fill(-300,65,-147,-294,67,-147,"white_concrete"),fill(-300,65,-147,-300,67,-141,"white_concrete"),fill(-300,68,-147,-294,68,-141,"sea_lantern")]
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
    files["pack.mcmeta"]=json.dumps({"pack":{"pack_format":48,"description":"NEON DISTRICT V26 local incidents and restitution"}},indent=2)
    files["metro_layout.json"]=json.dumps({"bounds":[MIN_X,MAX_X,MIN_Z,MAX_Z],"area":1024*768,"tiles":TILES,
        "spawn":[-160,65,-24],"sites":SITES,"nodes":NODES,"tier2":TIER2,"housing":list(homes()),"services":SERVICES,"freight":FREIGHT,"utilities":UTILITIES,"underpass":UNDERPASS,"east_underpass":EAST_UNDERPASS,"works_sections":WORK_SECTIONS,"capital_frames":CAPITAL_FRAMES,"capital_depots":CAPITAL_DEPOTS,"clinic_bench":[-288,-150],"pulse_game":{"west":[-212,-55],"east":[-200,-54]},"social_run":{"desk":[-205,-54],"start":[-205,-53],"west":[-273,-80],"west_market":[-352,96],"east":[-96,-32],"meet":[-224,-32]},"neighborhood_water":{"origin":[32,-92],"bridge":[-266,-110],"court":[-75,-105],"resident_queues":[[-266,-109],[-75,-104]]},"trauma":{"desk":[338,-230],"bench":[338,-239],"staff":[[339,-230,343,-230],[339,-239,343,-239]]},"infrastructure":INFRA,"subzones":SUBZONES,"streets":STREETS,"staff":STAFF,"civil_routes":CIVIL_ROUTES,"player_market":{"desk":[-366,150],"pickup":[-342,150]},"night_exchange":{"desk":[-242,-13],"station":[-241,-13],"rest":[-246,-9]},"walkway":{"entry":[-114,-61],"exit":[-114,-19],"gates":WALKWAY_GATES,"stations":[[-112,-47],[-112,-42]]},"customs":{"desk":[527,28],"store":[527,15],"gate":CUSTOMS_GATE,"interior_staff":CUSTOMS_INTERIOR},"triage":{"desk":[-301,-98],"bench":[-301,-112],"gate":TRIAGE_GATE,"interior_staff":TRIAGE_INTERIOR},"substation":{"desk":[401,-161],"bench":[401,-175],"gate":SUBSTATION_GATE,"interior_staff":SUBSTATION_INTERIOR},"sorting":{"desk":[-367,351],"bench":[-367,334],"gate":SORTING_GATE,"interior_staff":SORTING_INTERIOR},"gallery":{"survey":[79,-166],"water":[79,-177],"gate":GALLERY_GATE,"interior_staff":GALLERY_INTERIOR_STAFF},"patrols":PATROLS,"barriers":BARRIERS,"events":EVENTS,"gates":GATES,"inner":INNER},indent=2,ensure_ascii=False)
    return files
def verify_routes(files):
    from collections import deque
    width=MAX_X-MIN_X+1
    height=MAX_Z-MIN_Z+1
    size=width*height
    layers=[bytearray(size) for _ in range(3)]
    def idx(x,z):return (z-MIN_Z)*width+x-MIN_X
    for id in TILES:
        for line in files[f"data/{NS}/function/build/{id}.mcfunction"].splitlines():
            t=line.split()
            if t[0]=="fill":
                x,y,z,X,Y,Z=map(int,t[1:7]);block=t[7]
            elif t[0]=="setblock":
                x,y,z=map(int,t[1:4]);X,Y,Z=x,y,z;block=t[4]
            else:continue
            assert MIN_X<=x<=X<=MAX_X and MIN_Z<=z<=Z<=MAX_Z
            # For walking, use strict native adapter approximation: air + full block beneath.
            name=block.split("[")[0].split("{")[0]
            solid=int(name not in ("minecraft:air","minecraft:ladder","minecraft:oak_sign","minecraft:white_bed"))
            for layer in range(max(64,y),min(66,Y)+1):
                val=solid if layer==64 else int(name!="minecraft:air")
                for v in range(z,Z+1):
                    k=idx(x,v);layers[layer-64][k:k+X-x+1]=bytes([val])*(X-x+1)
    walk=bytearray(a and not b and not c for a,b,c in zip(*layers))
    # Seed external side of north V6 gate, not the unmodeled old neighborhood.
    start=idx(48,-1);assert walk[start]
    seen=bytearray(size);seen[start]=1;q=deque([start]);count=0
    while q:
        k=q.popleft();count+=1
        for n in (k-width,k+width,k-1 if k%width else -1,k+1 if k%width!=width-1 else -1):
            if 0<=n<size and walk[n] and not seen[n]:seen[n]=1;q.append(n)
    for _,x,z,_,_ in SITES:assert seen[idx(x,z)],("site",x,z)
    for x,z,label in SUBZONES+STREETS:assert seen[idx(x,z)],("urban subzone",label)
    for x,z,label in SUBZONES:
        assert seen[idx(x+4,z)] and seen[idx(x+6,z-5)] and seen[idx(x+6,z+5)],("industrial yard aisle",label)
    for x,z,_ in NODES+EVENTS+SERVICES+FREIGHT+UTILITIES:
        assert any(seen[idx(u,v)] for u,v in [(x-1,z),(x+1,z),(x,z-1),(x,z+1)]),("node/event",x,z)
    for x,z in [(48,-1),(48,224),(-65,96),(192,144)]:assert seen[idx(x,z)],("inner",x,z)
    for x in range(MIN_X,MAX_X+1):
        assert layers[2][idx(x,MIN_Z)] and layers[2][idx(x,MAX_Z)]
    for z in range(MIN_Z,MAX_Z+1):
        assert layers[2][idx(MIN_X,z)] and layers[2][idx(MAX_X,z)]
    for x,z,ix,iz in GATES:
        assert seen[idx(ix,iz)],("gate",ix,iz)
        assert layers[2][idx(x,z)] and not walk[idx(x,z)]
    for x,z,X,Z in STAFF+PATROLS:
        assert seen[idx(x,z)] and seen[idx(X,Z)],("staff/patrol",x,z,X,Z)
    assert all(seen[idx(x,z)] for x,z in [(-288,355),(480,35),(-352,93)]),"Local inspection patrol endpoints"
    assert all(seen[idx(u,v)] for *_,u,v in CIVIL_ROUTES),"Civilian social destinations"
    assert seen[idx(-369,111)] and seen[idx(-368,110)] and seen[idx(-369,116)],"Calderas food counter, seat and service aisle"
    assert len({(a,b) for x,z,X,Z,u,v in CIVIL_ROUTES for a,b in ((x,z),(X,Z),(u,v))})==3*len(CIVIL_ROUTES),"Distinct civilian schedule endpoints"
    assert seen[idx(527,29)] and not seen[idx(527,16)],"Customs initial closure"
    assert all(walk[idx(x,z)] and not seen[idx(x,z)] for x,z in CUSTOMS_INTERIOR),"Customs interior NPC stops"
    assert all(not walk[idx(x,z)] and layers[2][idx(x,z)] for x,z in CUSTOMS_GATE),"Customs physical shutter"
    bonded_open=bytearray(walk)
    for x,z in CUSTOMS_GATE:bonded_open[idx(x,z)]=1
    origin=idx(527,16);q=deque([origin]);reach={origin};linked=False
    while q and not linked:
        k=q.popleft()
        if seen[k]:linked=True;break
        for n in (k-width,k+width,k-1 if k%width else -1,k+1 if k%width!=width-1 else -1):
            if 0<=n<size and bonded_open[n] and n not in reach:reach.add(n);q.append(n)
    assert linked,"Customs physical opening connects to streets"
    assert seen[idx(-301,-97)] and not seen[idx(-301,-111)],"Triage initial closure"
    assert all(walk[idx(x,z)] and not seen[idx(x,z)] for x,z in TRIAGE_INTERIOR),"Triage interior NPC stops"
    assert all(not walk[idx(x,z)] and layers[2][idx(x,z)] for x,z in TRIAGE_GATE),"Triage shutter"
    clinic_open=bytearray(walk)
    for x,z in TRIAGE_GATE:clinic_open[idx(x,z)]=1
    origin=idx(-301,-111);q=deque([origin]);reach={origin};linked=False
    while q and not linked:
        k=q.popleft()
        if seen[k]:linked=True;break
        for n in (k-width,k+width,k-1 if k%width else -1,k+1 if k%width!=width-1 else -1):
            if 0<=n<size and clinic_open[n] and n not in reach:reach.add(n);q.append(n)
    assert linked,"Triage physical opening connects to streets"
    assert seen[idx(401,-160)] and not seen[idx(401,-174)],"Substation initial closure"
    assert all(walk[idx(x,z)] and not seen[idx(x,z)] for x,z in SUBSTATION_INTERIOR),"Substation interior NPC stops"
    assert all(not walk[idx(x,z)] and layers[2][idx(x,z)] for x,z in SUBSTATION_GATE),"Substation shutter"
    power_open=bytearray(walk)
    for x,z in SUBSTATION_GATE:power_open[idx(x,z)]=1
    origin=idx(401,-174);q=deque([origin]);reach={origin};linked=False
    while q and not linked:
        k=q.popleft()
        if seen[k]:linked=True;break
        for n in (k-width,k+width,k-1 if k%width else -1,k+1 if k%width!=width-1 else -1):
            if 0<=n<size and power_open[n] and n not in reach:reach.add(n);q.append(n)
    assert linked,"Substation physical opening connects to streets"
    assert seen[idx(-367,352)] and not seen[idx(-367,335)],"Sorting chamber initially closed"
    assert all(walk[idx(x,z)] and not seen[idx(x,z)] for x,z in SORTING_INTERIOR),"Sorting interior NPC stops"
    assert all(not walk[idx(x,z)] and layers[2][idx(x,z)] for x,z in SORTING_GATE),"Sorting physical gate"
    sorting_open=bytearray(walk)
    for x,z in SORTING_GATE:sorting_open[idx(x,z)]=1
    origin=idx(-367,335);q=deque([origin]);reach={origin};linked=False
    while q and not linked:
        k=q.popleft()
        if seen[k]:linked=True;break
        for n in (k-width,k+width,k-1 if k%width else -1,k+1 if k%width!=width-1 else -1):
            if 0<=n<size and sorting_open[n] and n not in reach:reach.add(n);q.append(n)
    assert linked,"Sorting chamber connected after physical opening"
    assert seen[idx(79,-165)] and not seen[idx(79,-176)],"Gallery closed with reachable survey"
    assert all(walk[idx(x,z)] and not seen[idx(x,z)] for x,z in GALLERY_INTERIOR_STAFF),"Gallery interior staff positions"
    assert all(not walk[idx(x,z)] and layers[2][idx(x,z)] for x,z in GALLERY_GATE),"Gallery shutter"
    opened=bytearray(walk)
    for x,z in GALLERY_GATE:opened[idx(x,z)]=1
    inside=idx(79,-176);q=deque([inside]);reach={inside};linked=False
    while q and not linked:
        k=q.popleft()
        if seen[k]:linked=True;break
        for n in (k-width,k+width,k-1 if k%width else -1,k+1 if k%width!=width-1 else -1):
            if 0<=n<size and opened[n] and n not in reach:reach.add(n);q.append(n)
    assert linked,"Gallery reachable only after shutter removal"
    # Sumidero patrol uses the western lateral street, not the import reception lane.
    assert all(seen[idx(x,352)] for x in range(-300,-291)),"Sumidero patrol lane"
    assert min(abs(x+288)+abs(352-341) for x in range(-300,-291))>=15,"Sumidero reception separation"
    for wall,crossings in BARRIERS:
        for z in range(MIN_Z+1,MAX_Z):
            if any(abs(z-c)<=4 for c in crossings):assert seen[idx(wall,z)],("crossing",wall,z)
            else:assert layers[2][idx(wall,z)],("barrier",wall,z)
    assert seen[idx(-160,-24)],"spawn"
    # The actual generated graph must force detours around the industrial dividers.
    def distance(sx,sz,tx,tz):
        a,b=idx(sx,sz),idx(tx,tz)
        assert walk[a] and walk[b],("detour endpoint",sx,sz,tx,tz)
        visited=bytearray(size);visited[a]=1;queue=deque([(a,0)])
        while queue:
            k,d=queue.popleft()
            if k==b:return d
            for n in (k-width,k+width,k-1 if k%width else -1,k+1 if k%width!=width-1 else -1):
                if 0<=n<size and walk[n] and not visited[n]:visited[n]=1;queue.append((n,d+1))
        raise AssertionError("no detour")
    assert seen[idx(-212,-54)] and seen[idx(-200,-53)],"Both cooperative arcade console approaches reachable"
    social_points=[(-205,-53),(-273,-80),(-352,96),(-96,-32),(-224,-32)]
    assert all(seen[idx(x,z)] for x,z in social_points),"Frecuencia Cero and all public route marks reachable"
    west_run=sum(distance(*social_points[a],*social_points[b]) for a,b in ((0,1),(1,2),(2,4),(4,0)))
    east_run=sum(distance(*social_points[a],*social_points[b]) for a,b in ((0,3),(3,4),(4,0)))
    assert min(west_run,east_run)>=450 and max(west_run,east_run)<=1100 and max(west_run,east_run)-min(west_run,east_run)<=300,(west_run,east_run)
    print(f"METRO_SOCIAL_RUN {west_run} {east_run}")
    assert seen[idx(-242,-12)] and seen[idx(-241,-13)] and seen[idx(-246,-9)],"Night stall public access and broker route"
    assert seen[idx(-366,151)] and seen[idx(-342,151)],"Public player market approaches"
    market_cross=distance(-366,151,-342,151)
    assert 24<=market_cross<=40,"Player market street crossing remains open"
    print(f"METRO_PLAYER_MARKET_CROSS {market_cross}")
    night_route=distance(-242,-12,-65,96)
    assert night_route>=285,"Night freight traverses real western streets"
    print(f"METRO_NIGHT_ROUTE_TO_CORE {night_route}")
    walkway_closed=distance(-114,-61,-114,-19)
    assert all(not walk[idx(x,z)] for gate in WALKWAY_GATES for x,z in gate),"Walkway shutters initially solid"
    for gate in WALKWAY_GATES:
        for x,z in gate:walk[idx(x,z)]=1
    walkway_open=distance(-114,-61,-114,-19)
    assert walkway_open==42 and walkway_closed-walkway_open>=12,(walkway_closed,walkway_open)
    assert distance(-193,-32,-189,-32)>=200 and distance(255,32,259,32)>=180,"Local shortcut does not bypass district separators"
    for gate in WALKWAY_GATES:
        for x,z in gate:walk[idx(x,z)]=0
    print(f"METRO_WALKWAY_DISTANCE closed={walkway_closed} open={walkway_open}")
    market_food=distance(-65,96,-369,111)
    assert market_food>=319,"Calderas food freight must cover the actual western streets"
    print(f"METRO_CALDERAS_FOOD_ROUTE {market_food}")
    customs_freight=distance(527,29,480,49)
    assert customs_freight>=67,"Bonded consignment still travels on foot"
    print(f"METRO_CUSTOMS_FREIGHT {customs_freight}")
    triage_freight=distance(480,105,-160,169)+distance(-160,169,-301,-97)
    assert triage_freight>=900,"Medical shipment crosses the district via west control"
    print(f"METRO_TRIAGE_FREIGHT {triage_freight}")
    component_freight=distance(401,-160,416,233)+distance(416,233,352,293)
    assert component_freight>=500,"Certified components traverse the corporate/industrial corridor"
    print(f"METRO_SUBSTATION_FREIGHT {component_freight}")
    pump_kit=distance(352,301,32,-91)
    assert pump_kit>=700, 'Pump kit freight must traverse the district'
    print(f'METRO_PUMP_KIT_ROUTE {pump_kit}')
    west=distance(-193,-32,-189,-32)
    east=distance(255,32,259,32)
    assert west>=200 and east>=180,(west,east)
    street_detours=[distance(x+7,z+18,x+7,z+22) for x,z,_ in STREET_PARCELS]
    assert min(street_detours)>=12,street_detours
    market_detour=distance(-345,74,-343,74)
    customs_detour=distance(552,74,554,74)
    assert market_detour>=12 and customs_detour>=8,(market_detour,customs_detour)
    print(f"METRO_DETOUR_STATIC west={west} east={east} secondary={street_detours} market={market_detour} customs={customs_detour}")
    for x,z,k in FREIGHT+UTILITIES:assert seen[idx(x,z+1)],("freight approach",k)
    for x,z in CAPITAL_FRAMES:assert seen[idx(x,z-1)],("finite structural frame approach",x,z)
    assert seen[idx(-288,-149)],"Bajo Puente clinic approach"
    for wx,wz in ((-266,-109),(-75,-104)):assert seen[idx(wx,wz)],"Neighborhood water queue must connect to streets"
    water_routes=[distance(32,-91,-266,-109),distance(32,-91,-75,-104)]
    assert water_routes[0]>=290 and water_routes[1]>=100,water_routes
    print(f"METRO_NEIGHBORHOOD_WATER {water_routes}")
    assert seen[idx(338,-229)] and seen[idx(338,-238)],"Trauma Team reception and ward connected to public streets"
    trauma_route=distance(480,105,416,233)+distance(416,233,338,-229)
    assert trauma_route>=500,("Corporate medical supply route",trauma_route)
    print(f"METRO_TRAUMA_FREIGHT {trauma_route}")
    assert len(CAPITAL_FRAMES)==24 and len(set(CAPITAL_FRAMES))==24
    west_cargo=distance(-352,105,-160,161)+distance(-160,161,352,293)
    east_cargo=distance(480,41,416,225)+distance(416,225,352,293)
    assert west_cargo>=850 and east_cargo>=300,(west_cargo,east_cargo)
    works=distance(480,45,416,229)+distance(416,229,242,35)
    assert works>=500,works
    capital_routes=[]
    for i,(x,z) in enumerate(CAPITAL_DEPOTS):
        sx,sz=(-160,164) if i==0 else (416,228)
        route=distance(x,z+1,sx,sz+1)+distance(sx,sz+1,242,35)
        assert route>=400,(i,route)
        capital_routes.append(route)
    print(f"METRO_FREIGHT_STATIC west={west_cargo} east={east_cargo} works={works} capital={capital_routes}")
    import_routes=[]
    for x,z,sx,sz in [(-288,340,-160,168),(32,424,416,232),(352,-100,416,232),(480,48,480,104)]:
        d=distance(480,105,sx,sz+1)+distance(sx,sz+1,x,z+1);import_routes.append(d)
    assert min(import_routes[:3])>=450 and 40<=import_routes[3]<=180,import_routes
    print(f"METRO_IMPORT_ROUTES {import_routes}")
    # Strict surface graph excludes ladders; verify the separately authored lower passage below.
    verify_underpass(files)
    verify_underpass(files,EAST_UNDERPASS,WORK_SECTIONS)
    assert count>=350000, count
    return count

def verify_underpass(files,passage=UNDERPASS,gate=None):
    west,east,z=passage
    blocks={}
    for id,b in TILES.items():
        if b[1]<west-1 or b[0]>east+1 or not b[2]<=z<=b[3]:continue
        for line in files[f"data/{NS}/function/build/{id}.mcfunction"].splitlines():
            t=line.split()
            if t[0]=="fill":x,y,v,X,Y,V=map(int,t[1:7]);block=t[7]
            elif t[0]=="setblock":x,y,v=map(int,t[1:4]);X,Y,V=x,y,v;block=t[4]
            else:continue
            for u in range(max(west-1,x),min(east+1,X)+1):
                for h in range(max(57,y),min(66,Y)+1):
                    for w in range(max(z-2,v),min(z+2,V)+1):blocks[u,h,w]=block
    def get(x,y,z):return blocks.get((x,y,z),"minecraft:air").split("[")[0].split("{")[0]
    for u in range(west,east+1):
        assert get(u,57,z)=="minecraft:deepslate_tiles"
        # South lane avoids ladder supports at each end.
        expected="minecraft:cobbled_deepslate" if gate is not None and u in gate else "minecraft:air"
        assert get(u,58,z+1)==expected and get(u,59,z+1)==expected
        assert get(u,57,z+1)=="minecraft:deepslate_tiles"
    for u in (west,east):
        for y in range(58,66):
            assert get(u,y,z)=="minecraft:ladder" and get(u-1,y,z)=="minecraft:deepslate_bricks"
    if gate is not None:
        for section in gate:
            assert get(section-2,59,z-2)=="minecraft:lodestone"
            assert get(section-2,58,z-1)=="minecraft:air" and get(section-2,59,z-1)=="minecraft:air"
            for y in range(58,62):
                for v in range(z-1,z+2):assert get(section,y,v)=="minecraft:cobbled_deepslate"
    print(f"METRO_UNDERPASS_STATIC width={east-west+1} lower_y=58 gate={gate}")
def verify(files):
    assert len(TILES)==180
    area=sum((X-x+1)*(Z-z+1) for x,X,z,Z in TILES.values())
    assert area+256*224==1024*768
    for x,X,z,Z in TILES.values():
        assert X-x==63 and Z-z in (31,63)
    def inside(x,z):return sum(a<=x<=b and c<=z<=d for a,b,c,d in TILES.values())==1
    for _,x,z,_,_ in SITES:assert inside(x,z)
    for x,z,_ in NODES+EVENTS:assert inside(x,z)
    assert len(list(homes()))==40 and len({u[0] for u in homes()})==40
    assert len(NODES)==24 and len(TIER2)==6 and set(TIER2)<=set(NODES)
    assert len({(x,z) for x,z,_ in NODES+EVENTS})==len(NODES+EVENTS)
    assert all(len(v.splitlines())<65536 for v in files.values())
    assert not any("/load." in p or "/tick." in p for p in files)
    assert len([p for p in files if "/check/" in p])==len(TILES)
    # Keep the vanilla geometry contract in sync with the Java marker/tiers adapter.
    import re
    java=Path(__file__).resolve().parents[2]/"src/main/java/dev/cyberspace/workshop/MetroDistrict.java"
    src=java.read_text(encoding="utf-8")
    marker_src=src.split("static List<DistrictMap.Marker> markers()",1)[1].split("static boolean horizontal",1)[0]
    assert set((int(x),int(z)) for x,z in re.findall(r"p\((-?\d+),(-?\d+)\)",marker_src))=={(x,z) for x,z,_ in NODES}
    recovery=java.with_name("MetroRecovery.java").read_text(encoding="utf-8")
    assert {(int(x),int(z),"electronics" if e=="true" else "scrap") for x,z,e in re.findall(r"new Node\(new BlockPos\((-?\d+),65,(-?\d+)\),(true|false),",recovery)}==set(TIER2)
    residues=java.with_name("MetroResidues.java").read_text(encoding="utf-8")
    assert {(int(x),int(z),"electronics" if e=="true" else "scrap") for x,z,e in re.findall(r"n\((-?\d+),(-?\d+),(true|false),Source\.",residues)}==set(NODES)-set(TIER2)
    return area,verify_routes(files)
if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("--out",type=Path,default=Path("build/world/district-01-metro-v7.zip"))
    p.add_argument("--check",action="store_true")
    a=p.parse_args();files=make();area,connected=verify(files)
    if not a.check:
        a.out.parent.mkdir(parents=True,exist_ok=True)
        with ZipFile(a.out,"w",ZIP_DEFLATED) as z:
            for name,value in sorted(files.items()):z.writestr(name,value)
        with ZipFile(a.out) as z:assert z.testzip() is None
    print(f"METRO_V7_STATIC_PASS tiles={len(TILES)} new_area={area} connected_static={connected} files={len(files)}")
