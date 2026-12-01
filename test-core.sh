#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build/core-test
javac --release 21 -encoding UTF-8 -d build/core-test src/main/java/dev/cyberspace/core/Rules.java src/main/java/dev/cyberspace/core/LabLayout.java src/test/java/dev/cyberspace/core/RulesTest.java
java -cp build/core-test dev.cyberspace.core.RulesTest

javac --release 21 -encoding UTF-8 -d build/core-test src/main/java/dev/cyberspace/cyberware/Cyberware.java src/test/java/dev/cyberspace/cyberware/CyberwareTest.java
java -cp build/core-test dev.cyberspace.cyberware.CyberwareTest
javac --release 21 -encoding UTF-8 -d build/core-test src/main/java/dev/cyberspace/workshop/DeliveryLot.java src/test/java/dev/cyberspace/workshop/DeliveryLotTest.java
java -cp build/core-test dev.cyberspace.workshop.DeliveryLotTest
javac --release 21 -encoding UTF-8 -d build/core-test src/main/java/dev/cyberspace/workshop/MissionJournal.java src/main/java/dev/cyberspace/workshop/MissionTracking.java src/test/java/dev/cyberspace/workshop/MissionTrackingTest.java
java -cp build/core-test dev.cyberspace.workshop.MissionTrackingTest
javac --release 21 -encoding UTF-8 -d build/core-test src/main/java/dev/cyberspace/workshop/ContactStanding.java src/test/java/dev/cyberspace/workshop/ContactStandingTest.java
java -cp build/core-test dev.cyberspace.workshop.ContactStandingTest
javac --release 21 -encoding UTF-8 -d build/core-test src/main/java/dev/cyberspace/workshop/DialogueView.java src/test/java/dev/cyberspace/workshop/DialogueViewTest.java
java -cp build/core-test dev.cyberspace.workshop.DialogueViewTest
