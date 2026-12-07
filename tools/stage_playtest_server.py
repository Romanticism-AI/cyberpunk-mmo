"""Prepare a fresh dedicated-server directory from a trusted private playtest ZIP.
Uses only an already installed client; never downloads or runs JARs, accepts EULA,
changes account authentication, or overwrites an existing world.
"""
import argparse
import hashlib
import io
import json
import re
import shutil
import sys
import zipfile
from pathlib import Path
from check_mod_parity import inventory, compare
from check_tacz_export import EXPECTED

PACK = "cyberspace-tacz-evaluation.mrpack"
WORLD = "district-01-tacz-evaluation.zip"
CONFIG = "config/neon-district-arsenal.json"
MEMBERS = {PACK, WORLD, "LEEME.md"}
MAX_MEMBER = 256 * 1024 * 1024
WORLD_GENERATOR = {"biome": "minecraft:the_void", "layers": [{"block": "minecraft:bedrock", "height": 1}], "structure_overrides": []}
PROPERTIES = ("online-mode=true\nwhite-list=true\nenforce-whitelist=true\n"
              "level-name=world\nlevel-type=minecraft:flat\n"
              'generator-settings={"biome":"minecraft:the_void","layers":[{"block":"minecraft:bedrock","height":1}],"structure_overrides":[]}\n'
              "generate-structures=false\ngamemode=survival\n"
              "spawn-protection=0\nforce-gamemode=true\n")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def unique_json(raw):
    def pairs(items):
        result = {}
        for key, value in items:
            require(key not in result, f"duplicate JSON key: {key}")
            result[key] = value
        return result
    return json.loads(raw, object_pairs_hook=pairs)


def digest(raw):
    return hashlib.sha512(raw).hexdigest()


def bounded_entries(z):
    names = z.namelist()
    require(len(names) == len(set(names)), "duplicate ZIP entries")
    require(sum(e.file_size for e in z.infolist()) <= MAX_MEMBER * 2, "ZIP too large")
    require(all(e.file_size <= MAX_MEMBER for e in z.infolist()), "ZIP member too large")
    return set(names)


def read_bundle(bundle):
    with zipfile.ZipFile(bundle) as z:
        require(bounded_entries(z) == MEMBERS | {"sha512.json"}, "unexpected playtest bundle entries")
        hashes = unique_json(z.read("sha512.json"))
        require(set(hashes) == MEMBERS, "incomplete bundle checksums")
        data = {n: z.read(n) for n in MEMBERS}
        require(all(digest(data[n]) == hashes[n] for n in MEMBERS), "bundle checksum mismatch")
    with zipfile.ZipFile(io.BytesIO(data[PACK])) as z:
        names = bounded_entries(z)
        index = unique_json(z.read("modrinth.index.json"))
        require(index["dependencies"] == {"minecraft": "1.21.1", "neoforge": "21.1.267"}, "wrong platform")
        require(index["formatVersion"] == 1 and index["game"] == "minecraft", "invalid launcher index")
        require(len(index["files"]) == 1, "expected exactly one external dependency in this profile")
        external = index["files"][0]
        require(external["env"] == {"client": "required", "server": "required"}, "external side mismatch")
        require(re.fullmatch(r"mods/[A-Za-z0-9_.+ -]+\.jar", external["path"]), "unsafe external path")
        require(re.fullmatch(r"[a-f0-9]{128}", external["hashes"]["sha512"]), "invalid external checksum")
        require(0 < external["fileSize"] <= MAX_MEMBER, "invalid external size")
        own = [n for n in names if re.fullmatch(r"overrides/mods/cyberspace-[A-Za-z0-9_.+ -]+\.jar", n)]
        require(len(own) == 1, "expected one native Cyberspace JAR")
        require(names == {"modrinth.index.json", "overrides/" + CONFIG, own[0]}, "unexpected launcher override")
        config = z.read("overrides/" + CONFIG)
        require(unique_json(config) == {"schema": 1, "enabled": True, "assets": EXPECTED}, "unexpected arsenal selection")
        native = z.read(own[0])
    with zipfile.ZipFile(io.BytesIO(data[WORLD])) as z:
        names = bounded_entries(z)
        functions = {"build", "preflight", "build_checked", "geometry", "housing_build",
                     "housing_preflight", "housing_geometry", "frontier_build",
                     "frontier_preflight", "frontier_geometry", "urban_build", "urban_preflight", "urban_geometry", "place_native", "place_native_checked", "u01_lower"}
        require("pack.mcmeta" in names and all(f"data/cyberspace_map/function/{n}.mcfunction" in names for n in functions),
                "incomplete alpha district datapack")
        require(all(f"data/cyberspace_map/structure/district/tile_{x}_{y}.nbt" in names
                    for x in range(3) for y in range(2)), "incomplete district tiles")
        require(z.testzip() is None, "damaged district datapack")
    return {"native": native, "native_name": Path(own[0]).name,
            "external": external, "config": config, "world": data[WORLD]}


