$ErrorActionPreference = 'Stop'
$javaBin = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin' } else { Split-Path (Get-Command javac.exe -ErrorAction Stop).Source }
$classes = Join-Path $PSScriptRoot 'build\classes'
New-Item -ItemType Directory -Path $classes -Force | Out-Null
$sources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src\main\java') -Filter '*.java' -Recurse | Sort-Object FullName | ForEach-Object FullName)
& (Join-Path $javaBin 'javac.exe') -encoding UTF-8 --release 17 --add-modules jdk.httpserver -cp (Join-Path $PSScriptRoot 'lib\*') -d $classes $sources
if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }
& (Join-Path $javaBin 'jar.exe') "-J-Djava.io.tmpdir=$PSScriptRoot\build" --create --file (Join-Path $PSScriptRoot 'build\review-service.jar') --main-class ru.innopolis.reviews.infrastructure.Main -C $classes .
if ($LASTEXITCODE -ne 0) { throw 'JAR creation failed.' }
Write-Host 'Build succeeded: build\review-service.jar'
