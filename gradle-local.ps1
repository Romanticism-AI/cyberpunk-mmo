param([Parameter(ValueFromRemainingArguments=$true)][string[]]$GradleArgs)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$ver='9.2.1'
$root=Join-Path $PSScriptRoot '.gradle-local'
$exe=Join-Path $root "gradle-$ver/bin/gradle.bat"
if (!(Test-Path $exe)) {
    New-Item -ItemType Directory -Force $root | Out-Null
    $url="https://services.gradle.org/distributions/gradle-$ver-bin.zip"
    $zip=Join-Path $root "gradle-$ver-bin.zip"
    Invoke-WebRequest -UseBasicParsing $url -OutFile $zip
    $expected=((Invoke-RestMethod "$url.sha256").ToString().Trim().Split(' ')[0]).ToLowerInvariant()
    $actual=(Get-FileHash -Algorithm SHA256 $zip).Hash.ToLowerInvariant()
    if($expected -ne $actual){Remove-Item $zip; throw 'Gradle SHA256 mismatch'}
    Expand-Archive -Path $zip -DestinationPath $root -Force
    Remove-Item $zip
}
if(!$GradleArgs){$GradleArgs=@('build','--stacktrace')}
& $exe @GradleArgs
exit $LASTEXITCODE
