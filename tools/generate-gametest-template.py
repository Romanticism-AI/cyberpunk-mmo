#!/usr/bin/env python3
"""Produce the original flat structure template as deterministic gzip NBT, no dependencies."""
import gzip, struct
from pathlib import Path
I=lambda n:struct.pack('>i',n)
S=lambda s:struct.pack('>H',len(s.encode()))+s.encode()
T=lambda tag,name,value:bytes([tag])+S(name)+value
INT=lambda name,n:T(3,name,I(n))
STR=lambda name,s:T(8,name,S(s))
LIST=lambda name,tag,values:T(9,name,bytes([tag])+I(len(values))+b''.join(values))
END=b'\0'
W,H,D=12,5,11
palette=[STR('Name',v)+END for v in ('minecraft:stone','minecraft:air')]
blocks=[]
for y in range(H):
    for z in range(D):
        for x in range(W):
            blocks.append(LIST('pos',3,[I(x),I(y),I(z)])+INT('state',0 if y==0 else 1)+END)
root=T(10,'',INT('DataVersion',3955)+LIST('size',3,[I(W),I(H),I(D)])+LIST('palette',10,palette)+LIST('blocks',10,blocks)+LIST('entities',10,[])+END)
p=Path(__file__).resolve().parents[1]/'src/main/resources/data/cyberspace/structure/lab_flat.nbt'
p.parent.mkdir(parents=True,exist_ok=True)
p.write_bytes(gzip.compress(root,mtime=0))
print(p, len(root), 'raw bytes')
