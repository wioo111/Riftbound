$ErrorActionPreference='Stop'
$dir='.local/bench15'
New-Item -ItemType Directory -Force "$dir/baseline" | Out-Null
$source=git show 8bc833c:src/main/java/dev/riftstrata/combat/WormPath.java
if ($LASTEXITCODE){throw 'Missing entrance baseline 8bc833c'}
($source -replace 'package dev.riftstrata.combat;', 'package baseline;') | Set-Content "$dir/baseline/WormPath.java" -Encoding ascii
javac -encoding UTF-8 -d $dir "$dir/baseline/WormPath.java" src/main/java/dev/riftstrata/combat/WormPath.java tools/performance/PathParity.java tools/performance/SummarizeCombat.java
if ($LASTEXITCODE){throw 'javac'}
java -Xms256m -Xmx256m -cp $dir PathParity
if ($LASTEXITCODE){throw 'differential test'}
