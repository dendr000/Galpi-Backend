# Copyright (c) dendr000. MIT License.
# 갈피 DB 백업(.sql.gz)을 되살린다.
# 기본: 확인용 DB(note_restore)에 풀어 본다. 지금 쓰는 데이터는 건드리지 않는다.
# 실제로 되돌리기: -Target note -Overwrite (지금 데이터를 먼저 따로 백업한 뒤 덮어쓴다. 갈피를 끄고 실행한다)
param(
    [string]$File,
    [string]$Target = 'note_restore',
    [switch]$Overwrite,
    [string]$BackupDir = 'D:\Galpi-Backup\db',
    [string]$MysqlBin = 'C:\Program Files\MySQL\MySQL Server 8.0\bin'
)
$ErrorActionPreference = 'Stop'

if ($Target -notmatch '^[A-Za-z0-9_]+$') { throw "DB 이름이 올바르지 않습니다: $Target" }
if ($Target -eq 'note' -and -not $Overwrite) { throw '지금 쓰는 DB(note)를 덮어쓰려면 -Overwrite 를 함께 쓰세요.' }
if (-not $File) {
    $latest = Get-ChildItem $BackupDir -Filter 'galpi-*.sql.gz' | Sort-Object Name | Select-Object -Last 1
    if (-not $latest) { throw "백업 파일이 없습니다: $BackupDir" }
    $File = $latest.FullName
}
if (-not (Test-Path $File)) { throw "백업 파일이 없습니다: $File" }

$settings = @{}
Get-Content (Join-Path $PSScriptRoot '..\.env') -Encoding utf8 | ForEach-Object {
    if ($_ -match '^\s*(DB_USERNAME|DB_PASSWORD)\s*=\s*(.*?)\s*$') { $settings[$Matches[1]] = $Matches[2].Trim('"', "'") }
}
$user = "--user=$($settings.DB_USERNAME)"
$env:MYSQL_PWD = $settings.DB_PASSWORD
$sql = Join-Path $env:TEMP "galpi-restore-$([guid]::NewGuid()).sql"
try {
    $in = [IO.File]::OpenRead($File)
    $gz = New-Object IO.Compression.GZipStream($in, [IO.Compression.CompressionMode]::Decompress)
    $out = [IO.File]::Create($sql)
    try { $gz.CopyTo($out) } finally { $out.Dispose(); $gz.Dispose(); $in.Dispose() }

    if ($Target -eq 'note') {
        $safety = Join-Path $BackupDir "before-restore-$(Get-Date -Format 'yyyyMMdd-HHmmss').sql"
        & "$MysqlBin\mysqldump.exe" $user --single-transaction --routines --triggers --no-tablespaces --set-gtid-purged=OFF --hex-blob --default-character-set=utf8mb4 "--result-file=$safety" note
        if ($LASTEXITCODE -ne 0) { throw '되돌리기 전 백업에 실패해서 멈췄습니다. 바뀐 것은 없습니다.' }
        Write-Host "되돌리기 전 데이터를 저장했습니다: $safety"
    }

    & "$MysqlBin\mysql.exe" $user -e "CREATE DATABASE IF NOT EXISTS ``$Target`` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci"
    if ($LASTEXITCODE -ne 0) { throw 'DB 를 만들지 못했습니다.' }
    $p = Start-Process "$MysqlBin\mysql.exe" -ArgumentList $user, '--default-character-set=utf8mb4', $Target -RedirectStandardInput $sql -NoNewWindow -Wait -PassThru
    if ($p.ExitCode -ne 0) { throw '되살리는 중 오류가 났습니다. 위 메시지를 확인하세요.' }
    Write-Host "완료: $File -> $Target"
} finally {
    Remove-Item $sql -Force -ErrorAction SilentlyContinue
    Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
}
