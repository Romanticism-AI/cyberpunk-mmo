"""Local, isolated Paper boot/map/bind smoke test. No Minecraft client automation."""
import argparse
import hashlib
import http.server
import json
from pathlib import Path
import queue
import re
import shutil
import socket
import subprocess
import threading
import time
import urllib.request

FILES={"neon-district-paper-0.2.0.jar","district-01-paper.zip","nd-paper-pack.zip",
       "nd-paper-pack.sha1","district-atlas.html","ALPHA_INSTALL.md","smoke_server.py"}

def digest(path,algorithm="sha256"):
    h=hashlib.new(algorithm)
    with path.open("rb") as stream:
        for block in iter(lambda:stream.read(1024*1024),b""):h.update(block)
    return h.hexdigest()

def verify(bundle):
    manifest=json.loads((bundle/"manifest.json").read_text(encoding="utf-8"))
    if (manifest.get("schema"),manifest.get("minecraft"),manifest.get("java"))!=(1,"1.21.1",21):
        raise ValueError("Unsupported bundle")
    if set(manifest["files"])!=FILES:raise ValueError("Unexpected bundle files")
    for name,expected in manifest["files"].items():
        p=bundle/name
        if p.is_symlink() or not p.is_file() or p.stat().st_size!=expected["bytes"] or digest(p)!=expected["sha256"]:
            raise ValueError("Integrity failure: "+name)
    sha=digest(bundle/"nd-paper-pack.zip","sha1")
    if sha!=manifest["pack_sha1"] or sha!=(bundle/"nd-paper-pack.sha1").read_text().strip():
        raise ValueError("Pack hash mismatch")
    return manifest

class Server:
    def __init__(self,java,root,memory,log):
        self.lines=queue.Queue()
        self.log=log
        self.p=subprocess.Popen([java,"-Xms512M",f"-Xmx{memory}M","-jar","paper.jar","nogui"],
            cwd=root,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,
            text=True,encoding="utf-8",errors="replace",bufsize=1)
        def reader():
            with log.open("w",encoding="utf-8") as out:
                for line in self.p.stdout:
                    out.write(line);out.flush();self.lines.put(line)
            self.lines.put(None)
        self.reader=threading.Thread(target=reader,daemon=True);self.reader.start()
    def send(self,command):
        if self.p.poll() is not None:raise RuntimeError("Server exited")
        self.p.stdin.write(command+"\n");self.p.stdin.flush()
    def expect(self,pattern,timeout=180,fail=None):
        deadline=time.monotonic()+timeout
        while time.monotonic()<deadline:
            try:line=self.lines.get(timeout=min(1,max(.01,deadline-time.monotonic())))
            except queue.Empty:continue
            if line is None:raise RuntimeError("Server exited while awaiting "+pattern)
            if fail and re.search(fail,line):raise RuntimeError(line.strip())
            if re.search(pattern,line):return line.strip()
        raise TimeoutError("Missing server evidence: "+pattern)
    def say_check(self,condition,token,timeout=180):
        self.send("execute "+condition+" run say "+token)
        return self.expect(r"\[Server\]\s+"+re.escape(token)+r"\s*$",timeout)
    def chunks(self):
        for attempt in range(20):
            cond=" ".join(f"if loaded {x} 64 {z}" for z in range(0,224,16) for x in range(-64,192,16))
            try:
                self.say_check(cond,"ND_SMOKE_CHUNKS_"+str(attempt),15)
                return
            except TimeoutError:continue
        raise RuntimeError("224 chunks did not load")
    def close(self):
        if self.p.poll() is None:
            try:self.send("stop");self.p.wait(timeout=120)
            except (OSError,subprocess.TimeoutExpired):
                self.p.kill();self.p.wait()
                raise RuntimeError("Server required forced shutdown")
        self.reader.join(timeout=10)
        if self.p.returncode!=0:raise RuntimeError("Server exit code "+str(self.p.returncode))
        if self.reader.is_alive():raise RuntimeError("Log reader did not finish")
        verify_runtime_log(self.log)

def verify_runtime_log(path):
    # A successful console command must not mask asynchronous plugin errors.
    fatal=re.compile(r"ND_PAPER_[A-Z_]*(?:HALTED|FAILED|CONFIG_REJECTED)|Could not pass event .*NeonDistrict|Task #[0-9]+ for NeonDistrict .*generated an exception|Error occurred while (?:enabling|disabling) NeonDistrict|Clock flush failed",re.I)
    with path.open(encoding="utf-8") as stream:
        for line in stream:
            if fatal.search(line):raise RuntimeError("Plugin runtime error: "+line.strip())

