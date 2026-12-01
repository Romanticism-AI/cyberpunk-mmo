#!/usr/bin/env python3
"""Offline NeoForge client/server mod parity check. Never loads or modifies jars."""
import argparse
import hashlib
import json
import re
import sys
import tomllib
import zipfile
from pathlib import Path

MOD_ID = re.compile(r"[a-z][a-z0-9_]{1,63}")
META = "META-INF/neoforge.mods.toml"
MAX_META = 256 * 1024


def inventory(directory):
    mods, errors = {}, []
    if not directory.is_dir():
        return mods, [f"not a directory: {directory}"]
    try:
        jars = sorted(directory.iterdir())
    except OSError as exc:
        return mods, [str(exc)]
    for jar in jars:
        if jar.suffix.lower() != ".jar":
            continue
        try:
            if jar.is_symlink() or not jar.is_file():
                raise ValueError("not a regular file")
            with zipfile.ZipFile(jar) as archive:
                entries = [e for e in archive.infolist() if e.filename == META]
                if len(entries) != 1 or entries[0].file_size > MAX_META:
                    raise ValueError("expected exactly one bounded NeoForge metadata entry")
                meta = tomllib.loads(archive.read(entries[0]).decode("utf-8"))
            declared = meta.get("mods", [])
            ids = [m["modId"] for m in declared]
            if not ids or len(ids) != len(set(ids)) or any(not MOD_ID.fullmatch(i) for i in ids):
                raise ValueError("missing, duplicate or invalid mod IDs")
            with jar.open("rb") as stream:
                digest = hashlib.file_digest(stream, "sha256").hexdigest()
            for mod_id in ids:
                if mod_id in mods:
                    errors.append(f"duplicate mod ID {mod_id}: {mods[mod_id]['jar']} and {jar.name}")
                else:
                    mods[mod_id] = {"jar": jar.name, "sha256": digest, "ids": sorted(ids)}
        except (OSError, ValueError, KeyError, TypeError, RuntimeError, zipfile.BadZipFile) as exc:
            errors.append(f"{jar.name}: {exc}")
    return mods, errors


def compare(client, server, client_only=(), server_only=(), required=()):
    c, ce = inventory(client)
    s, se = inventory(server)
    errors = [f"client: {e}" for e in ce] + [f"server: {e}" for e in se]
    ca, sa = set(client_only), set(server_only)
    if ca & sa:
        errors.append("side exceptions overlap: " + ", ".join(sorted(ca & sa)))
    if any(not MOD_ID.fullmatch(i) for i in ca | sa):
        errors.append("invalid side exception ID")
    shared, exceptions = [], []
    for mod_id in sorted(set(c) | set(s) | ca | sa):
        a, b = c.get(mod_id), s.get(mod_id)
        if mod_id in ca or mod_id in sa:
            expected, other = (a, b) if mod_id in ca else (b, a)
            side = "client" if mod_id in ca else "server"
            allowed = ca if side == "client" else sa
            if expected is None or other is not None or not set(expected["ids"]) <= allowed:
                errors.append(f"{mod_id}: invalid {side}-only exception (missing, shared, or mixed jar)")
            else:
                exceptions.append({"id": mod_id, "side": side, **expected})
        elif a is None or b is None:
            errors.append(f"{mod_id}: missing on {'client' if a is None else 'server'}")
        elif a["sha256"] != b["sha256"]:
            errors.append(f"{mod_id}: SHA-256 mismatch ({a['jar']} vs {b['jar']})")
        else:
            shared.append({"id": mod_id, "sha256": a["sha256"], "client": a["jar"], "server": b["jar"]})
    missing = set(required) - {entry["id"] for entry in shared}
    if missing:
        errors.append("required shared mods not verified: " + ", ".join(sorted(missing)))
    if not shared:
        errors.append("no verified shared mods")
    return {"ok": not errors, "shared": shared, "exceptions": exceptions, "errors": errors}


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("client", type=Path, help="client mods directory")
    parser.add_argument("server", type=Path, help="server mods directory")
    parser.add_argument("--client-only", action="append", default=[], metavar="MOD_ID")
    parser.add_argument("--server-only", action="append", default=[], metavar="MOD_ID")
    parser.add_argument("--require", action="append", default=[], metavar="MOD_ID", help="require identical mod on both sides")
    args = parser.parse_args(argv)
    report = compare(args.client, args.server, args.client_only, args.server_only, args.require)
    print(json.dumps(report, indent=2, ensure_ascii=False))
    return 0 if report["ok"] else 1


if __name__ == "__main__":
    sys.exit(main())
