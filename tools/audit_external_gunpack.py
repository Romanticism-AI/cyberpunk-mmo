"""Read-only inventory of a user-acquired external Minecraft content archive.

Never extract files, run scripts, modify content, or install anything.
Reports only resource identifiers, presence of visual resources and review blockers.
"""
import argparse
import json
import re
import hashlib
import stat
import zipfile
from pathlib import Path, PurePosixPath

MAX_ARCHIVE=150*1024*1024
MAX_EXPANDED=600*1024*1024
MAX_JSON=512*1024
MAX_ENTRIES=20000
ID=re.compile(r"^[a-z0-9_.-]+:[a-z0-9_./-]+$")

def require(ok,why):
    if not ok:raise ValueError(why)

def digest(path):
    with path.open("rb") as f:return hashlib.file_digest(f,"sha512").hexdigest()

def inspect(path):
    require(path.is_file() and path.stat().st_size<=MAX_ARCHIVE,"Missing or oversized archive")
    with zipfile.ZipFile(path) as z:
        infos=z.infolist()
        require(len(infos)<=MAX_ENTRIES,"Too many entries")
        require(sum(i.file_size for i in infos)<=MAX_EXPANDED,"Expanded size exceeds limit")
        names=set()
        for i in infos:
            n=i.filename
            require(n and not n.startswith("/") and "\\" not in n and ":" not in n and ".." not in PurePosixPath(n).parts,"Unsafe path")
            require(not stat.S_ISLNK(i.external_attr>>16) and not i.flag_bits&1,"Symlink or encrypted entry")
            require(n not in names,"Duplicate entry "+n);names.add(n)
        metas=[n for n in names if n.endswith("gunpack.meta.json") and PurePosixPath(n).name=="gunpack.meta.json"]
        require(len(metas)==1,"Expected one TaCZ pack root")
        root=metas[0].removesuffix("gunpack.meta.json")
        def read_json(n):
            require(n in names,"Missing "+n)
            require(z.getinfo(n).file_size<=MAX_JSON,"Oversized JSON "+n)
            return json.loads(z.read(n))
        meta=read_json(metas[0])
        require(isinstance(meta,dict),"Invalid pack metadata")
        def parse_ref(value,ns):
            if not isinstance(value,str):return None
            value=value if ":" in value else ns+":"+value
            return value.split(":",1) if ID.fullmatch(value) and ".." not in PurePosixPath(value.split(":",1)[1]).parts else None
        def exists(prefix,ref,suffix,ns):
            part=parse_ref(ref,ns)
            return bool(part and root+"assets/"+part[0]+"/"+prefix+"/"+part[1]+suffix in names)
        rows=[]
        for n in sorted(names):
            m=re.fullmatch(re.escape(root)+r"data/([a-z0-9_.-]+)/index/guns/([a-z0-9_./-]+)\.json",n)
            if not m:continue
            ns,key=m.groups();j=read_json(n)
            require(isinstance(j,dict),"Invalid index "+n)
            display_ref=parse_ref(j.get("display"),ns);display={}
            if display_ref:
                p=root+"assets/"+display_ref[0]+"/display/guns/"+display_ref[1]+".json"
                if p in names:display=read_json(p)
            require(isinstance(display,dict),"Invalid display "+n)
            rows.append({"id":ns+":"+key,
                "display_present":bool(display),
                "model_present":exists("geo_models",display.get("model"),".json",ns),
                "texture_present":exists("textures",display.get("texture"),".png",ns),
                "animation_present":exists("animations",display.get("animation"),".animation.json",ns),
                "declares_default_animation":bool(display.get("use_default_animation")),
                "requires_runtime_render_check":True})
        require(rows,"No supported 1.21.1 gun index paths found")
        scripts=[n for n in sorted(names) if n.endswith((".lua",".js",".class",".jar",".dll",".so"))]
        content=[n for n in sorted(names) if re.search(r"/(?:recipes?|loot_tables?|advancements?|functions?|tags)/",n)]
        return {"archive":path.name,"sha512":digest(path),"index_count":len(rows),"resources":rows,
            "script_or_executable_entries":len(scripts),"gameplay_content_entries":len(content),
            "status":"REVIEW_REQUIRED","note":"No installation, no license approval, no compatibility or animation certification. Missing references may be supplied by another required pack."}

def selftest():
    import tempfile
    with tempfile.TemporaryDirectory() as tmp:
        p=Path(tmp)/"fixture.zip"
        def make(extra=None):
            with zipfile.ZipFile(p,"w") as z:
                for n,v in {"gunpack.meta.json":{},"data/test/index/guns/fixture.json":{"display":"test:fixture"},
                    "assets/test/display/guns/fixture.json":{"model":"test:fixture","texture":"test:fixture","animation":"test:fixture"},
                    "assets/test/geo_models/fixture.json":{},"assets/test/animations/fixture.animation.json":{}}.items():z.writestr(n,json.dumps(v))
                z.writestr("assets/test/textures/fixture.png",b"not a real image")
                if extra:z.writestr(extra,b"x")
        make();r=inspect(p);assert r["index_count"]==1 and r["resources"][0]["model_present"] and r["status"]=="REVIEW_REQUIRED"
        make("assets/test/scripts/fixture.lua");assert inspect(p)["script_or_executable_entries"]==1
        make("../escape");rejected=False
        try:inspect(p)
        except ValueError:rejected=True
        assert rejected
    print("ND_PACK_AUDIT_PASS safe metadata inspection")

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive",nargs="?",type=Path)
    parser.add_argument("--output",type=Path)
    parser.add_argument("--self-test",action="store_true")
    args=parser.parse_args()
    if args.self_test:selftest()
    else:
        if not args.archive:parser.error("An archive or --self-test is required")
        data=json.dumps(inspect(args.archive),ensure_ascii=False,indent=2)
        if args.output:args.output.write_text(data+"\n",encoding="utf8")
        print(data)
