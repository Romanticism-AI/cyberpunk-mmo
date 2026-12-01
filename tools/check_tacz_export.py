"""Verify launcher export contains an explicit enabled installation config, not laboratory gunpacks."""
import json
import sys
import zipfile
from pathlib import Path

EXPECTED={"sidearm":"tacz:glock_17","compact":"tacz:ump45","repeater":"tacz:m4a1","scatter":"tacz:m870","precision":"tacz:m700"}

def check(path):
    with zipfile.ZipFile(path) as z:
        names=z.namelist()
        assert len(names)==len(set(names)), "Duplicate entries"
        index=json.loads(z.read("modrinth.index.json"))
        assert index["dependencies"]=={"minecraft":"1.21.1","neoforge":"21.1.267"}
        assert len(index["files"])==1 and index["files"][0]["path"].endswith(".jar")
        assert index["files"][0]["env"]=={"client":"required","server":"required"}
        assert all(url.startswith("https://cdn.modrinth.com/") for url in index["files"][0]["downloads"])
        config=json.loads(z.read("overrides/config/neon-district-arsenal.json"))
        assert config=={"schema":1,"enabled":True,"assets":EXPECTED}
        assert not any("/tacz/" in n or "nd_preview" in n or "nd_arsenal" in n for n in names)
        assert len([n for n in names if n.startswith("overrides/mods/") and n.endswith(".jar")])==1
    print("ND_EXPORT_PASS official resource selection, no lab gunpack")

if __name__=="__main__":check(Path(sys.argv[1]))
