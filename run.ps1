param([string]$Config = (Join-Path $PSScriptRoot 'config\application.properties'))
$ErrorActionPreference = 'Stop'
$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { (Get-Command java.exe -ErrorAction Stop).Source }
$jar = Join-Path $PSScriptRoot 'build\review-service.jar'
if (-not (Test-Path -LiteralPath $jar)) { throw 'Run build.ps1 first.' }
$classPath = $jar + ';' + (Join-Path $PSScriptRoot 'lib\*')
& $java --add-modules jdk.httpserver -cp $classPath ru.innopolis.reviews.infrastructure.Main $Config
if ($LASTEXITCODE -ne 0) { throw 'Service stopped with an error. See the error above and the log file.' }
