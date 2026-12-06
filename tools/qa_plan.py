#!/usr/bin/env python3
"""Recommend the next validation scope; never certify a release from a diff."""
import argparse
import json
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parents[1]
SCOPES = ('none', 'core', 'baseline', 'headless')


def classify(paths, core_sources):
    scope = 0
    for path in paths:
        if path == 'README.md' or path.startswith(('docs/', 'evidence/')):
            continue
        if path in core_sources and path.startswith('src/test/java/'):
            level = 1
        elif path.startswith('src/main/java/') and not any(s in path for s in ('/client/', 'Tacz', 'Arsenal', 'Equipment')):
            level = 2
        else:
            # Assets, compatibility, build, tests, unknown files: fail conservatively.
            level = 3
        scope = max(scope, level)
    return SCOPES[scope]


def git(root, *args):
    return subprocess.check_output(['git', *args], cwd=root)


def plan(root, base):
    head = git(root, 'rev-parse', 'HEAD').decode().strip()
    if not base:
        return {'commit': head, 'base': None, 'scope': 'baseline', 'reason': 'Recovery first pass; no previously verified baseline supplied'}
    base = git(root, 'rev-parse', '--verify', base + '^{commit}').decode().strip()
    if subprocess.run(['git', 'merge-base', '--is-ancestor', base, head], cwd=root, check=False).returncode != 0:
        raise ValueError('Base must be an ancestor of HEAD')
    paths = [p.decode('utf-8', errors='surrogateescape') for p in git(root, 'diff', '--no-renames', '--name-only', '-z', base, head).split(b'\0') if p]
    core = set(json.loads((root / 'tools/core-test-manifest.json').read_text(encoding='utf-8'))['sources'])
    return {'commit': head, 'base': base, 'scope': classify(paths, core), 'paths': paths, 'reason': 'Next check only; full integration and client gates still required for release'}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--base', help='Previously verified ancestor commit (not merely previous commit)')
    args = parser.parse_args()
    if git(ROOT, 'status', '--porcelain'):
        raise SystemExit('Use a clean checkout')
    print(json.dumps(plan(ROOT, args.base), indent=2))


if __name__ == '__main__':
    main()