def validate_client(client, payload):
    mods, errors = inventory(client / "mods")
    require(not errors, "; ".join(errors))
    require(set(mods) == {"cyberspace", "tacz"}, "client must contain exactly Cyberspace and TaCZ (clean profile)")
    require(all(len(entry["ids"]) == 1 for entry in mods.values()), "unexpected multi-mod JAR")
    own = client / "mods" / mods["cyberspace"]["jar"]
    external = client / "mods" / mods["tacz"]["jar"]
    require(own.stat().st_size <= MAX_MEMBER and digest(own.read_bytes()) == digest(payload["native"]), "client native JAR differs from bundle")
    expected = payload["external"]
    require(external.stat().st_size == expected["fileSize"], "client TaCZ size differs from bundle")
    with external.open("rb") as stream:
        require(hashlib.file_digest(stream, "sha512").hexdigest() == expected["hashes"]["sha512"], "client TaCZ hash differs from bundle")
    config = client / CONFIG
    require(config.is_file() and config.stat().st_size <= 16384, "missing or oversized client arsenal configuration")
    require(unique_json(config.read_bytes()) == unique_json(payload["config"]), "client arsenal configuration differs")
    return external


def read_properties(path, protected):
    """Interpret Java Properties' key separators and escapes for safety-critical keys.

    Continuations are deliberately refused; staged and Java-rewritten files use
    single physical lines. Reject ambiguous aliases such as online\-mode.
    """
    require(path.is_file() and path.stat().st_size <= 65536, "missing server properties")

    def unescape(raw):
        out = []
        i = 0
        while i < len(raw):
            ch = raw[i]
            i += 1
            if ch != "\\":
                out.append(ch)
                continue
            require(i < len(raw), "unsupported property continuation")
            ch = raw[i]
            i += 1
            if ch == "u":
                code = raw[i:i+4]
                require(re.fullmatch(r"[0-9a-fA-F]{4}", code), "invalid property Unicode escape")
                out.append(chr(int(code, 16)))
                i += 4
            else:
                out.append({"t": "\t", "n": "\n", "r": "\r", "f": "\f"}.get(ch, ch))
        return "".join(out)

    found = {}
    for line in re.split(r"\r\n|\r|\n", path.read_text(encoding="iso-8859-1")):
        line = line.lstrip(" \t\f")
        if not line or line.startswith(("#", "!")):
            continue
        # Java treats an odd number of trailing backslashes as a continuation.
        require((len(line) - len(line.rstrip("\\"))) % 2 == 0, "unsupported property continuation")
        i = 0
        while i < len(line) and line[i] not in "=:\t\f ":
            i += 2 if line[i] == "\\" else 1
        key = unescape(line[:i])
        value = line[i:].lstrip(" \t\f")
        if value.startswith(("=", ":")):
            value = value[1:].lstrip(" \t\f")
        if key in protected:
            require(key not in found, "duplicate server property: " + key)
            found[key] = unescape(value)
    return found


def verify_properties(server):
    wanted = {"online-mode": "true", "white-list": "true",
              "enforce-whitelist": "true", "level-name": "world",
              "spawn-protection": "0", "force-gamemode": "true", "gamemode": "survival",
              "level-type": "minecraft:flat", "generate-structures": "false"}
    found = read_properties(server / "server.properties", set(wanted) | {"generator-settings"})
    generator = found.pop("generator-settings", None)
    require(found == wanted, "server authentication, whitelist, survival, spawn protection or flat world differs")
    require(generator is not None and unique_json(generator) == WORLD_GENERATOR, "server void generator differs")

def verify(client, server, payload):
    verify_properties(server)
    validate_client(client, payload)
    report = compare(client / "mods", server / "mods", required=["cyberspace", "tacz"])
    require(report["ok"], "; ".join(report["errors"]))
    config = server / CONFIG
    require(config.is_file() and config.stat().st_size <= 16384, "missing server arsenal configuration")
    require(unique_json(config.read_bytes()) == unique_json(payload["config"]), "server arsenal configuration differs")
    world = server / "world/datapacks" / WORLD
    require(world.is_file() and world.stat().st_size == len(payload["world"])
            and digest(world.read_bytes()) == digest(payload["world"]), "server district datapack differs")
    return report


def stage(client, server, payload):
    external = validate_client(client, payload)
    require(server.parent.is_dir(), "server parent directory must already exist")
    # Exclusive creation: never reuse or remove a pre-existing destination.
    server.mkdir(exist_ok=False)
    try:
        (server / "mods").mkdir()
        (server / CONFIG).parent.mkdir()
        (server / "world/datapacks").mkdir(parents=True)
        (server / "mods" / payload["native_name"]).write_bytes(payload["native"])
        shutil.copyfile(external, server / payload["external"]["path"])
        (server / CONFIG).write_bytes(payload["config"])
        (server / "world/datapacks" / WORLD).write_bytes(payload["world"])
        (server / "server.properties").write_text(PROPERTIES, encoding="utf-8")
        report = verify(client, server, payload)
        return report
    except Exception:
        shutil.rmtree(server)
        raise


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("bundle", type=Path)
    parser.add_argument("client", type=Path, help="imported launcher instance root, not mods directory")
    parser.add_argument("server", type=Path, help="new dedicated-server directory")
    parser.add_argument("--verify-only", action="store_true")
    args = parser.parse_args(argv)
    try:
        payload = read_bundle(args.bundle)
        report = (verify if args.verify_only else stage)(args.client, args.server, payload)
    except (OSError, ValueError, TypeError, KeyError, zipfile.BadZipFile) as exc:
        print(f"ND_SERVER_PREFLIGHT_FAIL: {exc}", file=sys.stderr)
        return 1
    print(json.dumps(report, indent=2))
    print("ND_SERVER_PREFLIGHT_PASS: identical required JARs, arsenal config and district datapack")
    return 0


if __name__ == "__main__":
    sys.exit(main())
