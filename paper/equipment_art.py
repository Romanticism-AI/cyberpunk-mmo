"""Original, stylized district menu models. Standard library, deterministic output.
These are inventory props, not physical or functional equipment."""
import json
import struct
import zlib
from pathlib import Path

DESIGNS = json.loads(r'''[
  {
    "enumName": "BATON",
    "name": "baton",
    "boxes": [
      [
        6,
        1,
        6,
        10,
        13,
        10,
        "dark"
      ],
      [
        5,
        12,
        5,
        11,
        15,
        11,
        "steel"
      ],
      [
        5,
        3,
        5,
        11,
        5,
        11,
        "amber"
      ],
      [
        7,
        13,
        4,
        9,
        14,
        12,
        "cyan"
      ]
    ],
    "id": 721001
  },
  {
    "enumName": "CUTTER",
    "name": "cutter",
    "boxes": [
      [
        6,
        1,
        6,
        10,
        7,
        10,
        "dark"
      ],
      [
        4,
        6,
        5,
        12,
        8,
        11,
        "steel"
      ],
      [
        6,
        8,
        7,
        10,
        15,
        9,
        "silver"
      ],
      [
        9,
        9,
        7,
        11,
        13,
        9,
        "cyan"
      ]
    ],
    "id": 721002
  },
  {
    "enumName": "SIDEARM",
    "name": "sidearm",
    "boxes": [
      [
        2,
        9,
        5,
        14,
        13,
        11,
        "dark"
      ],
      [
        3,
        11,
        4,
        12,
        14,
        12,
        "steel"
      ],
      [
        4,
        3,
        6,
        8,
        9,
        10,
        "dark"
      ],
      [
        12,
        10,
        6,
        15,
        12,
        10,
        "amber"
      ],
      [
        6,
        10,
        4,
        10,
        11,
        5,
        "cyan"
      ]
    ],
    "id": 721003
  },
  {
    "enumName": "REPEATER",
    "name": "repeater",
    "boxes": [
      [
        1,
        8,
        5,
        15,
        12,
        11,
        "steel"
      ],
      [
        1,
        10,
        6,
        4,
        14,
        10,
        "dark"
      ],
      [
        5,
        3,
        6,
        8,
        8,
        10,
        "dark"
      ],
      [
        9,
        5,
        5,
        12,
        8,
        11,
        "amber"
      ],
      [
        8,
        12,
        6,
        12,
        13,
        10,
        "cyan"
      ]
    ],
    "id": 721004
  },
  {
    "enumName": "SCATTER",
    "name": "scatter",
    "boxes": [
      [
        1,
        8,
        4,
        15,
        12,
        12,
        "dark"
      ],
      [
        2,
        10,
        3,
        7,
        13,
        13,
        "steel"
      ],
      [
        6,
        5,
        6,
        10,
        8,
        10,
        "steel"
      ],
      [
        11,
        7,
        4,
        15,
        13,
        12,
        "amber"
      ],
      [
        12,
        9,
        3,
        14,
        11,
        13,
        "dark"
      ]
    ],
    "id": 721005
  },
  {
    "enumName": "TECH",
    "name": "tech_lance",
    "boxes": [
      [
        2,
        8,
        6,
        14,
        11,
        10,
        "steel"
      ],
      [
        3,
        5,
        6,
        6,
        8,
        10,
        "dark"
      ],
      [
        6,
        10,
        4,
        14,
        13,
        6,
        "cyan"
      ],
      [
        6,
        10,
        10,
        14,
        13,
        12,
        "cyan"
      ],
      [
        10,
        7,
        5,
        13,
        9,
        11,
        "amber"
      ]
    ],
    "id": 721006
  },
  {
    "enumName": "SMART",
    "name": "smart_link",
    "boxes": [
      [
        3,
        7,
        4,
        13,
        12,
        12,
        "dark"
      ],
      [
        5,
        4,
        6,
        8,
        7,
        10,
        "steel"
      ],
      [
        9,
        10,
        3,
        13,
        13,
        5,
        "cyan"
      ],
      [
        9,
        10,
        11,
        13,
        13,
        13,
        "cyan"
      ],
      [
        2,
        9,
        5,
        4,
        11,
        11,
        "silver"
      ],
      [
        6,
        12,
        6,
        9,
        14,
        10,
        "violet"
      ]
    ],
    "id": 721007
  },
  {
    "enumName": "INDUSTRIAL_RAM",
    "name": "industrial_ram",
    "boxes": [
      [
        6,
        1,
        6,
        10,
        10,
        10,
        "dark"
      ],
      [
        2,
        10,
        4,
        14,
        14,
        12,
        "steel"
      ],
      [
        1,
        10,
        5,
        4,
        15,
        11,
        "amber"
      ],
      [
        12,
        10,
        5,
        15,
        15,
        11,
        "amber"
      ],
      [
        5,
        12,
        3,
        11,
        14,
        13,
        "cyan"
      ]
    ],
    "id": 721008
  },
  {
    "enumName": "ION_DRIVER",
    "name": "ion_driver",
    "boxes": [
      [
        1,
        7,
        6,
        15,
        11,
        10,
        "dark"
      ],
      [
        4,
        4,
        5,
        7,
        7,
        11,
        "steel"
      ],
      [
        3,
        11,
        4,
        13,
        13,
        6,
        "violet"
      ],
      [
        3,
        11,
        10,
        13,
        13,
        12,
        "violet"
      ],
      [
        7,
        6,
        4,
        10,
        12,
        12,
        "cyan"
      ],
      [
        13,
        7,
        5,
        15,
        12,
        11,
        "silver"
      ]
    ],
    "id": 721009
  },
  {
    "enumName": "SHOCK",
    "name": "shock_maul",
    "boxes": [
      [
        6,
        1,
        6,
        10,
        11,
        10,
        "dark"
      ],
      [
        3,
        10,
        3,
        13,
        14,
        13,
        "steel"
      ],
      [
        2,
        11,
        5,
        4,
        15,
        11,
        "violet"
      ],
      [
        12,
        11,
        5,
        14,
        15,
        11,
        "violet"
      ],
      [
        5,
        14,
        5,
        11,
        15,
        11,
        "cyan"
      ]
    ],
    "id": 721010
  },
  {
    "enumName": "MONO",
    "name": "mono_cutter",
    "boxes": [
      [
        6,
        1,
        6,
        10,
        6,
        10,
        "dark"
      ],
      [
        4,
        5,
        5,
        12,
        7,
        11,
        "steel"
      ],
      [
        6,
        7,
        7,
        10,
        15,
        9,
        "silver"
      ],
      [
        10,
        8,
        7,
        11,
        14,
        9,
        "violet"
      ],
      [
        7,
        7,
        6,
        9,
        12,
        7,
        "cyan"
      ]
    ],
    "id": 721011
  },
  {
    "enumName": "COMPACT",
    "name": "compact",
    "boxes": [
      [
        3,
        8,
        4,
        12,
        12,
        12,
        "dark"
      ],
      [
        4,
        3,
        6,
        7,
        8,
        10,
        "steel"
      ],
      [
        8,
        5,
        5,
        11,
        8,
        11,
        "amber"
      ],
      [
        11,
        9,
        6,
        14,
        11,
        10,
        "silver"
      ],
      [
        4,
        12,
        5,
        9,
        13,
        11,
        "cyan"
      ]
    ],
    "id": 721012
  },
  {
    "enumName": "PRECISION",
    "name": "precision",
    "boxes": [
      [
        1,
        8,
        6,
        15,
        11,
        10,
        "steel"
      ],
      [
        1,
        7,
        5,
        5,
        11,
        11,
        "dark"
      ],
      [
        5,
        4,
        6,
        8,
        8,
        10,
        "dark"
      ],
      [
        7,
        11,
        6,
        11,
        14,
        10,
        "dark"
      ],
      [
        10,
        12,
        5,
        12,
        14,
        11,
        "cyan"
      ],
      [
        13,
        9,
        5,
        15,
        11,
        11,
        "silver"
      ]
    ],
    "id": 721013
  },
  {
    "enumName": "WRENCH",
    "name": "wrench",
    "boxes": [
      [
        6,
        1,
        6,
        10,
        11,
        10,
        "steel"
      ],
      [
        4,
        10,
        6,
        12,
        12,
        10,
        "steel"
      ],
      [
        4,
        12,
        6,
        6,
        15,
        10,
        "silver"
      ],
      [
        10,
        12,
        6,
        12,
        15,
        10,
        "silver"
      ],
      [
        5,
        3,
        5,
        11,
        6,
        11,
        "amber"
      ]
    ],
    "id": 721014
  },
  {
    "enumName": "HAMMER",
    "name": "hammer",
    "boxes": [
      [
        6,
        1,
        6,
        10,
        12,
        10,
        "dark"
      ],
      [
        2,
        11,
        4,
        14,
        15,
        12,
        "steel"
      ],
      [
        2,
        11,
        3,
        5,
        15,
        13,
        "amber"
      ],
      [
        11,
        11,
        3,
        14,
        15,
        13,
        "silver"
      ]
    ],
    "id": 721015
  },
  {
    "enumName": "DRILL",
    "name": "drill",
    "boxes": [
      [
        5,
        1,
        6,
        11,
        8,
        10,
        "dark"
      ],
      [
        4,
        7,
        4,
        12,
        12,
        12,
        "amber"
      ],
      [
        3,
        12,
        5,
        6,
        15,
        11,
        "steel"
      ],
      [
        10,
        12,
        5,
        13,
        15,
        11,
        "steel"
      ],
      [
        6,
        8,
        3,
        10,
        10,
        4,
        "cyan"
      ]
    ],
    "id": 721016
  },
  {
    "enumName": "CIRCUIT",
    "name": "circuit",
    "boxes": [
      [
        5,
        2,
        5,
        11,
        10,
        11,
        "dark"
      ],
      [
        4,
        7,
        4,
        12,
        11,
        12,
        "cyan"
      ],
      [
        4,
        11,
        7,
        6,
        15,
        9,
        "silver"
      ],
      [
        10,
        11,
        7,
        12,
        15,
        9,
        "silver"
      ],
      [
        7,
        3,
        4,
        9,
        6,
        5,
        "amber"
      ]
    ],
    "id": 721017
  },
  {
    "enumName": "CORER",
    "name": "corer",
    "boxes": [
      [
        5,
        2,
        5,
        11,
        11,
        11,
        "steel"
      ],
      [
        4,
        6,
        4,
        12,
        10,
        12,
        "amber"
      ],
      [
        6,
        11,
        6,
        10,
        15,
        10,
        "silver"
      ],
      [
        7,
        10,
        4,
        9,
        12,
        5,
        "cyan"
      ]
    ],
    "id": 721018
  },
  {
    "enumName": "SCOOP",
    "name": "scoop",
    "boxes": [
      [
        6,
        1,
        6,
        10,
        11,
        10,
        "dark"
      ],
      [
        3,
        10,
        5,
        13,
        14,
        11,
        "steel"
      ],
      [
        3,
        13,
        4,
        5,
        15,
        12,
        "silver"
      ],
      [
        11,
        13,
        4,
        13,
        15,
        12,
        "silver"
      ],
      [
        5,
        4,
        5,
        11,
        6,
        11,
        "amber"
      ]
    ],
    "id": 721019
  },
  {
    "enumName": "SAMPLER",
    "name": "sampler",
    "boxes": [
      [
        5,
        2,
        5,
        11,
        13,
        11,
        "steel"
      ],
      [
        4,
        5,
        4,
        12,
        10,
        12,
        "cyan"
      ],
      [
        6,
        13,
        6,
        10,
        15,
        10,
        "silver"
      ],
      [
        4,
        2,
        4,
        12,
        4,
        12,
        "violet"
      ]
    ],
    "id": 721020
  }
]''')
PALETTE = {"dark":(35,43,49),"steel":(99,117,126),"silver":(175,192,196),
           "amber":(212,144,44),"cyan":(31,213,201),"violet":(158,94,210)}
