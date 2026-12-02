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

javac --release 21 -encoding UTF-8 -cp build/core-test -d build/core-test src/main/java/dev/cyberspace/core/CombatRules.java src/main/java/dev/cyberspace/core/WeaponProgression.java src/main/java/dev/cyberspace/core/TechnologyRules.java src/main/java/dev/cyberspace/core/DistrictOrganization.java src/test/java/dev/cyberspace/core/CombatRulesTest.java
java -cp build/core-test dev.cyberspace.core.CombatRulesTest

# Resource, progression and civic demand policies; no Minecraft runtime required.
javac --release 21 -encoding UTF-8 -d build/core-test src/main/java/dev/cyberspace/workshop/DistrictBalance.java src/main/java/dev/cyberspace/workshop/ProfessionalProgress.java src/main/java/dev/cyberspace/workshop/ResourceAccess.java src/main/java/dev/cyberspace/workshop/ResourceYield.java src/main/java/dev/cyberspace/workshop/FaunaCycle.java src/main/java/dev/cyberspace/workshop/BatArrivals.java src/main/java/dev/cyberspace/workshop/FertilizerBalance.java src/main/java/dev/cyberspace/workshop/CivicProcurement.java src/main/java/dev/cyberspace/workshop/FreshProduceBalance.java src/test/java/dev/cyberspace/workshop/DistrictBalanceTest.java src/test/java/dev/cyberspace/workshop/ResourceAccessTest.java src/test/java/dev/cyberspace/workshop/ResourceEconomyTest.java src/test/java/dev/cyberspace/workshop/CivicProcurementTest.java src/test/java/dev/cyberspace/workshop/FreshProduceBalanceTest.java src/main/java/dev/cyberspace/workshop/FilterMedia.java src/main/java/dev/cyberspace/workshop/IndustrialInputs.java src/main/java/dev/cyberspace/workshop/SerumBatch.java src/test/java/dev/cyberspace/workshop/IndustrialEconomyTest.java
java -cp build/core-test dev.cyberspace.workshop.DistrictBalanceTest
java -cp build/core-test dev.cyberspace.workshop.ResourceAccessTest
java -cp build/core-test dev.cyberspace.workshop.ResourceEconomyTest
java -cp build/core-test dev.cyberspace.workshop.CivicProcurementTest

java -cp build/core-test dev.cyberspace.workshop.FreshProduceBalanceTest

java -cp build/core-test dev.cyberspace.workshop.IndustrialEconomyTest
