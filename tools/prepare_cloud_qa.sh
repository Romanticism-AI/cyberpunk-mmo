#!/usr/bin/env bash
# Run only inside an approved disposable cloud environment.
set -euo pipefail
cd "$(dirname "$0")/.."
for tool in git java javac python3 curl unzip sha256sum; do
  command -v "$tool" >/dev/null || { echo "ND_SETUP_MISSING $tool"; exit 1; }
done
javac -version 2>&1 | grep -E '^javac 21([.]|$)'
python3 -c 'import sys; assert sys.version_info >= (3,11)'
git rev-parse HEAD
df -h .
bash gradle-local.sh --version
# Populate Gradle/Minecraft/NeoForge dependencies and detect compiler errors.
# Do not start a world during environment preparation.
bash gradle-local.sh --no-daemon --console=plain classes testClasses --stacktrace
echo ND_CLOUD_SETUP_PASS