FACES=("north","south","east","west","up","down")

def png(rgb):
    def chunk(kind, data):
        return struct.pack(">I",len(data))+kind+data+struct.pack(">I",zlib.crc32(kind+data)&0xffffffff)
    pixels=bytearray()
    for y in range(16):
        pixels.append(0)
        for x in range(16):
            offset=-20 if x in (0,15) or y in (0,15) else 12 if (x+y)%7==0 else 0
            pixels.extend(max(0,min(255,c+offset)) for c in rgb)
    return b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",16,16,8,2,0,0,0))+chunk(b"IDAT",zlib.compress(pixels,9))+chunk(b"IEND",b"")

def append_art(out, overrides, js, root):
    names=set();ids=set()
    # Validate explicit Java mapping, not enum ordinal.
    java=(root/"src/main/java/dev/cyberspace/paper/DistrictArt.java").read_text(encoding="utf-8")
    for key,rgb in PALETTE.items():
        out["assets/cyberspace/textures/item/industrial/"+key+".png"]=png(rgb)
    for entry in DESIGNS:
        name,mid=entry["name"],entry["id"]
        assert name not in names and mid not in ids and ("case "+entry["enumName"]+" -> "+str(mid)+";") in java
        names.add(name);ids.add(mid)
        elements=[]
        for x,y,z,X,Y,Z,t in entry["boxes"]:
            assert 0<=x<X<=16 and 0<=y<Y<=16 and 0<=z<Z<=16 and t in PALETTE
            elements.append({"from":[x,y,z],"to":[X,Y,Z],"faces":{face:{"texture":"#"+t} for face in FACES}})
        model={"parent":"minecraft:block/block","textures":{k:"cyberspace:item/industrial/"+k for k in PALETTE},
               "elements":elements,"display":{"gui":{"rotation":[15,35,-30],"scale":[.94,.94,.94]},
               "fixed":{"scale":[.9,.9,.9]},"thirdperson_righthand":{"rotation":[0,90,0],"translation":[0,2,0],"scale":[.65,.65,.65]},
               "firstperson_righthand":{"rotation":[0,105,0],"translation":[1,2,0],"scale":[.82,.82,.82]},
               "firstperson_lefthand":{"rotation":[0,-105,0],"translation":[1,2,0],"scale":[.82,.82,.82]}}}
        out["assets/cyberspace/models/item/industrial/"+name+".json"]=js(model)
        overrides.append({"predicate":{"custom_model_data":mid},"model":"cyberspace:item/industrial/"+name})
    assert len(names)==20 and len({json.dumps(d["boxes"]) for d in DESIGNS})==20
    weapon=(root.parent/"src/main/java/dev/cyberspace/core/CombatRules.java").read_text(encoding="utf-8")
    tools=(root/"src/main/java/dev/cyberspace/paper/AdvancedRecovery.java").read_text(encoding="utf-8")
    import re
    assert {d["enumName"] for d in DESIGNS[:13]}==set(re.findall(r'^\s*([A-Z_]+)\("[^"]+","[^"]+",Family\.',weapon,re.M))
    assert {d["enumName"] for d in DESIGNS[14:]}==set(re.findall(r'^\s*([A-Z_]+)\("[^"]+",[23],\d+,\d+,\d+,\d+,\d+,\d+\)',tools,re.M))
