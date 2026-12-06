param(
    [string]$Minecraft = 'D:\GAME\Minecraft 1.21.1\.minecraft',
    [string]$Jdk = 'C:\Program Files\Java\jdk-21'
)
$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    $classes = Join-Path $PSScriptRoot ('build\classes-' + [guid]::NewGuid().ToString('N'))
    New-Item -ItemType Directory -Force $classes | Out-Null
    $jars = @(Get-ChildItem -LiteralPath (Join-Path $Minecraft 'libraries') -Recurse -Filter '*.jar' | ForEach-Object FullName)
    $jars += Join-Path $Minecraft 'versions\1.21.1-NeoForge_21.1.250\1.21.1-NeoForge_21.1.250.jar'
    $cp = $jars -join ';'
    # The installed Minecraft jar has vanilla access flags. NeoForge widens these
    # at runtime; supply the identical compile-time view without shipping MC classes.
    New-Item -ItemType Directory -Force 'build\buildtools' | Out-Null
    & "$Jdk\bin\javac.exe" -proc:none -cp $cp -d 'build\buildtools' 'tools\CompileAccess.java'
    if ($LASTEXITCODE -ne 0) { throw 'Compile access helper failed' }
    @('-cp', ('"build/buildtools;' + $cp.Replace('\','/') + '"'), 'CompileAccess', ('"' + $cp.Replace('\','/') + '"'), 'build/compile-access.jar') | Set-Content 'build\access.args' -Encoding utf8NoBOM
    & "$Jdk\bin\java.exe" '@build/access.args'
    if ($LASTEXITCODE -ne 0) { throw 'Compile access preparation failed' }
    $cp = (Join-Path $PSScriptRoot 'build\compile-access.jar') + ';' + $cp
    @('-cp', ('"' + $cp.Replace('\','/') + '"'), '-d', ('"' + $classes.Replace('\','/') + '"'), '--release', '21', '-proc:none', '-encoding', 'UTF-8') | Set-Content 'build\javac.args' -Encoding utf8NoBOM
    Get-ChildItem 'src\main\java' -Recurse -Filter '*.java' | ForEach-Object { '"' + $_.FullName.Replace('\','/') + '"' } | Set-Content 'build\sources.args' -Encoding utf8NoBOM
    & "$Jdk\bin\javac.exe" '@build/javac.args' '@build/sources.args'
    if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed' }
    Copy-Item 'src\main\resources\*' $classes -Recurse -Force
    & "$Jdk\bin\jar.exe" --create --file 'build\copper_iron_alloy-1.0.8+mc1.21.1.jar' -C $classes .
    if ($LASTEXITCODE -ne 0) { throw 'JAR packaging failed' }
} finally { Pop-Location }
