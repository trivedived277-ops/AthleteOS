$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

$mysql = 'C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe'
if (!(Test-Path $mysql)) {
    throw 'MySQL client not found at expected path: C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe'
}

$svc = Get-Service -Name 'MySQL84' -ErrorAction SilentlyContinue
if ($svc -and $svc.Status -ne 'Running') {
    throw "MySQL84 service is currently $($svc.Status). Start the service before launching AthleteOS."
}

$dbUrl = if ($env:DB_URL) { $env:DB_URL } else { 'jdbc:mysql://127.0.0.1:3306/athleteos_db' }
$dbUser = if ($env:DB_USERNAME) { $env:DB_USERNAME } else { 'athleteos_app' }
$dbHost = '127.0.0.1'
$dbPort = 3306
$dbName = 'athleteos_db'

if ($dbUrl -match '^jdbc:mysql://([^:/]+)(?::(\d+))?/([^?]+)') {
    $dbHost = $Matches[1]
    if ($Matches[2]) { $dbPort = [int]$Matches[2] }
    $dbName = $Matches[3]
}

$promptedPassword = $false
if (-not $env:DB_PASSWORD) {
    $secure = Read-Host "Application database password ($dbUser)" -AsSecureString
    $env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $secure).Password
    $promptedPassword = $true
}

$env:DB_URL = $dbUrl
$env:DB_USERNAME = $dbUser
if (-not $env:FLYWAY_ENABLED) {
    $env:FLYWAY_ENABLED = 'false'
}

try {
    $env:MYSQL_PWD = $env:DB_PASSWORD
    Write-Host "Verifying database access for $dbUser@$dbHost`:$dbPort/$dbName (read-only check)..."
    & $mysql --protocol=TCP -h $dbHost -P $dbPort -u $dbUser $dbName -e 'SELECT CURRENT_USER(), DATABASE(); SHOW TABLES;'
    if ($LASTEXITCODE -ne 0) {
        throw 'Database login failed. No database changes were made. Verify the password and grants for the configured MySQL user.'
    }
} finally {
    Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
}

if (!(Test-Path '.mvn\wrapper\maven-wrapper.properties')) {
    throw 'Original Maven wrapper directory (.mvn\wrapper\maven-wrapper.properties) is missing.'
}

$port = if ($env:SERVER_PORT) { $env:SERVER_PORT } else { '8081' }
Write-Host "Starting AthleteOS on http://localhost:$port/ (FLYWAY_ENABLED=$env:FLYWAY_ENABLED)..."

try {
    & .\mvnw.cmd spring-boot:run
} finally {
    if ($promptedPassword) {
        Remove-Item Env:DB_PASSWORD -ErrorAction SilentlyContinue
    }
}
