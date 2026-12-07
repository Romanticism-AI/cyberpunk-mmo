"""Boot and restart the actual packaged NeoForge dedicated server in disposable CI.
No offline accounts, no public listener, no production save and no artifact upload.
The caller supplies an already installed loader and explicitly accepted test EULA.
"""
import argparse
import os
import queue
import re
import signal
import subprocess
import threading
import time
from pathlib import Path
from stage_playtest_server import read_properties

CLOSED = re.compile(r"ND_CLOSED_ALPHA_PASS modules=11 workers=9 factions=8 ticks=0 stocks=(\d+(?:,\d+){23}) census=([0-9a-f-]{36})$")
DONE = re.compile(r'Done \([0-9.]+s\)! For help, type "help"')
PREFIX = "[ND dedicated QA]"


class Console:
    def __init__(self, directory, logfile):
        self.log = logfile.open("w", encoding="utf-8")
        self.lines = queue.Queue()
        self.process = subprocess.Popen(["bash", "run.sh", "--nogui"], cwd=directory,
                                        stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                        stderr=subprocess.STDOUT, text=True, encoding="utf-8",
                                        errors="replace", bufsize=1, start_new_session=True)
        self.reader = threading.Thread(target=self._read, daemon=True)
        self.reader.start()

    def _read(self):
        for line in self.process.stdout:
            self.log.write(line)
            self.log.flush()
            self.lines.put(line.rstrip())
        self.lines.put(None)

    def send(self, command):
        if self.process.poll() is not None:
            raise RuntimeError("Dedicated process exited before command")
        self.process.stdin.write(command + "\n")
        self.process.stdin.flush()

    def expect(self, pattern, timeout):
        deadline = time.monotonic() + timeout
        while True:
            remaining = deadline - time.monotonic()
            if remaining <= 0:
                raise RuntimeError("Timed out waiting for " + pattern.pattern)
            try:
                line = self.lines.get(timeout=remaining)
            except queue.Empty:
                raise RuntimeError("Timed out waiting for " + pattern.pattern) from None
            if line is None:
                raise RuntimeError("Dedicated process ended before " + pattern.pattern)
            match = pattern.search(line)
            if match:
                return match

    def barrier(self, label, timeout=90):
        marker = "ND_QA_BARRIER_" + label
        self.send("say " + marker)
        self.expect(re.compile(re.escape(marker) + "$"), timeout)

    def wait_chunks(self, timeout=120):
        # All installation volumes must be genuinely loaded; no sleep-only assumption.
        deadline = time.monotonic() + timeout
        positions = [(x, z) for x in range(-64, 192, 16) for z in range(0, 224, 16)]
        # The native command predicate is the same as the map preflight.
        command = "execute " + " ".join(f"if loaded {x} 64 {z}" for x, z in positions)
        while time.monotonic() < deadline:
            self.send(command + " run say ND_QA_CHUNKS_READY")
            self.send("say ND_QA_CHUNKS_CHECKED")
            result = self.expect(re.compile(r"(ND_QA_CHUNKS_READY|ND_QA_CHUNKS_CHECKED)$"), 30)
            if result.group(1) == "ND_QA_CHUNKS_READY":
                self.expect(re.compile(r"ND_QA_CHUNKS_CHECKED$"), 30)
                return
            time.sleep(0.5)
        raise RuntimeError("Installation chunks never became loaded")

    def snapshot(self, timeout=90):
        # Chunk block readiness and asynchronous entity restoration are separate.
        # Never accept a partial snapshot or rebuild the missing entities.
        deadline = time.monotonic() + timeout
        outcome = re.compile(r"ND_CLOSED_ALPHA_(?:PASS |(?:FAIL|PENDING): ).*$")
        last = "no response"
        while time.monotonic() < deadline:
            self.send("district alpha_verify_closed")
            last = self.expect(outcome, min(30, max(1, deadline - time.monotonic()))).group()
            match = CLOSED.fullmatch(last)
            if match:
                print(last, flush=True)
                return match.groups()
            if not last.startswith("ND_CLOSED_ALPHA_PENDING: "):
                raise RuntimeError("Invalid or failed closed alpha snapshot: " + last)
            time.sleep(0.5)
        raise RuntimeError("Closed alpha never became ready: " + last)

    def stop(self):
        self.send("save-all flush")
        self.expect(re.compile(r"Saved the game$"), 120)
        self.barrier("saved", 120)
        self.send("stop")
        code = self.process.wait(timeout=120)
        if code != 0:
            raise RuntimeError(f"Dedicated shutdown returned {code}")

    def close(self):
        if self.process.poll() is None:
            os.killpg(self.process.pid, signal.SIGTERM)
            try:
                self.process.wait(timeout=15)
            except subprocess.TimeoutExpired:
                os.killpg(self.process.pid, signal.SIGKILL)
                self.process.wait(timeout=15)
        self.reader.join(timeout=10)
        self.log.close()


