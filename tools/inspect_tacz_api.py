"""Inspect pinned official release and source archive without redistributing or executing it."""
import hashlib
import json
import re
import zipfile
from pathlib import Path
from prepare_modpack import get, require, check_url, load_profile, validate_version, ROOT, MAX_BYTES

profile = load_profile("tacz-evaluation")
mod = profile["mods"][0]
metadata = json.loads(get("https://api.modrinth.com/v2/version/" + mod["versionId"], 2*1024*1024))
primary = validate_version(mod, metadata, profile)
sources = [f for f in metadata["files"] if f["filename"].endswith("-sources.jar")]
require(len(sources) == 1, "Expected exact-version sources archive")
out = ROOT / "build/tacz-api-audit"
out.mkdir(parents=True, exist_ok=True)

def checked_download(f):
    require(0 < f["size"] <= MAX_BYTES, "Invalid size")
    check_url(f["url"])
    require(re.fullmatch(r"[A-Za-z0-9_.+ -]+\.jar", f["filename"]), "Unsafe filename")
    data = get(f["url"], f["size"])
    require(len(data) == f["size"], "Size mismatch")
    for alg in ("sha1", "sha512"):
        require(hashlib.new(alg,data).hexdigest() == f["hashes"][alg], "Checksum mismatch")
    path = out / f["filename"]
    path.write_bytes(data)
    return path

jar, source = checked_download(primary), checked_download(sources[0])
with zipfile.ZipFile(jar) as binary, zipfile.ZipFile(source) as src:
    entries = src.namelist()
    interfaces = {}
    for name in ("IGunOperator", "IGun"):
        choices = [p for p in entries if p.endswith("/" + name + ".java") and "/api/" in p]
        require(len(choices) == 1, "Missing or ambiguous API: "+name)
        info = src.getinfo(choices[0])
        require(info.file_size < 512*1024, "Oversized interface")
        text = src.read(info).decode("utf-8")
        require("interface "+name in text, "Not expected interface")
        classpath = choices[0].removesuffix(".java") + ".class"
        require(any(p.endswith(classpath) for p in binary.namelist()), "API absent from runtime")
        # Report declaration names only, not source or bundled asset contents.
        declarations = sorted(set(re.findall(r"\b([A-Za-z_$][\w$]*)\s*\([^{};]*\)\s*(?:;|\{)", re.sub(r"/\*.*?\*/|//[^\n]*", "", text, flags=re.S))))
        interfaces[name] = {"source": choices[0], "methods": declarations}
    events = sorted(p for p in entries if "/api/event/" in p and p.endswith(".java"))
    required = {"GunShootEvent","GunFireEvent","GunMeleeEvent","GunReloadEvent","EntityHurtByGunEvent","GunFirePostEvent"}
    require(required <= {Path(p).stem for p in events}, "Required TaCZ event API missing")
    for name in required:
        require(any(p.endswith("/"+name+".class") for p in binary.namelist()), "Missing event class "+name)
    report = {"version": metadata["version_number"], "id": metadata["id"], "runtime_sha512": primary["hashes"]["sha512"],
              "source_sha512": sources[0]["hashes"]["sha512"], "interfaces": interfaces, "events": events,
              "status":"static inspection only; no combat backend enabled"}
    (out / "api-report.json").write_text(json.dumps(report,indent=2)+"\n")
    print(json.dumps(report,indent=2))
