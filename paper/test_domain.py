"""Offline Java 21 ledger regressions, independent of Maven/Paper API downloads."""
from pathlib import Path
import re, subprocess, shutil
HERE=Path(__file__).resolve().parent
SOURCE=HERE/"src/main/java/dev/cyberspace"
OUT=HERE/"target/domain-test"
shutil.rmtree(OUT,ignore_errors=True)
OUT.mkdir(parents=True)
sources=[]
for path in sorted(SOURCE.rglob("*.java")):
    text=path.read_text(encoding="utf-8")
    if re.search(r"^import (?:static )?(org\.bukkit|io\.papermc|com\.destroystokyo|net\.kyori|org\.joml)\.",text,re.M):
        continue
    sources.append(path)
tests=sorted((HERE/"src/test/java/dev/cyberspace/paper").glob("*Test.java"))
assert len(tests)>=13, "Missing regression suites"
subprocess.run(["javac","--release","21","-encoding","UTF-8","-d",str(OUT),*[str(p) for p in sources+tests]],check=True)
for test in tests:
    subprocess.run(["java","-cp",str(OUT),"dev.cyberspace.paper."+test.stem],check=True)
print("ND_PAPER_DOMAIN_PASS suites="+str(len(tests)))
