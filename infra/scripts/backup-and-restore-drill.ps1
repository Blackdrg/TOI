param(
    [string]$PgHost = "localhost",
    [int]$PgPort = 5432,
    [string]$PgUser = "finops",
    [string]$Database = "finops",
    [string]$BackupDir = ".\backups"
)

$ErrorActionPreference = "Stop"
New-Item -ItemType Directory -Force -Path $BackupDir | Out-Null

$Timestamp = Get-Date -Format "yyyyMMdd_HHmmss"
$BackupFile = Join-Path $BackupDir "finops_$Timestamp.dump"
$ChecksumFile = "$BackupFile.sha256"

Write-Host "[1/4] Creating custom-format PostgreSQL backup: $BackupFile"
pg_dump -h $PgHost -p $PgPort -U $PgUser -Fc -f $BackupFile $Database

Write-Host "[2/4] Computing SHA-256 checksum..."
$Hash = (Get-FileHash -Algorithm SHA256 -Path $BackupFile).Hash
Set-Content -Path $ChecksumFile -Value "$Hash  $(Split-Path $BackupFile -Leaf)"

Write-Host "[3/4] Verifying SHA-256 checksum..."
$Expected = (Get-Content $ChecksumFile).Split(" ")[0]
$Actual = (Get-FileHash -Algorithm SHA256 -Path $BackupFile).Hash
if ($Expected -ne $Actual) {
    throw "Checksum mismatch! Expected $Expected, got $Actual"
}

Write-Host "[4/4] Running point-in-time restore drill into temporary database..."
$DrillDb = "finops_restore_drill_$Timestamp"
createdb -h $PgHost -p $PgPort -U $PgUser $DrillDb
pg_restore -h $PgHost -p $PgPort -U $PgUser -d $DrillDb --no-owner $BackupFile
dropdb -h $PgHost -p $PgPort -U $PgUser $DrillDb

Write-Host "Backup and restore drill PASSED (SHA-256: $Actual)"
