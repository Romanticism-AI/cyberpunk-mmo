#!/usr/bin/env python3
"""Conservative per-workflow admission policy, not an account billing meter."""
import argparse
from collections import Counter
import datetime as dt
import json
import os
import re
import urllib.parse
import urllib.request

LIMITS = {'core': 20, 'baseline': 60, 'headless': 10}
REPO = 'Romanticism-AI/cyberpunk-mmo'


def count_runs(runs, current_id):
    counts = Counter()
    seen = set()
    for run in runs:
        rid = run['id']
        if rid == current_id or rid in seen:
            continue
        seen.add(rid)
        title = run.get('display_title', '')
        for scope in LIMITS:
            if title == 'ND QA ' + scope:
                counts[scope] += 1
    return counts


def fetch_runs(token, now):
    start = now.date().replace(day=1).isoformat()
    end = now.date().isoformat()
    for page in range(1, 11):
        query = urllib.parse.urlencode({'created': start + '..' + end, 'per_page': 100, 'page': page})
        url = 'https://api.github.com/repos/' + REPO + '/actions/workflows/phase0.yml/runs?' + query
        req = urllib.request.Request(url, headers={'Authorization': 'Bearer ' + token, 'Accept': 'application/vnd.github+json', 'User-Agent': 'nd-qa-budget'})
        with urllib.request.urlopen(req, timeout=15) as response:
            data = json.load(response)
        if data['total_count'] > 1000:
            raise RuntimeError('Run history too large to count safely')
        rows = data['workflow_runs']
        yield from rows
        if len(rows) < 100:
            return
    if data['total_count'] > 1000:
        raise RuntimeError('Incomplete run history')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--scope', required=True, choices=tuple(LIMITS))
    args = parser.parse_args()
    token = os.environ.get('GH_TOKEN', '')
    rid = os.environ.get('GITHUB_RUN_ID', '')
    if os.environ.get('GITHUB_REPOSITORY') != REPO or not token or not re.fullmatch(r'[0-9]+', rid):
        raise SystemExit('ND_QA_BLOCKED missing trusted workflow context')
    try:
        now = dt.datetime.now(dt.timezone.utc)
        counts = count_runs(fetch_runs(token, now), int(rid))
    except (OSError, ValueError, KeyError, TypeError, RuntimeError):
        raise SystemExit('ND_QA_BLOCKED history unavailable; no expensive validation attempted') from None
    print(json.dumps({'month_utc': now.strftime('%Y-%m'), 'previous_runs': dict(counts), 'limits': LIMITS, 'scope': args.scope}))
    if counts[args.scope] >= LIMITS[args.scope]:
        raise SystemExit('ND_QA_BLOCKED monthly admission cap reached')
    print('ND_QA_ADMITTED')


if __name__ == '__main__':
    main()
