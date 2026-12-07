#!/usr/bin/env python3
"""Print bounded, useful diagnostics without publishing build artifacts."""
import json
import re
from pathlib import Path

SIGNAL = re.compile(r'\b(?:fail(?:ed|ure|ing)?|exception|assertion|error|timed out|timeout|crash(?:ed)?|missing|could not|not found)\b', re.I)
ALPHA_SIGNAL = re.compile(r"\b(?:ND_CLOSED_ALPHA_(?:FAIL|PENDING|PASS)|ND_DEDICATED_RESTART_PASS|CV_ALPHA_OPENING_PASS)\b")
STACK = re.compile(r'^\s*(?:at |\.{3} \d+ more)')
MARKER = re.compile(r'\bCV_GT_PASS [a-z0-9_]+')
EMAIL = re.compile(r'\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b')
KEY = re.compile(r'(?:github_pat_|gh[pousr]_|sk-)[A-Za-z0-9_-]{20,}|AKIA[A-Z0-9]{16}')
HOME = re.compile(r'(?i)(?:[A-Z]:\\Users\\|/(?:home|Users)/)[^/\\\s]+')

def redact(s):
    return HOME.sub('[home]', KEY.sub('[credential]', EMAIL.sub('[email]', s)))

def select(lines, limit=90):
    signals = [i for i, s in enumerate(lines) if (SIGNAL.search(s) or ALPHA_SIGNAL.search(s)) and not STACK.match(s)]
    chosen = set()
    # Preserve early root cause and late summaries, not just Gradle's trailing stack.
    for i in signals[:35] + signals[-35:]:
        chosen.update(range(max(0, i-1), min(len(lines), i+2)))
    chosen.update(range(min(8, len(lines))))
    chosen.update(range(max(0, len(lines)-8), len(lines)))
    ordered = sorted(chosen)
    if len(ordered) > limit:
        ordered = ordered[:limit//2] + ordered[-(limit-limit//2):]
    return [redact(lines[i])[:1600] for i in ordered]

# Only the known numeric telemetry schema is emitted, not arbitrary log content.
DAY = re.compile(r"\bND_ENDURANCE_DAY day=[1-3] ticks=\d+ food=\d+ protein=\d+ substrate=\d+ served=\d+ resident=\d+ missedCurrent=\d+ missedPrevious=\d+ water=\d+ merchant=\d+ workshop=\d+ incidents=\d+ gardenStock=\d+ gardenCargo=\d+ foodFunds=\d+ rawDepot=\d+ rawCargo=\d+ cultureHarvests=\d+\s*$")
NPC = re.compile(r"\bND_ENDURANCE_NPC role=(?:SIMA|ROOK|TARO|NELA|IVO|LIO|MARA|VERA|ADA) samples=\d+ home=\d+ panic=\d+ blocked=\d+ longestBlockedTicks=\d+\s*$")

def endurance_telemetry(lines):
    seen = set()
    result = []
    for line in lines:
        match = DAY.search(line) or NPC.search(line)
        if match:
            value = match.group().strip()
            if value not in seen:
                seen.add(value)
                result.append(value)
    return result[:12]

def main():
    for p in sorted(Path('ci-evidence').glob('local-*/summary.json')):
        report = json.loads(p.read_text(encoding='utf-8'))
        print(json.dumps(report, indent=2))
        for row in report.get('stages', []):
            log = p.parent / row['log']
            if not log.is_file():
                continue
            lines = log.read_text(encoding='utf-8', errors='replace').splitlines()
            if row['stage'].endswith('-gametest'):
                observed = {m.group(0).split()[1] for s in lines for m in MARKER.finditer(s)}
                manifest = json.loads(Path('tools/gametest-markers.json').read_text(encoding='utf-8'))
                print('Observed common markers:', len(observed.intersection(manifest['common'])))
                print('Missing common markers:', ', '.join(n for n in manifest['common'] if n not in observed))
                print('Endurance telemetry profile:', row['stage'])
                for observation in endurance_telemetry(lines):
                    print(observation)
            if row['status'] in ('failed', 'running'):
                print('Diagnostics:', row['stage'])
                failures = [redact(s)[:1600] for s in lines if 'LogTestReporter' in s and 'failed' in s.lower()]
                for failure in failures[:100]:
                    print(failure)
                print('\n'.join(select(lines)))

if __name__ == '__main__':
    main()
