"""Prepare a pinned Modrinth profile; download only approved version files.
No third-party jar is committed. Fail closed on metadata/dependency/hash errors.
"""
import argparse
import hashlib
import json
import re
import shutil
import tempfile
import urllib.request
import urllib.parse
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MAX_BYTES = 150 * 1024 * 1024
HOSTS = {"api.modrinth.com", "cdn.modrinth.com"}

def require(condition, message):
    if not condition:
        raise ValueError(message)

def check_url(url):
    p = urllib.parse.urlsplit(url)
    require(p.scheme == "https" and p.hostname in HOSTS and not p.username
            and not p.password and p.port in (None, 443), f"Unapproved URL: {url}")

class SafeRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        check_url(newurl)
        return super().redirect_request(req, fp, code, msg, headers, newurl)

OPENER = urllib.request.build_opener(SafeRedirect())

def get(url, limit):
    check_url(url)
    req = urllib.request.Request(url, headers={"User-Agent": "Romanticism-AI/cyberpunk-mmo integration CI (GitHub)"})
    with OPENER.open(req, timeout=60) as response:
        check_url(response.geturl())
        data = response.read(limit + 1)
    require(len(data) <= limit, "Download exceeds size limit")
    return data

def load_profile(name):
    require(re.fullmatch(r"[a-z][a-z0-9-]*", name), "Invalid profile name")
    p = json.loads((ROOT / "modpack/profiles" / (name + ".json")).read_text())
    require((p["minecraft"], p["neoforge"]) == ("1.21.1", "21.1.267"), "Platform mismatch")
    for key in ("modId", "projectId", "versionId"):
        values = [m[key] for m in p["mods"]]
        require(len(set(values)) == len(values), "Duplicate " + key)
    for m in p["mods"]:
        require(re.fullmatch(r"[A-Za-z0-9]{8}", m["versionId"]) and
                re.fullmatch(r"[A-Za-z0-9]{8}", m["projectId"]), "Invalid Modrinth ID")
        require(re.fullmatch(r"[a-z][a-z0-9_]*", m["modId"]) and m["modId"] != "cyberspace", "Invalid mod ID")
        require(m["side"] == "both", "Initial profiles require server/client compatible mods")
        require(m["license"] and m["source"] and m["purpose"], "Missing review information")
    return p

def validate_version(m, v, profile):
    require(v["id"] == m["versionId"] and v["project_id"] == m["projectId"], "Wrong version/project")
    require(v["version_number"] == m["version"], "Version label differs")
    require(profile["minecraft"] in v["game_versions"] and "neoforge" in v["loaders"], "Incompatible platform")
    require(v["version_type"] == "release", "Experimental profiles currently require release files")
    for dep in v["dependencies"]:
        if dep["dependency_type"] == "required":
            matching = [d for d in profile["mods"]
                        if (not dep.get("project_id") or d["projectId"] == dep["project_id"])
                        and (not dep.get("version_id") or d["versionId"] == dep["version_id"])
                        and (dep.get("version_id") or dep.get("project_id"))]
            require(bool(matching), f"Required dependency missing from profile: {dep}")
        if dep["dependency_type"] == "incompatible":
            require(not any((dep.get("project_id") and d["projectId"] == dep["project_id"])
                            and (not dep.get("version_id") or d["versionId"] == dep["version_id"])
                            for d in profile["mods"]), f"Incompatible dependency: {dep}")
    files = [f for f in v["files"] if f["primary"] and f["filename"].endswith(".jar")]
    require(len(files) == 1, "Expected exactly one primary jar")
    f = files[0]
    require(0 < f["size"] <= MAX_BYTES, "Invalid jar size")
    require(re.fullmatch(r"[A-Za-z0-9_.+ -]+\.jar", f["filename"]), "Unsafe filename")
    for key, length in (("sha1", 40), ("sha512", 128)):
        require(re.fullmatch(r"[a-f0-9]{" + str(length) + "}", f["hashes"][key]), "Invalid hash")
    if m.get("sha512"):
        require(f["hashes"]["sha512"] == m["sha512"], "Pinned checksum changed")
    check_url(f["url"])
    require(urllib.parse.urlsplit(f["url"]).hostname == "cdn.modrinth.com", "Unexpected file host")
    return f

