# =====================================================================
#  高铁购票系统 · 一键启动
#
#  用法（在项目根目录）：
#      powershell -ExecutionPolicy Bypass -File .\start.ps1
#  或在文件上右键 →「使用 PowerShell 运行」
#
#  脚本是幂等的：已经在跑的服务会自动跳过，不会端口冲突。
# =====================================================================

# 注意：这里故意用 Continue，而不是 Stop。
# 因为 mysql / mvn 这类原生程序会往 stderr 写「密码不安全」之类的提示，
# 在 Stop 模式下会被 PowerShell 当成致命错误中断脚本。
# 真正的失败由下面的显式检查（退出码 / 端口 / 健康检查）来判断。
$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path

# ---------------- 按需修改这三个路径 ----------------
$JAVA_HOME = 'F:\JDK'
$NODE_HOME = 'E:\node.js'
$MYSQL_EXE = 'F:\mysqlapp\bin\mysql.exe'
# ---------------------------------------------------

$javaExe = Join-Path $JAVA_HOME 'bin\java.exe'
$npmCmd  = Join-Path $NODE_HOME 'npm.cmd'
$jar     = Join-Path $root 'backend\target\ticket-platform.jar'
$env:JAVA_HOME = $JAVA_HOME
$env:PATH = (Join-Path $JAVA_HOME 'bin') + ';' + $env:PATH

function Test-Port($port) {
    $c = Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue
    return [bool]$c
}

function Wait-Health($url, $seconds) {
    for ($i = 0; $i -lt $seconds; $i++) {
        Start-Sleep -Seconds 1
        try {
            $r = Invoke-RestMethod -Uri $url -TimeoutSec 2
            if ($r.data.status -eq 'UP') { return $true }
        } catch { }
    }
    return $false
}

function Find-Maven {
    foreach ($name in @('mvn.cmd', 'mvn')) {
        $c = Get-Command $name -ErrorAction SilentlyContinue
        if ($c) { return $c.Source }
    }
    $dists = Join-Path $env:USERPROFILE '.m2\wrapper\dists'
    if (Test-Path $dists) {
        $f = Get-ChildItem $dists -Recurse -Filter 'mvn.cmd' -ErrorAction SilentlyContinue |
             Sort-Object FullName -Descending | Select-Object -First 1
        if ($f) { return $f.FullName }
    }
    return $null
}

Write-Host ""
Write-Host "  高铁购票系统 · 启动" -ForegroundColor Cyan
Write-Host "  --------------------------------------------------" -ForegroundColor DarkGray

# ---------- 1. 检查 MySQL ----------
Write-Host "  [1/4] 检查 MySQL ……" -ForegroundColor Yellow
$svc = Get-Service -Name 'MySQL80_2', 'MySQL80', 'MariaDB' -ErrorAction SilentlyContinue |
       Where-Object { $_.Status -eq 'Running' } | Select-Object -First 1
if ($svc) {
    Write-Host "        服务 $($svc.Name) 正在运行" -ForegroundColor Green
} elseif (Test-Port 3306) {
    Write-Host "        3306 端口在监听" -ForegroundColor Green
} else {
    Write-Host "        MySQL 未运行，请先启动 MySQL 服务" -ForegroundColor Red
    exit 1
}

if (Test-Path $MYSQL_EXE) {
    $q = "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='hsr_ticket';"
    $n = cmd /c "`"$MYSQL_EXE`" -h 127.0.0.1 -P 3306 -u root -p123456 -N -e `"$q`" 2>nul"
    if ("$n".Trim() -eq '18') {
        Write-Host "        数据库 hsr_ticket 正常（18 张表）" -ForegroundColor Green
    } else {
        Write-Host "        数据库未初始化！请先执行：" -ForegroundColor Red
        Write-Host "          cd `"$root`"" -ForegroundColor DarkGray
        Write-Host "          `"$MYSQL_EXE`" -u root -p123456 -e `"source ./db/01_schema.sql`"" -ForegroundColor DarkGray
        Write-Host "          `"$MYSQL_EXE`" -u root -p123456 -e `"source ./db/02_seed.sql`"" -ForegroundColor DarkGray
    }
}

# ---------- 2. 准备后端 jar ----------
Write-Host "  [2/4] 检查后端产物 ……" -ForegroundColor Yellow
if (-not (Test-Path $jar)) {
    Write-Host "        未找到 jar，开始打包（首次约 1 分钟）……" -ForegroundColor DarkYellow
    $mvn = Find-Maven
    if (-not $mvn) {
        Write-Host "        找不到 Maven，请先手动打包：cd backend && mvn -DskipTests package" -ForegroundColor Red
        exit 1
    }
    Push-Location (Join-Path $root 'backend')
    & cmd /c "`"$mvn`" -B -ntp -DskipTests package"
    Pop-Location
    if (-not (Test-Path $jar)) { Write-Host "        打包失败" -ForegroundColor Red; exit 1 }
}
Write-Host "        jar 就绪" -ForegroundColor Green

# ---------- 3. 启动后端 ----------
Write-Host "  [3/4] 启动后端 ……" -ForegroundColor Yellow
if (Test-Port 8080) {
    Write-Host "        8080 已在监听，复用现有进程" -ForegroundColor Green
} else {
    Start-Process -FilePath $javaExe `
        -ArgumentList '-jar', "`"$jar`"" `
        -WorkingDirectory (Join-Path $root 'backend') `
        -WindowStyle Minimized
    if (Wait-Health 'http://127.0.0.1:8080/api/public/health' 60) {
        Write-Host "        后端已就绪 http://127.0.0.1:8080" -ForegroundColor Green
    } else {
        Write-Host "        启动超时。可手动执行下面这行看报错：" -ForegroundColor Red
        Write-Host "          `"$javaExe`" -jar `"$jar`"" -ForegroundColor DarkGray
    }
}

# ---------- 4. 启动前端 ----------
Write-Host "  [4/4] 启动前端 ……" -ForegroundColor Yellow
if (Test-Port 5173) {
    Write-Host "        5173 已在监听，复用现有进程" -ForegroundColor Green
} else {
    $fe = Join-Path $root 'frontend'
    if (-not (Test-Path (Join-Path $fe 'node_modules'))) {
        Write-Host "        首次运行，先安装依赖……" -ForegroundColor DarkYellow
        Push-Location $fe
        & cmd /c "`"$npmCmd`" install --no-audit --no-fund"
        Pop-Location
    }
    Start-Process -FilePath 'cmd.exe' `
        -ArgumentList '/k', "cd /d `"$fe`" && `"$npmCmd`" run dev" `
        -WindowStyle Normal
    for ($i = 0; $i -lt 30; $i++) {
        Start-Sleep -Seconds 1
        if (Test-Port 5173) { break }
    }
    if (Test-Port 5173) {
        Write-Host "        前端已就绪 http://localhost:5173" -ForegroundColor Green
    } else {
        Write-Host "        启动超时，请查看前端窗口日志" -ForegroundColor Red
    }
}

Write-Host ""
Write-Host "  --------------------------------------------------" -ForegroundColor DarkGray
Write-Host "  前端  http://localhost:5173" -ForegroundColor Cyan
Write-Host "  后端  http://127.0.0.1:8080" -ForegroundColor Cyan
Write-Host "  账号  admin/admin123   zhangsan/123456   lisi/123456" -ForegroundColor Cyan
Write-Host "  停止  powershell -ExecutionPolicy Bypass -File .\stop.ps1" -ForegroundColor DarkGray
Write-Host ""

Start-Sleep -Seconds 1
Start-Process 'http://localhost:5173'