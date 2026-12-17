param([switch]$Test, [switch]$GuiTest)
$ErrorActionPreference = 'Stop'
$projectRoot = $PSScriptRoot
$jdkPath = $env:JAVA_HOME
if (-not $jdkPath) {
    $javacCommand = Get-Command javac -ErrorAction SilentlyContinue
    if ($javacCommand) { $jdkPath = Split-Path (Split-Path $javacCommand.Source -Parent) -Parent }
}
if (-not $jdkPath) { throw 'Install JDK 19 and set JAVA_HOME to its folder, then run build.ps1 again.' }
$compiler = Join-Path $jdkPath 'bin/javac.exe'
$jarTool = Join-Path $jdkPath 'bin/jar.exe'
$javaTool = Join-Path $jdkPath 'bin/java.exe'
if (-not (Test-Path -LiteralPath $compiler)) { throw "No Java compiler was found in $jdkPath" }
$version = & $compiler -version 2>&1
if ("$version" -notmatch '^javac 19(\.|$)') { throw "Use the course JDK 19. Found: $version" }
$buildRoot = Join-Path $projectRoot 'build'
New-Item -ItemType Directory -Force -Path $buildRoot | Out-Null
# Unique compilation directories prevent stale class files without deleting user files.
$compilationRoot = Join-Path $buildRoot ('compile-' + [guid]::NewGuid().ToString('N'))
$classes = Join-Path $compilationRoot 'classes'
New-Item -ItemType Directory -Force -Path $classes | Out-Null
$sourceList = Join-Path $compilationRoot 'sources.txt'
$sources = @(Get-ChildItem -LiteralPath (Join-Path $projectRoot 'src/main/java') -Filter '*.java' -Recurse | ForEach-Object { '"' + $_.FullName.Replace('\','/') + '"' })
[System.IO.File]::WriteAllLines($sourceList, $sources, [System.Text.UTF8Encoding]::new($false))
& $compiler --release 19 -encoding UTF-8 -d $classes "@$sourceList"
if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }
$resources = Join-Path $projectRoot 'src/main/resources'
if (Test-Path -LiteralPath $resources) { Get-ChildItem -LiteralPath $resources | Copy-Item -Destination $classes -Recurse -Force }
$jarPath = Join-Path $projectRoot 'Rhino-iteration1.jar'
$manifest = Join-Path $compilationRoot 'manifest.mf'

$manifestContent = @"
Manifest-Version: 1.0
Main-Class: Controller.Main
Class-Path: tools/lib/sqlite-jdbc-3.46.1.0.jar
  tools/lib/slf4j-api-1.7.36.jar
  tools/lib/slf4j-nop-1.7.36.jar

"@

[System.IO.File]::WriteAllText(
    $manifest,
    $manifestContent + "`r`n",
    [System.Text.UTF8Encoding]::new($false)
)

& $jarTool "-J-Djava.io.tmpdir=$buildRoot" --create --file $jarPath --manifest $manifest -C $classes .
if ($LASTEXITCODE -ne 0) { throw 'JAR creation failed.' }
Write-Output "Built: $jarPath"
if ($Test -or $GuiTest) {
    $junit = Join-Path $projectRoot 'tools/lib/junit-platform-console-standalone-1.10.2.jar'
    if (-not (Test-Path -LiteralPath $junit)) { throw 'The test runner is missing from tools/lib.' }
    $testClasses = Join-Path $compilationRoot 'tests'
    New-Item -ItemType Directory -Force -Path $testClasses | Out-Null
    $testList = Join-Path $compilationRoot 'test-sources.txt'
    $testSources = @(Get-ChildItem -LiteralPath (Join-Path $projectRoot 'src/test/java') -Filter '*.java' -Recurse | ForEach-Object { '"' + $_.FullName.Replace('\','/') + '"' })
    [System.IO.File]::WriteAllLines($testList, $testSources, [System.Text.UTF8Encoding]::new($false))
    & $compiler --release 19 -encoding UTF-8 -cp "$classes;$junit" -d $testClasses "@$testList"
    if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed.' }
    $arguments = @('-jar', $junit, 'execute', '--class-path', "$classes;$testClasses;$projectRoot/tools/lib/sqlite-jdbc-3.46.1.0.jar;$projectRoot/tools/lib/slf4j-api-1.7.36.jar;$projectRoot/tools/lib/slf4j-nop-1.7.36.jar", '--scan-class-path', '--disable-ansi-colors', '--details', 'summary')
    if ($GuiTest -and -not $Test) { $arguments += @('--include-tag', 'gui') }
    elseif (-not $GuiTest) { $arguments += @('--exclude-tag', 'gui') }
    & $javaTool @arguments
    if ($LASTEXITCODE -ne 0) { throw 'Tests failed.' }
}