def prepare(name):
    import tomllib
    profile = load_profile(name)
    output = ROOT / "build/modpack" / name
    output.mkdir(parents=True, exist_ok=True)
    (output / "resolved.json").unlink(missing_ok=True)
    records = []
    names = set()
    with tempfile.TemporaryDirectory(dir=output) as tmp:
        stage = Path(tmp)
        for mod in profile["mods"]:
            v = json.loads(get("https://api.modrinth.com/v2/version/" + mod["versionId"], 2 * 1024 * 1024))
            f = validate_version(mod, v, profile)
            require(f["filename"] not in names, "Duplicate jar filename")
            names.add(f["filename"])
            data = get(f["url"], f["size"])
            require(len(data) == f["size"], "Wrong file size")
            for alg in ("sha1", "sha512"):
                require(hashlib.new(alg, data).hexdigest() == f["hashes"][alg], "Hash mismatch")
            target = stage / f["filename"]
            target.write_bytes(data)
            with zipfile.ZipFile(target) as z:
                info = z.getinfo("META-INF/neoforge.mods.toml")
                require(info.file_size <= 256 * 1024, "Oversized mod metadata")
                meta = tomllib.loads(z.read(info).decode())
                require(mod["modId"] in [x["modId"] for x in meta["mods"]], "Unexpected mod id")
            records.append({"mod": mod, "path": "mods/" + f["filename"],
                            "hashes": f["hashes"], "downloads": [f["url"]], "fileSize": f["size"],
                            "env": {"client": "required", "server": "required"}})
        dest = output / "mods"
        if dest.exists():
            shutil.rmtree(dest)
        dest.mkdir()
        for file in stage.glob("*.jar"):
            shutil.move(file, dest / file.name)
    resolved = {"profile": name, "minecraft": profile["minecraft"], "neoforge": profile["neoforge"], "files": records}
    (output / "resolved.json").write_text(json.dumps(resolved, indent=2) + "\n")
    print(json.dumps(resolved, indent=2))
    return resolved

def export(name, jar):
    p = load_profile(name)
    output = ROOT / "build/modpack" / name
    resolved = json.loads((output / "resolved.json").read_text())
    require([f["mod"] for f in resolved["files"]] == p["mods"], "Prepare current manifest first")
    require(jar.is_file() and jar.suffix == ".jar", "Build our jar first")
    for f in resolved["files"]:
        require(hashlib.sha512((output / f["path"]).read_bytes()).hexdigest() == f["hashes"]["sha512"], "Prepared jar changed")
    index = {"formatVersion": 1, "game": "minecraft", "versionId": "0.1.0-" + name,
             "name": "Una calle viva - " + name,
             "summary": "Private development prototype; use a fresh test world.",
             "dependencies": {"minecraft": p["minecraft"], "neoforge": p["neoforge"]},
             "files": [{k: v for k, v in f.items() if k != "mod"} for f in resolved["files"]]}
    path = output / ("cyberspace-" + name + ".mrpack")
    with zipfile.ZipFile(path, "w", compression=zipfile.ZIP_DEFLATED) as z:
        z.writestr("modrinth.index.json", json.dumps(index, indent=2))
        z.write(jar, "overrides/mods/" + jar.name)
        overrides = ROOT / "modpack/overrides" / name
        if overrides.exists():
            for file in sorted(overrides.rglob("*")):
                require(not file.is_symlink(), "No symlinks in overrides")
                if file.is_file():
                    rel = file.relative_to(overrides)
                    require(rel.parts[0] in {"config", "defaultconfigs", "kubejs", "resourcepacks", "datapacks", "saves"}, "Unapproved override directory")
                    z.write(file, "overrides/" + rel.as_posix())
    print("Exported private development pack:", path)

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("profile")
    parser.add_argument("--export-jar", type=Path)
    args = parser.parse_args()
    if args.export_jar:
        export(args.profile, args.export_jar)
    else:
        prepare(args.profile)
