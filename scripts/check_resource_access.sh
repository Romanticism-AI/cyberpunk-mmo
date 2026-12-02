#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
p=src/main/java/dev/cyberspace/workshop
t=src/test/java/dev/cyberspace/workshop
javac --release 21 -d "$tmp" "$p/DistrictBalance.java" "$p/ProfessionalProgress.java" "$p/ResourceAccess.java" "$p/FaunaCycle.java" "$p/ResourceYield.java" "$p/BatArrivals.java" "$p/FertilizerBalance.java" "$t/ResourceEconomyTest.java" "$t/ResourceAccessTest.java" "$t/DistrictBalanceTest.java"
java -cp "$tmp" dev.cyberspace.workshop.ResourceAccessTest
java -cp "$tmp" dev.cyberspace.workshop.DistrictBalanceTest
java -cp "$tmp" dev.cyberspace.workshop.ResourceEconomyTest
