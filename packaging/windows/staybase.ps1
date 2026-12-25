# Runs StayBase with its own Java and MySQL, without installing anything. Used by the .bat files.
# Everything it writes stays in this folder: data, emails, backups. The site is open to this computer only.
param([ValidateSet('start', 'backup', 'restore')][string]$Action = 'start', [string]$From)

$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$drive = $null
# Java and MySQL on Windows cannot start from folders with Arabic names, so they see such a folder as a temporary drive.
if ($root -match '[^\x20-\x7E]') {
    New-Item -ItemType Directory -Force "$root\data" | Out-Null
    # A drive can be left from a window that was closed, or be in use by the running site. The mark shows it is ours.
    $note = "$root\data\drive.txt"
    if (Test-Path $note) {
        $mark = Get-Content $note
        $old = $mark.Substring(0, 2)
        if ((Test-Path "$old\data\drive.txt") -and (Get-Content "$old\data\drive.txt") -eq $mark) { $drive = $old }
    }
    foreach ($letter in 'S', 'T', 'U', 'V', 'W', 'X', 'Y', 'Z', 'R', 'Q', 'P') {
        if ($drive) { break }
        if (Test-Path "${letter}:\") { continue }
        & "$env:SystemRoot\System32\subst.exe" "${letter}:" $root
        if (-not $LASTEXITCODE) { $drive = "${letter}:"; Set-Content $note "$drive $([guid]::NewGuid())" }
    }
    if (-not $drive) { throw 'Move this folder to a place without Arabic letters in its path, such as C:\StayBase.' }
    $root = $drive
}
Set-Location "$root\"
$forward = $root -replace '\\', '/'
$java = "$root\app\runtime\bin\java.exe"
$mysql = 'app\mysql\bin'
# The Java folder also holds the Visual C++ files that MySQL needs.
$env:PATH = "$root\app\runtime\bin;$env:PATH"

function Get-FreePort([int]$wanted) {
    foreach ($port in $wanted, 0) {
        $listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, $port)
        $listener.ExclusiveAddressUse = $true
        try { $listener.Start(); return $listener.LocalEndpoint.Port } catch { } finally { $listener.Stop() }
    }
}

function Test-Running([string]$file, [string]$name) {
    if (-not (Test-Path $file)) { return $false }
    $process = Get-Process -Id ([int](Get-Content $file)) -ErrorAction SilentlyContinue
    return $process -and $process.ProcessName -eq $name
}

function Invoke-Sql([string]$sql) {
    $sql | & "$mysql\mysql.exe" --no-defaults --host=127.0.0.1 --port=$script:port --user=root
    if ($LASTEXITCODE) { throw 'The database refused a command.' }
}

