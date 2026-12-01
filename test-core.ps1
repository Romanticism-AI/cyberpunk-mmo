$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
New-Item -ItemType Directory -Force build/core-test | Out-Null
& javac --release 21 -encoding UTF-8 -d build/core-test src/main/java/dev/cyberspace/core/Rules.java src/main/java/dev/cyberspace/core/LabLayout.java src/test/java/dev/cyberspace/core/RulesTest.java
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp build/core-test dev.cyberspace.core.RulesTest
exit $LASTEXITCODE
