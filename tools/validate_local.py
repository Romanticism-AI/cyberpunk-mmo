#!/usr/bin/env python3
"""Fail-closed local validation of a clean NEON DISTRICT checkout."""
import argparse
import datetime as dt
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]


def stages(scope, gradle):
    py = sys.executable
    def script(name, *args):
        return [py, "tools/" + name, *args]
    yield "core", script("run_core_tests.py")
    yield "python-tests", [py, "-m", "unittest", "discover", "-s", "tools", "-p", "test_*.py", "-v"]
    if scope == "core":
        return
    yield "arsenal-assets", script("check_arsenal_assets.py")
    yield "gunpack-audit", script("audit_external_gunpack.py", "--self-test")
    yield "tacz-preview", script("build_tacz_preview.py")
    yield "build", [*gradle, "build"]
    yield "baseline-gametest", [*gradle, "runGameTestServer"]
    yield "baseline-markers", script("verify_gametest_markers.py", "@baseline-gametest", "--profile", "baseline")
    if scope == "baseline":
        return
    yield "framedblocks-resolve", script("prepare_modpack.py", "experimental")
    yield "framedblocks-gametest", [*gradle, "-PpackProfile=experimental", "runGameTestServer"]
    yield "framedblocks-markers", script("verify_gametest_markers.py", "@framedblocks-gametest", "--profile", "framedblocks")
    yield "tacz-api", script("inspect_tacz_api.py")
    yield "tacz-resolve", script("prepare_modpack.py", "tacz-evaluation")
    yield "tacz-stage", script("build_tacz_preview.py", "--stage")
    yield "tacz-gametest", [*gradle, "-PpackProfile=tacz-evaluation", "runGameTestServer"]
    yield "tacz-markers", script("verify_gametest_markers.py", "@tacz-gametest", "--profile", "tacz")


def run_plan(root, evidence, plan, summary):
    def save():
        (evidence / "summary.json").write_text(json.dumps(summary, indent=2) + "\n", encoding="utf-8")
    save()
    for name, argv in plan:
        argv = [str(evidence / (x[1:] + ".log")) if x.startswith("@") else x for x in argv]
        log = evidence / (name + ".log")
        print(f"ND_STAGE {name}", flush=True)
        row = {"stage": name, "log": log.name, "status": "running"}
        summary["stages"].append(row)
        save()
        try:
            with log.open("wb") as output:
                result = subprocess.run(argv, cwd=root, stdout=output, stderr=subprocess.STDOUT, check=False)
            code = result.returncode
        except OSError as error:
            log.write_text(str(error) + "\n", encoding="utf-8")
            code = 127
        row.update(status="passed" if code == 0 else "failed", exit_code=code)
        if code != 0:
            summary.update(status="failed", failed_stage=name)
            save()
            print(f"ND_VALIDATION_FAILED {name}: see {log}", flush=True)
            return 1
        save()
    summary["status"] = "passed"
    save()
    return 0


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--scope", choices=("core", "baseline", "headless"), default="headless")
    args = parser.parse_args()
    sha = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    if subprocess.check_output(["git", "status", "--porcelain"], cwd=ROOT, text=True).strip():
        raise SystemExit("Use a clean checkout; validation must identify an exact commit")
    if args.scope != "core" and any((ROOT / p).exists() for p in ("runs/gametest/world", "runs/pack-experimental/gametest/world", "runs/pack-tacz-evaluation/gametest/world")):
        raise SystemExit("Use a fresh disposable checkout; previous GameTest worlds exist")
    evidence_root = ROOT / "ci-evidence"
    evidence_root.mkdir(exist_ok=True)
    evidence = Path(tempfile.mkdtemp(prefix="local-" + sha[:8] + "-", dir=evidence_root))
    # Use the repository-pinned Gradle distribution, not an arbitrary preinstalled version.
    if os.name == "nt":
        gradle = ["powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", str(ROOT / "gradle-local.ps1")]
    else:
        gradle = ["bash", str(ROOT / "gradle-local.sh")]
    gradle += ["--no-daemon", "--console=plain", "--stacktrace"]
    summary = {"commit": sha, "scope": args.scope, "started_utc": dt.datetime.now(dt.timezone.utc).isoformat(), "status": "running", "stages": [], "client_tested": False, "multiplayer_tested": False}
    print(f"Evidence: {evidence}", flush=True)
    code = run_plan(ROOT, evidence, stages(args.scope, gradle), summary)
    if not code:
        print(f"ND_LOCAL_PASS scope={args.scope} commit={sha}; client and multiplayer not certified")
    return code


if __name__ == "__main__":
    sys.exit(main())