def port():
    with socket.socket() as sock:
        sock.bind(("127.0.0.1",0));return sock.getsockname()[1]

def smoke(args,manifest):
    if not args.paper or not args.eula or not args.work:raise ValueError("--paper, --eula and --work required")
    jar=args.paper.resolve();eula=args.eula.resolve();root=args.work.resolve()
    if not jar.is_file() or not eula.is_file():raise ValueError("Supply authentic Paper 1.21.1 and your existing EULA file")
    if not re.search(r"(?m)^\s*eula\s*=\s*true\s*$",eula.read_text(encoding="utf-8")):
        raise ValueError("Review and accept the EULA yourself first")
    if root.exists():raise ValueError("Work directory must not exist; never overwrite worlds")
    java_version=subprocess.run([args.java,"-version"],capture_output=True,text=True,check=True)
    if not re.search(r'version "21(?:[."]|$)',java_version.stderr+java_version.stdout):
        raise ValueError("Java 21 required")
    root.mkdir(parents=True)
    shutil.copyfile(jar,root/"paper.jar");shutil.copyfile(eula,root/"eula.txt")
    (root/"server.properties").write_text("\n".join([
        "server-ip=127.0.0.1",f"server-port={port()}","online-mode=true","white-list=true",
        "enforce-whitelist=true","enable-rcon=false","enable-query=false","level-name=nd_paper",
        "level-type=minecraft:flat","generate-structures=false","allow-nether=false",
        "view-distance=4","simulation-distance=4","spawn-protection=0","max-players=2",""]),encoding="utf-8")
    packs=root/"nd_paper"/"datapacks";packs.mkdir(parents=True)
    shutil.copyfile(args.bundle/"district-01-paper.zip",packs/"district-01-paper.zip")
    plugins=root/"plugins";plugins.mkdir()
    shutil.copyfile(args.bundle/"neon-district-paper-0.2.0.jar",plugins/"neon-district-paper-0.2.0.jar")
    evidence=[]
    def record(line):evidence.append(line);print(line,flush=True)
    server=Server(args.java,root,args.memory_mib,root/"construction.log")
    try:
        record(server.expect(r"Done \(",300))
        server.send("district status")
        record(server.expect(r"active=false bound=false packReady=0 physicalAudit=NOT_RUN",60))
        server.send("forceload add -64 0 191 223");server.chunks()
        for pre,build,pos,block in [
            ("preflight","build","48 65 69","lodestone"),
            ("housing_preflight","housing_build","53 85 49","cyan_bed"),
            ("frontier_preflight","frontier_build","114 65 93","raw_iron_block"),
            ("urban_preflight","urban_build","139 65 128","lodestone")]:
            record(server.say_check("if function cyberspace_map:"+pre,"ND_SMOKE_PREFLIGHT_"+build))
            server.send("function cyberspace_map:"+build)
            record(server.say_check("if block "+pos+" minecraft:"+block,"ND_SMOKE_BUILD_"+build))
    finally:server.close()
    pack=args.bundle/"nd-paper-pack.zip"
    class Handler(http.server.BaseHTTPRequestHandler):
        def do_GET(self):
            if self.path!="/nd-paper-pack.zip":self.send_error(404);return
            self.send_response(200);self.send_header("Content-Type","application/zip")
            self.send_header("Content-Length",str(pack.stat().st_size));self.end_headers()
            with pack.open("rb") as source:shutil.copyfileobj(source,self.wfile)
    httpd=http.server.ThreadingHTTPServer(("127.0.0.1",0),Handler)
    thread=threading.Thread(target=httpd.serve_forever,daemon=True);thread.start()
    try:
        # Fetch the actual hosted bytes, not only the local archive.
        with urllib.request.urlopen(f"http://127.0.0.1:{httpd.server_port}/nd-paper-pack.zip",timeout=15) as response:
            if hashlib.sha1(response.read()).hexdigest()!=manifest["pack_sha1"]:
                raise RuntimeError("Hosted pack hash mismatch")
        record("ND_SMOKE_HOSTED_PACK_PASS")
        config=plugins/"NeonDistrict"/"config.yml";config.parent.mkdir(exist_ok=True)
        config.write_text(f"enabled: true\nworld: nd_paper\npack-url: 'http://127.0.0.1:{httpd.server_port}/nd-paper-pack.zip'\npack-sha1: '{manifest['pack_sha1']}'\n",encoding="utf-8")
        server=Server(args.java,root,args.memory_mib,root/"runtime.log")
        try:
            record(server.expect(r"ND_PAPER_ACTIVE",300,fail=r"ND_PAPER_CONFIG_REJECTED"))
            record(server.expect(r"Done \(",300))
            server.chunks()
            certify(server,record)
            exercise_revocation(server,record)
            server.send("forceload remove all")
        finally:server.close()
        # A successful first bind cannot be inherited by a restarted process.
        server=Server(args.java,root,args.memory_mib,root/"restart.log")
        try:
            record(server.expect(r"ND_PAPER_ACTIVE",300,fail=r"ND_PAPER_CONFIG_REJECTED"))
            record(server.expect(r"Done \(",300))
            server.send("forceload add -64 0 191 223");server.chunks()
            certify(server,record)
            server.send("forceload remove all")
        finally:server.close()
    finally:httpd.shutdown();httpd.server_close();thread.join(timeout=5)
    report={"source_commit":manifest["source_commit"],"headless":"PASS","clients_tested":0,
            "public_release_approved":False,"evidence":evidence}
    (root/"smoke-report.json").write_text(json.dumps(report,indent=2)+"\n",encoding="utf-8")
    print("ND_PAPER_HEADLESS_SMOKE_PASS (zero clients; live acceptance still required)")