# Returns true when this call started the database, so the caller knows to stop it again.
function Start-Database {
    if (Test-Running 'data\mysql.pid' 'mysqld') {
        $script:port = [int](Get-Content 'data\port.txt')
        $env:MYSQL_PWD = Get-Content 'data\database-key.txt'
        return $false
    }
    # Written last during the first start. Without it, an earlier first start was interrupted.
    $new = -not (Test-Path 'data\database-key.txt')
    if ($new) {
        if (Test-Path 'data\mysql') { Move-Item 'data\mysql' "data\mysql-unfinished-$(Get-Date -Format yyyyMMddHHmmss)" }
        New-Item -ItemType Directory -Force 'data' | Out-Null
        Write-Host 'Preparing the database. This happens only once...'
        & "$mysql\mysqld.exe" --no-defaults --initialize-insecure "--basedir=$forward/app/mysql" "--datadir=$forward/data/mysql" "--log-error=$forward/data/mysql-setup.log"
        if ($LASTEXITCODE) { throw 'The database could not be created. See data\mysql-setup.log.' }
    }
    $script:port = Get-FreePort 33070
    $options = '--no-defaults', '--no-monitor', "`"--basedir=$forward/app/mysql`"", "`"--datadir=$forward/data/mysql`"", "--port=$script:port", '--bind-address=127.0.0.1',
        '--mysqlx=OFF', '--skip-log-bin', '--innodb-buffer-pool-size=128M', '--log-error=mysql.log'
    $process = Start-Process "$mysql\mysqld.exe" $options -NoNewWindow -PassThru
    $null = $process.Handle
    if ($new) { $env:MYSQL_PWD = '' } else { $env:MYSQL_PWD = Get-Content 'data\database-key.txt' }
    for ($i = 0; ; $i++) {
        $client = [Net.Sockets.TcpClient]::new()
        try { $client.Connect('127.0.0.1', $script:port); break } catch { } finally { $client.Dispose() }
        if ($process.HasExited -or $i -gt 120) { throw 'The database did not start. See the .log file in data\mysql.' }
        Start-Sleep -Milliseconds 500
    }
    Set-Content 'data\mysql.pid' $process.Id
    Set-Content 'data\port.txt' $script:port
    if ($new) {
        $bytes = [byte[]]::new(24)
        [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
        $random = [BitConverter]::ToString($bytes) -replace '-'
        Invoke-Sql "CREATE DATABASE IF NOT EXISTS staybase CHARACTER SET utf8mb4;
            CREATE USER IF NOT EXISTS 'staybase'@'localhost' IDENTIFIED BY '$random';
            GRANT ALL ON staybase.* TO 'staybase'@'localhost';
            ALTER USER 'root'@'localhost' IDENTIFIED BY '$random';"
        Set-Content 'data\database-key.txt' $random
        $env:MYSQL_PWD = $random
    }
    return $true
}

function Stop-Database {
    if (-not (Test-Running 'data\mysql.pid' 'mysqld')) { return }
    $id = [int](Get-Content 'data\mysql.pid')
    & "$mysql\mysqladmin.exe" --no-defaults --host=127.0.0.1 --port=$script:port --user=root shutdown
    Wait-Process -Id $id -Timeout 60 -ErrorAction SilentlyContinue
    Remove-Item 'data\mysql.pid'
}

function Exit-StayBase {
    if ($startedDatabase) { Stop-Database }
    # Not while the site still runs from it.
    if ($drive -and -not (Test-Running 'data\web.pid' 'java')) {
        Set-Location "$env:SystemDrive\"
        & "$env:SystemRoot\System32\subst.exe" $drive /D
    }
}

function Backup-Hotel([string]$label) {
    $folder = "backups\$(Get-Date -Format yyyy-MM-dd-HHmmss)$label"
    New-Item -ItemType Directory -Force $folder | Out-Null
    try {
        & "$mysql\mysqldump.exe" --no-defaults --host=127.0.0.1 --port=$script:port --user=root --single-transaction --no-tablespaces --set-gtid-purged=OFF "--result-file=$folder/staybase.sql" staybase
        if ($LASTEXITCODE) { throw 'The backup failed.' }
        # Without this key the ID numbers in the backup cannot be read.
        if (Test-Path 'data\id-numbers.key') { Copy-Item 'data\id-numbers.key' $folder }
    }
    catch {
        # Half a backup must not look like one that can be restored.
        Remove-Item $folder -Recurse
        throw
    }
    return $folder
}

# Saves the hotel data once every 24 hours while the site runs. If the computer was off, the next start catches up.
# A failure never stops the site: it is shown, and tried again after an hour.
function Backup-Daily {
    $done = 'data\last-automatic-backup.txt'
    if ((Get-Date) -lt $script:nextTry) { return }
    if ((Test-Path $done) -and (Get-Item $done).LastWriteTime -gt (Get-Date).AddHours(-24)) { return }
    try {
        $folder = Backup-Hotel '-auto'
        Set-Content $done $folder
        Write-Host "Automatic backup saved in $folder"
        # Only automatic copies are removed. Copies made by hand stay.
        Get-ChildItem 'backups' -Directory -Filter '*-auto' | Sort-Object Name -Descending | Select-Object -Skip 30 | Remove-Item -Recurse
    }
    catch {
        $script:nextTry = (Get-Date).AddHours(1)
        Write-Host "WARNING: the automatic backup had a problem and will be tried again in an hour. $($_.Exception.Message)" -ForegroundColor Yellow
    }
}

$startedDatabase = $false
$web = $null
try {
    if ($Action -ne 'backup' -and (Test-Running 'data\web.pid' 'java')) {
        throw 'StayBase is already running. Close its window first.'
    }
    if ($Action -eq 'restore' -and -not (Test-Path "$From\staybase.sql")) {
        throw 'Drag a folder from "backups" onto restore.bat.'
    }
    if ($Action -eq 'restore') { $From = (Resolve-Path $From).Path }
    $firstStart = -not (Test-Path 'data\database-key.txt')
    $startedDatabase = Start-Database

    if ($Action -eq 'backup') {
        Write-Host "Saved in $(Backup-Hotel)"
    }
    elseif ($Action -eq 'restore') {
        Write-Host "This replaces all present hotel data with the backup $(Split-Path $From -Leaf)."
        Write-Host 'The present data is saved in "backups" first.'
        if ((Read-Host 'Type YES to continue') -cne 'YES') { Write-Host 'Nothing was changed.'; return }
        $before = Backup-Hotel '-before-restore'
        Invoke-Sql 'DROP DATABASE staybase; CREATE DATABASE staybase CHARACTER SET utf8mb4;'
        # Read by MySQL itself, so PowerShell cannot damage Arabic text. The copy avoids special characters in the path.
        Copy-Item "$From\staybase.sql" 'data\restore.sql'
        Invoke-Sql 'USE staybase; SET NAMES utf8mb4; SOURCE data/restore.sql;'
        Remove-Item 'data\restore.sql'
        if (Test-Path "$From\id-numbers.key") { Copy-Item "$From\id-numbers.key" 'data\id-numbers.key' }
        Write-Host "Restored. The data from before is in $before"
    }
    else {
        $webPort = Get-FreePort 8080
        $address = "http://localhost:$webPort"
        $env:STAYBASE_DB_URL = "jdbc:mysql://127.0.0.1:$script:port/staybase?allowPublicKeyRetrieval=true&sslMode=DISABLED"
        $env:STAYBASE_DB_USER = 'staybase'
        $env:STAYBASE_DB_PASSWORD = $env:MYSQL_PWD
        $env:STAYBASE_BASE_URL = $address
        $web = Start-Process $java @('-Xmx512m', '-jar', 'app/staybase.jar', '--spring.profiles.active=dev', "--server.port=$webPort",
            '--server.address=127.0.0.1', '--staybase.mail.directory=emails', '--staybase.id-numbers.key-file=data/id-numbers.key',
            '--spring.main.banner-mode=off', '--logging.threshold.console=ERROR', '--logging.file.name=data/staybase.log') -WorkingDirectory "$root\" -NoNewWindow -PassThru
        $null = $web.Handle
        Set-Content 'data\web.pid' $web.Id
        Write-Host 'Starting StayBase...'
        for ($i = 0; ; $i++) {
            try { $null = Invoke-WebRequest $address -UseBasicParsing -TimeoutSec 5; break } catch { }
            if ($web.HasExited -or $i -gt 180) { throw 'StayBase did not start. See data\staybase.log.' }
            Start-Sleep -Milliseconds 500
        }
        $page = $address
        if ($firstStart) {
            # The first manager chooses a password through the link in this email.
            for ($i = 0; $i -lt 20 -and -not (Test-Path 'emails\*.txt'); $i++) { Start-Sleep -Milliseconds 500 }
            $link = Get-ChildItem 'emails\*.txt' | Select-Object -First 1 | Get-Content -Encoding UTF8 | Select-String 'http\S+'
            if ($link) { $page = $link.Matches[0].Value }
        }
        Write-Host ''
        Write-Host "StayBase is running: $address"
        Write-Host 'Manager: manager@example.com. Emails are written to the "emails" folder.'
        Write-Host 'To stop, press Ctrl+C or close this window.'
        if (-not $env:STAYBASE_NO_BROWSER) { Start-Process $page }
        $nextTry = [datetime]::MinValue
        while (-not $web.HasExited) {
            Backup-Daily
            Wait-Process -Id $web.Id -Timeout 60 -ErrorAction SilentlyContinue
        }
    }
}
catch {
    Write-Host ''
    Write-Host "ERROR: $($_.Exception.Message)" -ForegroundColor Red
    $failed = $true
}
finally {
    if ($web) {
        if (-not $web.HasExited) { Stop-Process -Id $web.Id -Force; Wait-Process -Id $web.Id -ErrorAction SilentlyContinue }
        Remove-Item 'data\web.pid' -ErrorAction SilentlyContinue
    }
    Exit-StayBase
}
if ($failed) { exit 1 }
