#!/usr/bin/env python3
"""Reject a successful exit if any mandatory GameTest marker is absent."""
import argparse
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = ROOT / "tools/gametest-markers.json"
MARKER = re.compile(r"(?<![A-Za-z0-9_])CV_GT_PASS ([a-z0-9_]+)(?=\s|$)")

def missing_markers(text, manifest, profile):
    common = manifest["common"]
    extras = manifest.get(profile, [])
    if not common or len(common) != len(set(common)):
        raise ValueError("Empty or duplicate required GameTest markers")
    observed = {m.group(1) for m in MARKER.finditer(text)}
    missing = [name for name in common if name not in observed]
    for requirement in extras:
        if " " in requirement:
            if not re.search(r"(?<![A-Za-z0-9_])CV_GT_PASS " + re.escape(requirement) + r"(?=\s|$)", text):
                missing.append(requirement)
        elif requirement not in observed:
            missing.append(requirement)
    return missing

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("log", type=Path)
    parser.add_argument("--profile", choices=("baseline", "framedblocks", "tacz"), required=True)
    args = parser.parse_args()
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    missing = missing_markers(args.log.read_text(encoding="utf-8", errors="replace"), manifest, args.profile)
    if missing:
        raise SystemExit("Missing required GameTest evidence: " + ", ".join(missing))
    print(f"ND_GAMETEST_PASS profile={args.profile} required={len(manifest['common']) + len(manifest.get(args.profile, []))}")

if __name__ == "__main__":
    main()