def smoke(directory, logs, metro_pack=None):
    from metro_install import load_contract, install as install_metro, load_activation, verify as verify_metro
    metro=load_contract(metro_pack) if metro_pack else None
    logs.mkdir(parents=True, exist_ok=True)
    if (directory / "world/level.dat").exists():
        raise ValueError("Dedicated QA requires an unused world")
    if not (directory / "run.sh").is_file():
        raise ValueError("Missing official loader run.sh")
    # Do not alter EULA or authentication here; refuse ambiguous protected keys.
    wanted = {"server-ip": "127.0.0.1", "online-mode": "true", "white-list": "true",
              "enforce-whitelist": "true", "level-name": "world"}
    props = read_properties(directory / "server.properties", set(wanted))
    if props != wanted:
        raise ValueError("Dedicated QA requires loopback and authenticated whitelist")
    if "eula=true" not in (directory / "eula.txt").read_text().splitlines():
        raise ValueError("Test EULA must be accepted explicitly by caller")
    if metro:
        import shutil
        datapacks=directory/"world/datapacks"
        datapacks.mkdir(parents=True,exist_ok=True)
        shutil.copyfile(metro_pack,datapacks/"nd-metro-v7.zip")
    first = Console(directory, logs / "dedicated-first.log")
    try:
        first.expect(DONE, 180)
        first.send("forceload add -64 0 191 223")
        first.wait_chunks()
        for name in ("build", "housing_build", "frontier_build", "urban_build"):
            first.send("execute positioned 48 65 96 run function cyberspace_map:" + name)
            first.barrier(name, 120)
        first.send("execute positioned 48 65 96 run district alpha_bind")
        first.expect(re.compile(r"ALFA · 11/11 módulos vinculados\."), 60)
        if metro:install_metro(first,metro)
        before = first.snapshot()
        first.stop()
    finally:
        first.close()
    # The dedicated SavedData files, not just level.dat, must exist after a clean shutdown.
    for rel in ("level.dat", "data/cyberspace_workshop_experiment.dat", "data/cyberspace_factions_experiment.dat"):
        p = directory / "world" / rel
        if not p.is_file() or p.stat().st_size == 0:
            raise RuntimeError("Missing persisted world state: " + rel)
    # Entity loading after restart is asynchronous. Confirm actual region files exist too.
    if not any(p.stat().st_size > 0 for p in (directory / "world/entities").glob("r.*.*.mca")):
        raise RuntimeError("Missing persisted physical population regions")
    second = Console(directory, logs / "dedicated-restart.log")
    try:
        second.expect(DONE, 180)
        second.wait_chunks()
        if metro:
            load_activation(second,metro)
            verify_metro(second)
        after = second.snapshot()
        if before != after:
            raise RuntimeError("Population or opening stocks changed during restart")
        second.send("execute positioned 48 65 96 run district alpha_bind")
        second.expect(re.compile(r"La instalación de alfa exige un mundo nuevo sin vincular\."), 45)
        if second.snapshot() != before:
            raise RuntimeError("Repeated binding altered saved world")
        # Installation-only tickets must never accompany a real opening save.
        second.send("forceload remove all")
        second.barrier("tickets_removed")
        second.send("district alpha_verify_tickets")
        ticket = second.expect(re.compile(r"ND_ALPHA_TICKETS_(?:PASS |FAIL: ).*$"), 30).group()
        if ticket != "ND_ALPHA_TICKETS_PASS forcedChunks=0":
            raise RuntimeError("Installation ticket check failed: " + ticket)
        second.stop()
    finally:
        second.close()
    print("ND_DEDICATED_RESTART_PASS boots=2 modules=11 workers=9 factions=8 ticks=0 sameStocks=1 sameCensus=1 repeatBind=0 forcedChunks=0")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    parser.add_argument("logs", type=Path)
    parser.add_argument("--metro-pack",type=Path,help="Generated V7 pack; fresh disposable installation only")
    args = parser.parse_args()
    smoke(args.directory.resolve(), args.logs.resolve(),args.metro_pack.resolve() if args.metro_pack else None)


if __name__ == "__main__":
    main()
