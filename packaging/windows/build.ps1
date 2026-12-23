# Builds the package that runs on Windows without installing anything.
# First: .\mvnw.cmd package. Then: packaging\windows\build.ps1 -Jdk <JDK 21 folder> -Mysql <MySQL 8.4 folder> -Out <new folder>
param([Parameter(Mandatory)][string]$Jdk, [Parameter(Mandatory)][string]$Mysql, [Parameter(Mandatory)][string]$Out)
$ErrorActionPreference = 'Stop'
$root = Split-Path (Split-Path $PSScriptRoot)
if (Test-Path $Out) { throw "$Out already exists" }
New-Item -ItemType Directory "$Out\app\mysql\bin", "$Out\app\mysql\share", "$Out\app\mysql\lib\plugin" | Out-Null

# Only the parts of Java the application needs, with Arabic and English names of months and currencies.
& "$Jdk\bin\jlink.exe" --add-modules java.se,jdk.unsupported,jdk.crypto.ec,jdk.localedata,jdk.zipfs --include-locales=en,ar --strip-debug --no-header-files --no-man-pages --output "$Out\app\runtime"
if ($LASTEXITCODE) { throw 'jlink failed' }

foreach ($program in 'mysqld', 'mysql', 'mysqladmin', 'mysqldump') { Copy-Item "$Mysql\bin\$program.exe" "$Out\app\mysql\bin" }
Copy-Item "$Mysql\bin\*.dll" "$Out\app\mysql\bin" -Exclude "*-debug.dll"
Copy-Item "$Mysql\lib\plugin\component_reference_cache.dll" "$Out\app\mysql\lib\plugin"
Copy-Item "$Mysql\share\english", "$Mysql\share\charsets" "$Out\app\mysql\share" -Recurse
Copy-Item "$Mysql\share\*.sql", "$Mysql\share\*.txt" "$Out\app\mysql\share"
Copy-Item "$Mysql\LICENSE", "$Mysql\README" "$Out\app\mysql"

Copy-Item (Get-ChildItem "$root\target\staybase-*.jar" | Select-Object -First 1).FullName "$Out\app\staybase.jar"
Copy-Item "$PSScriptRoot\staybase.ps1" "$Out\app"
Copy-Item "$PSScriptRoot\*.bat", "$PSScriptRoot\READ ME FIRST.txt" $Out
if (Test-Path "$root\docs\manual\StayBase-manual-ar.pdf") { Copy-Item "$root\docs\manual\StayBase-manual-ar.pdf" $Out }
