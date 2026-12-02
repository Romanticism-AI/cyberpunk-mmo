$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
New-Item -ItemType Directory -Force build/core-test | Out-Null
& javac --release 21 -encoding UTF-8 -d build/core-test src/main/java/dev/cyberspace/core/Rules.java src/main/java/dev/cyberspace/core/LabLayout.java src/test/java/dev/cyberspace/core/RulesTest.java
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp build/core-test dev.cyberspace.core.RulesTest
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& javac --release 21 -encoding UTF-8 -d build/core-test src/main/java/dev/cyberspace/workshop/DistrictBalance.java src/main/java/dev/cyberspace/workshop/ProfessionalProgress.java src/main/java/dev/cyberspace/workshop/ResourceAccess.java src/main/java/dev/cyberspace/workshop/ResourceYield.java src/main/java/dev/cyberspace/workshop/FaunaCycle.java src/main/java/dev/cyberspace/workshop/BatArrivals.java src/main/java/dev/cyberspace/workshop/FertilizerBalance.java src/main/java/dev/cyberspace/workshop/CivicProcurement.java src/main/java/dev/cyberspace/workshop/FreshProduceBalance.java src/test/java/dev/cyberspace/workshop/DistrictBalanceTest.java src/test/java/dev/cyberspace/workshop/ResourceAccessTest.java src/test/java/dev/cyberspace/workshop/ResourceEconomyTest.java src/test/java/dev/cyberspace/workshop/CivicProcurementTest.java src/test/java/dev/cyberspace/workshop/FreshProduceBalanceTest.java src/main/java/dev/cyberspace/workshop/FilterMedia.java src/main/java/dev/cyberspace/workshop/IndustrialInputs.java src/main/java/dev/cyberspace/workshop/SerumBatch.java src/test/java/dev/cyberspace/workshop/IndustrialEconomyTest.java
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp build/core-test dev.cyberspace.workshop.DistrictBalanceTest
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp build/core-test dev.cyberspace.workshop.ResourceAccessTest
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp build/core-test dev.cyberspace.workshop.ResourceEconomyTest
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp build/core-test dev.cyberspace.workshop.CivicProcurementTest
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp build/core-test dev.cyberspace.workshop.FreshProduceBalanceTest
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp build/core-test dev.cyberspace.workshop.IndustrialEconomyTest
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
exit 0
