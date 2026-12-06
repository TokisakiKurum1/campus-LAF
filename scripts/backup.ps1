# =====================================================================
# 数据库备份脚本（Flyway 升级前先跑这个）
# ---------------------------------------------------------------------
# 用法（在仓库根目录或任意位置都行）：
#   pwsh -File scripts/backup.ps1
#   pwsh -File scripts/backup.ps1 -DbName campus_laf_test
#
# 行为：
#   1) 读取仓库根目录的 .env（若存在）作为连接参数，读不到就用默认值；
#   2) 用 mysqldump 导出整个库到 backups/campus_laf_yyyyMMdd_HHmmss.sql；
#   3) 备份文件在 .gitignore 里（backups/），不会被提交。
# =====================================================================
param(
    [string]$DbName = '',
    [string]$OutDir = ''
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
if (-not $OutDir) { $OutDir = Join-Path $root 'backups' }

# ---- 1) 读 .env（KEY=VALUE，忽略注释与空行），不覆盖已有环境变量 ----
$envFile = Join-Path $root '.env'
if (Test-Path $envFile) {
    Get-Content $envFile | Where-Object { $_ -match '^\s*[^#\s].*=' } | ForEach-Object {
        $pair = $_ -split '=', 2
        $key = $pair[0].Trim()
        $value = $pair[1].Trim().Trim('"').Trim("'")
        if (-not [Environment]::GetEnvironmentVariable($key, 'Process')) {
            [Environment]::SetEnvironmentVariable($key, $value, 'Process')
        }
    }
}

if (-not $DbName) { $DbName = if ($env:DB_NAME) { $env:DB_NAME } else { 'campus_laf' } }
$dbHost = if ($env:DB_HOST) { $env:DB_HOST } else { 'localhost' }
$dbPort = if ($env:DB_PORT) { $env:DB_PORT } else { '3306' }
$dbUser = if ($env:DB_USERNAME) { $env:DB_USERNAME } else { 'root' }
$dbPass = if ($env:DB_PASSWORD) { $env:DB_PASSWORD } else { '' }

# ---- 2) 找 mysqldump ----
$dump = (Get-Command mysqldump -ErrorAction SilentlyContinue).Source
if (-not $dump) {
    $candidate = 'D:\dev-tools\mysql\mysql-8.0.29-winx64\bin\mysqldump.exe'
    if (Test-Path $candidate) { $dump = $candidate }
}
if (-not $dump) {
    throw '未找到 mysqldump.exe：请把它加入 PATH，或确认 D:\dev-tools\mysql\mysql-8.0.29-winx64\bin\mysqldump.exe 存在'
}

# ---- 3) 导出 ----
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$stamp = Get-Date -Format 'yyyyMMdd_HHmmss'
$outFile = Join-Path $OutDir ("{0}_{1}.sql" -f $DbName, $stamp)
$errFile = Join-Path $OutDir '.mysqldump.err'

$oldPwd = $env:MYSQL_PWD
$env:MYSQL_PWD = $dbPass
try {
    $dumpArgs = @(
        "-h$dbHost", "-P$dbPort", "-u$dbUser",
        '--single-transaction', '--quick', '--skip-lock-tables',
        '--default-character-set=utf8mb4', '--routines', '--events',
        '--databases', $DbName
    )
    $proc = Start-Process -FilePath $dump -ArgumentList $dumpArgs -NoNewWindow -Wait -PassThru `
        -RedirectStandardOutput $outFile -RedirectStandardError $errFile
    $code = $proc.ExitCode
}
finally {
    $env:MYSQL_PWD = $oldPwd
}

if ($code -ne 0) {
    $errText = Get-Content $errFile -Raw -ErrorAction SilentlyContinue
    Remove-Item $errFile -Force -ErrorAction SilentlyContinue
    throw "mysqldump 失败（exit=$code）：$errText"
}
Remove-Item $errFile -Force -ErrorAction SilentlyContinue

$size = [math]::Round((Get-Item $outFile).Length / 1KB, 1)
Write-Host "[backup] 已备份 $DbName -> $outFile ($size KB)" -ForegroundColor Green
Write-Host "[backup] 回滚示例：mysql -u$dbUser -p < `"$outFile`"" -ForegroundColor DarkGray
