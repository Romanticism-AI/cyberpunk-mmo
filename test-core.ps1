$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
New-Item -ItemType Directory -Force build/core-test | Out-Null
& javac --release 21 -encoding UTF-8 -d build/core-test src/main/java/dev/calleviva/core/Rules.java src/main/java/dev/calleviva/core/LabLayout.java src/test/java/dev/calleviva/core/RulesTest.java
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp build/core-test dev.calleviva.core.RulesTest
exit $LASTEXITCODE
