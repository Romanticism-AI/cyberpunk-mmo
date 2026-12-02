#!/usr/bin/env python3
"""Run all standalone Java policy suites from one checked-in manifest on any OS."""
import json
import subprocess
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

def main():
    config = json.loads((ROOT / "tools/core-test-manifest.json").read_text(encoding="utf-8"))
    sources, suites = config["sources"], config["suites"]
    if not sources or not suites or len(set(sources)) != len(sources) or len(set(suites)) != len(suites):
        raise SystemExit("Empty or duplicated core test manifest")
    declared = {str(p.relative_to(ROOT)).replace("\\", "/") for p in (ROOT / "src/test/java").rglob("*Test.java")}
    included = {"src/test/java/" + s.replace(".", "/") + ".java" for s in suites}
    if declared != included or not included.issubset(sources):
        raise SystemExit(f"Standalone test manifest drift: missing={declared-included}, stale={included-declared}")
    for source in sources:
        if not source.startswith(("src/main/java/", "src/test/java/")) or not (ROOT / source).is_file():
            raise SystemExit(f"Missing source: {source}")
    build = ROOT / "build"
    build.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="core-test-", dir=build) as classes:
        subprocess.run(["javac", "--release", "21", "-encoding", "UTF-8", "-d", classes, *sources], cwd=ROOT, check=True)
        for suite in suites:
            print(f"CORE_SUITE {suite}", flush=True)
            subprocess.run(["java", "-cp", classes, suite], cwd=ROOT, check=True)
    print(f"ND_CORE_PASS suites={len(suites)}", flush=True)

if __name__ == "__main__":
    main()