def certify(server,record):
    server.send("district status")
    record(server.expect(r"active=true bound=false packReady=0 physicalAudit=NOT_RUN",60))
    server.send("district bind")
    record(server.expect(r"Bind refused",60,fail=r"ND_PAPER_BIND_PASS"))
    server.send("district audit")
    record(server.expect(r"ND_PAPER_PHYSICAL_AUDIT_PASS",300,fail=r"ND_PAPER_PHYSICAL_AUDIT_FAIL|Audit refused"))
    server.send("district bind")
    record(server.expect(r"ND_PAPER_BIND_PASS",60,fail=r"Bind refused"))
    server.send("district status")
    record(server.expect(r"active=true bound=true packReady=0 physicalAudit=PASS",60))

def exercise_revocation(server,record):
    # Isolated world only: a missing physical marker must deny a new bind even
    # when the previous graph audit passed. Restore it before further tests.
    server.send("setblock 48 65 69 minecraft:air")
    record(server.say_check("if block 48 65 69 minecraft:air","ND_SMOKE_MARKER_REMOVED"))
    server.send("district bind")
    record(server.expect(r"Bind refused",60,fail=r"ND_PAPER_BIND_PASS"))
    server.send("setblock 48 65 69 minecraft:lodestone")
    record(server.say_check("if block 48 65 69 minecraft:lodestone","ND_SMOKE_MARKER_RESTORED"))
    server.send("whitelist off")
    # The maintenance tick must revoke the graph, not merely the bound flag.
    deadline=time.monotonic()+30
    while True:
        server.send("district status")
        status=server.expect(r"active=true bound=(?:true|false) packReady=0 physicalAudit=(?:PASS|NOT_RUN|RUNNING|FAIL)",10)
        if "bound=false" in status and "physicalAudit=NOT_RUN" in status:
            record(status);break
        if time.monotonic()>=deadline:raise RuntimeError("Whitelist removal did not revoke audit")
        time.sleep(.5)
    server.send("whitelist on")
    server.send("district bind")
    record(server.expect(r"Bind refused",60,fail=r"ND_PAPER_BIND_PASS"))
    certify(server,record)
    record("ND_SMOKE_REVOCATION_PASS")

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--bundle",type=Path,default=Path(__file__).resolve().parent)
    p.add_argument("--verify-only",action="store_true")
    p.add_argument("--paper",type=Path);p.add_argument("--eula",type=Path);p.add_argument("--work",type=Path)
    p.add_argument("--java",default="java");p.add_argument("--memory-mib",type=int,default=3072)
    a=p.parse_args();a.bundle=a.bundle.resolve()
    if not 1024<=a.memory_mib<=16384:p.error("memory must be 1024–16384 MiB")
    manifest=verify(a.bundle);print("ND_PAPER_HANDOFF_INTEGRITY_PASS")
    if not a.verify_only:smoke(a,manifest)
if __name__=="__main__":main()
