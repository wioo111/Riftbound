$ErrorActionPreference='Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
$env:GRADLE_USER_HOME="$PWD\.local\cache"
$env:TEMP=$env:TMP="$PWD\.local"
$folder='.local/ritual-test'
New-Item -ItemType Directory -Force $folder | Out-Null
if (!(Test-Path "$folder/eula.txt") -and (Test-Path run-server/eula.txt)) {
    Copy-Item run-server/eula.txt $folder
}
if (!(Test-Path "$folder/eula.txt") -or !(Select-String '^eula=true' "$folder/eula.txt")) {
    throw 'Requires an accepted Minecraft EULA in .local/ritual-test/eula.txt'
}
$name="ritual-lab-$([DateTime]::UtcNow.Ticks)"
@"
level-type=minecraft:flat
generator-settings={"layers":[{"block":"minecraft:bedrock","height":1}],"biome":"minecraft:plains"}
level-name=$name
online-mode=false
server-ip=127.0.0.1
server-port=0
view-distance=3
simulation-distance=3
max-tick-time=0
"@ | Set-Content "$folder/server.properties" -Encoding ascii
& .\gradlew.bat --console=plain --offline -PritualTest runServer *> .local/full14.log
if ($LASTEXITCODE -or !(Select-String '^RITUAL PASS' .local/full14.log)) {throw "See .local/full14.log"}
