$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (Get-Command py -ErrorAction SilentlyContinue) {
    & py -3 tools/run_core_tests.py
} else {
    & python tools/run_core_tests.py
}
exit $LASTEXITCODE
