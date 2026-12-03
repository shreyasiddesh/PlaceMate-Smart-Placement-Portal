# Starts PlaceMate for a demo: asks for secrets (nothing is stored on disk) and runs the app on http://localhost:8080
#   powershell -ExecutionPolicy Bypass -File scripts\start-demo.ps1
# Secrets you do not set are asked for; JWT_SECRET is generated fresh each run (restarting logs everyone out).

$ErrorActionPreference = 'Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)

# The app needs JDK 21 (a machine-wide JAVA_HOME may point to an older JDK)
$jdk21 = 'C:\Program Files\Java\jdk-21.0.10'
if (Test-Path $jdk21) { $env:JAVA_HOME = $jdk21 }

function Read-Secret([string]$prompt) {
    $secure = Read-Host $prompt -AsSecureString
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) } finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}

if (-not $env:DB_USERNAME) { $env:DB_USERNAME = 'placemate_user' }
if (-not $env:DB_PASSWORD) { $env:DB_PASSWORD = Read-Secret "MySQL password for $($env:DB_USERNAME)" }

if (-not $env:JWT_SECRET) {
    $bytes = New-Object byte[] 48
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    $env:JWT_SECRET = [Convert]::ToBase64String($bytes)
}

if (-not $env:ADMIN_PASSWORD) {
    $answer = Read-Secret 'Admin password (needed ONCE to activate admin@placemate.test; press Enter to skip)'
    if ($answer) { $env:ADMIN_PASSWORD = $answer }
}

Write-Host "Starting PlaceMate on http://localhost:8080 (Ctrl+C to stop)..."
& "$PWD\mvnw.cmd" spring-boot:run
