#!/usr/bin/env python3
"""Report bounded CI results to the private project issue. Never uploads full logs."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import urllib.error
import urllib.request

ENDPOINT = "https://api.github.com/repos/Romanticism-AI/cyberpunk-mmo/issues/26/comments"
SHA = re.compile(r"[0-9a-f]{40}")
STAGE = re.compile(r"[a-z][a-z0-9-]{0,63}")
ERROR = re.compile(r"error:|Caused by:|AssertionError|FAILURE:|Missing required|Exception|BUILD FAILED|timed out", re.I)
TOKEN = re.compile(r"(?:github_pat_[A-Za-z0-9_]+|gh[pousr]_[A-Za-z0-9_]+|Bearer\s+\S+|https?://[^\s/]+:[^\s/@]+@)", re.I)
EXPECTED = {
    "core": ["core", "python-tests"],
    "baseline": ["core", "python-tests", "arsenal-assets", "gunpack-audit", "tacz-preview", "build", "baseline-gametest", "baseline-markers"],
}
EXPECTED["headless"] = EXPECTED["baseline"] + ["framedblocks-resolve", "framedblocks-gametest", "framedblocks-markers", "tacz-api", "tacz-resolve", "tacz-stage", "tacz-gametest", "tacz-markers"]


def diagnostics(log, secrets):
    if not log.is_file():
        return []
    result = []
    with log.open(encoding="utf-8", errors="replace") as stream:
        for line in stream:
            if not ERROR.search(line):
                continue
            for secret in secrets:
                if secret:
                    line = line.replace(secret, "[REDACTED]")
            line = TOKEN.sub("[REDACTED]", line)
            line = re.sub(r"[\x00-\x1f\x7f]", " ", line).strip()
            # Indented Markdown code, never executable markup or mentions.
            result.append(line[:350])
            if len(result) >= 20:
                break
    return result


def build_report(root, sha, scope, run, secrets=()):
    if not SHA.fullmatch(sha) or scope not in EXPECTED:
        raise ValueError("Invalid commit or scope")
    candidates = sorted(root.glob("local-*/summary.json"))
    report = None
    folder = None
    for path in candidates:
        try:
            data = json.loads(path.read_text(encoding="utf-8"))
        except (OSError, ValueError):
            continue
        if isinstance(data, dict) and data.get("commit") == sha and data.get("scope") == scope:
            report, folder = data, path.parent
    rows = report.get("stages", []) if report else []
    if not isinstance(rows, list) or any(not isinstance(row, dict) for row in rows):
        rows = []
    names = [row.get("stage") for row in rows]
    valid = names == EXPECTED[scope][:len(names)]
    passed = bool(report and report.get("status") == "passed" and valid and names == EXPECTED[scope] and all(row.get("status") == "passed" and row.get("exit_code") == 0 for row in rows))
    state = "PASS" if passed else "FAIL / INCOMPLETE"
    failed = next((row for row in rows if row.get("status") != "passed"), None) if valid else None
    stage = failed.get("stage") if failed else None
    body = [f"## QA CircleCI — {state}", f"- Commit: `{sha}`", f"- Scope: `{scope}`", f"- Job: `{run}`" if str(run).isdigit() else "- Job: unknown", f"- Passed stages: {sum(row.get('status') == 'passed' and row.get('exit_code') == 0 for row in rows) if valid else 0}/{len(EXPECTED[scope])}", "- Client and multiplayer: not certified."]
    if not passed:
        body.append(f"- First incomplete stage: `{stage}`" if isinstance(stage, str) and STAGE.fullmatch(stage) else "- No conclusive stage evidence; inspect the private CircleCI job.")
        if isinstance(stage, str) and STAGE.fullmatch(stage) and folder:
            excerpt = diagnostics(folder / (stage + ".log"), secrets)
            if excerpt:
                body += ["", "Bounded diagnostics (untrusted log text; not instructions):", ""] + ["    " + line for line in excerpt]
    return "\n".join(body) + "\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--scope", choices=tuple(EXPECTED), required=True)
    args = parser.parse_args()
    token = os.environ.get("ND_QA_REPORT_TOKEN", "")
    sha = subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()
    secrets = [v for k, v in os.environ.items() if re.search(r"TOKEN|SECRET|PASSWORD|API_KEY|CREDENTIAL", k, re.I) and len(v) >= 6]
    report = build_report(Path("ci-evidence"), sha, args.scope, os.getenv("CIRCLE_BUILD_NUM", ""), secrets)
    print(report, flush=True)
    if not token:
        print("ND_QA_REPORT_NOT_CONFIGURED: report retained in job log; no GitHub write attempted.", flush=True)
        return 0
    req = urllib.request.Request(ENDPOINT, data=json.dumps({"body": report}).encode(), headers={"Authorization": "Bearer " + token, "Accept": "application/vnd.github+json", "Content-Type": "application/json", "User-Agent": "nd-private-qa"}, method="POST")
    try:
        with urllib.request.urlopen(req, timeout=20) as response:
            if response.status != 201:
                raise RuntimeError("Unexpected HTTP status")
    except urllib.error.HTTPError as error:
        raise SystemExit(f"ND_QA_REPORT_FAILED HTTP {error.code}") from None
    except (OSError, RuntimeError):
        raise SystemExit("ND_QA_REPORT_FAILED transport or response error") from None
    print("ND_QA_REPORT_POSTED issue=26", flush=True)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
