#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build/core-test
javac --release 21 -encoding UTF-8 -d build/core-test src/main/java/dev/calleviva/core/Rules.java src/main/java/dev/calleviva/core/LabLayout.java src/test/java/dev/calleviva/core/RulesTest.java
java -cp build/core-test dev.calleviva.core.RulesTest

javac --release 21 -encoding UTF-8 -d build/core-test src/main/java/dev/calleviva/cyberware/Cyberware.java src/test/java/dev/calleviva/cyberware/CyberwareTest.java
java -cp build/core-test dev.calleviva.cyberware.CyberwareTest
javac --release 21 -encoding UTF-8 -d build/core-test src/main/java/dev/calleviva/workshop/DeliveryLot.java src/test/java/dev/calleviva/workshop/DeliveryLotTest.java
java -cp build/core-test dev.calleviva.workshop.DeliveryLotTest
