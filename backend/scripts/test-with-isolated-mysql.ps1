[CmdletBinding()]
param(
    [string]$MysqlHome = 'C:\Program Files\MySQL\MySQL Server 8.0',
    [int]$Port = 3307,
    [switch]$SkipCleanup
)

$ErrorActionPreference = 'Stop'

$mysqld = Join-Path $MysqlHome 'bin\mysqld.exe'
$mysql = Join-Path $MysqlHome 'bin\mysql.exe'
$mysqladmin = Join-Path $MysqlHome 'bin\mysqladmin.exe'
foreach ($executable in @($mysqld, $mysql, $mysqladmin)) {
    if (-not (Test-Path -LiteralPath $executable)) {
        throw "MySQL executable not found: $executable"
    }
}

$portInUse = Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue
if ($portInUse) {
    throw "Port $Port is already in use. Choose another port with -Port."
}

$testRoot = Join-Path $env:TEMP ('feitai-mysql-test-' + [guid]::NewGuid().ToString('N'))
$dataDir = Join-Path $testRoot 'data'
$logFile = Join-Path $testRoot 'mysqld.log'
$pidFile = Join-Path $testRoot 'mysqld.pid'
New-Item -ItemType Directory -Path $dataDir -Force | Out-Null

$server = $null
$serverReady = $false
try {
    Write-Host "Initializing isolated MySQL data directory: $dataDir"
    & $mysqld `
        --no-defaults `
        --initialize-insecure `
        "--basedir=$MysqlHome" `
        "--datadir=$dataDir"
    if ($LASTEXITCODE -ne 0) {
        throw "MySQL initialization failed with exit code $LASTEXITCODE"
    }

    $serverArguments = @(
        '--no-defaults',
        "--basedir=`"$MysqlHome`"",
        "--datadir=`"$dataDir`"",
        "--port=$Port",
        '--bind-address=127.0.0.1',
        '--mysqlx=0',
        '--skip-log-bin',
        "--log-error=`"$logFile`"",
        "--pid-file=`"$pidFile`""
    ) -join ' '
    $server = Start-Process `
        -FilePath $mysqld `
        -ArgumentList $serverArguments `
        -PassThru `
        -WindowStyle Hidden

    $ready = $false
    for ($attempt = 0; $attempt -lt 60; $attempt++) {
        & $mysqladmin --protocol=tcp --connect-timeout=1 -h 127.0.0.1 -P $Port -u root --skip-password ping 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) {
            $ready = $true
            break
        }
        Start-Sleep -Milliseconds 500
    }
    if (-not $ready) {
        $details = if (Test-Path -LiteralPath $logFile) {
            Get-Content -LiteralPath $logFile -Raw
        } else {
            'No MySQL log was produced.'
        }
        throw "Isolated MySQL did not become ready on port $Port.`n$details"
    }
    $serverReady = $true

    $env:FEITAI_TEST_DB_URL = "jdbc:mysql://127.0.0.1:$Port/feitai_erp_test?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false&createDatabaseIfNotExist=true"
    $env:FEITAI_TEST_DB_USERNAME = 'root'
    $env:FEITAI_TEST_DB_PASSWORD = ''

    Push-Location (Join-Path $PSScriptRoot '..')
    try {
        & .\mvnw.cmd clean test
        if ($LASTEXITCODE -ne 0) {
            throw "Backend tests failed with exit code $LASTEXITCODE"
        }
    } finally {
        Pop-Location
    }
} finally {
    if ($serverReady -and (Test-Path -LiteralPath $mysqladmin)) {
        & $mysqladmin --protocol=tcp -h 127.0.0.1 -P $Port -u root --skip-password shutdown 2>$null | Out-Null
    }
    if ($server -and -not $server.HasExited) {
        $server.WaitForExit(10000) | Out-Null
        if (-not $server.HasExited) {
            Stop-Process -Id $server.Id -Force
        }
    }

    if (-not $SkipCleanup -and (Test-Path -LiteralPath $testRoot)) {
        $resolvedTemp = (Resolve-Path -LiteralPath $env:TEMP).Path
        $resolvedRoot = (Resolve-Path -LiteralPath $testRoot).Path
        $safePrefix = Join-Path $resolvedTemp 'feitai-mysql-test-'
        if (-not $resolvedRoot.StartsWith(
                $safePrefix,
                [System.StringComparison]::OrdinalIgnoreCase)) {
            throw "Refusing to remove unexpected test path: $resolvedRoot"
        }
        Remove-Item -LiteralPath $resolvedRoot -Recurse -Force
    }
}
