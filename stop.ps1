# =====================================================================
#  高铁购票系统 · 停止服务
#
#  用法（在项目根目录）：
#      powershell -ExecutionPolicy Bypass -File .\stop.ps1
# =====================================================================

$ErrorActionPreference = 'SilentlyContinue'

$targets = @(
    @{ Port = 8080; Name = '后端' },
    @{ Port = 5173; Name = '前端' }
)

Write-Host ""
Write-Host "  高铁购票系统 · 停止" -ForegroundColor Cyan
Write-Host "  --------------------------------------------------" -ForegroundColor DarkGray

foreach ($t in $targets) {
    $conns = Get-NetTCPConnection -State Listen -LocalPort $t.Port
    if (-not $conns) {
        Write-Host "  $($t.Name)（$($t.Port)）未在运行" -ForegroundColor DarkGray
        continue
    }
    foreach ($procId in ($conns.OwningProcess | Select-Object -Unique)) {
        $proc = Get-Process -Id $procId -ErrorAction SilentlyContinue
        if ($proc) {
            $name = $proc.ProcessName
            Stop-Process -Id $procId -Force -ErrorAction SilentlyContinue
            Write-Host "  已停止 $($t.Name)（端口 $($t.Port)，进程 $name #$procId）" -ForegroundColor Green
        }
    }
}

# 顺带清掉可能残留的 vite / node 开发服务器窗口
Get-Process -Name 'node' -ErrorAction SilentlyContinue |
    Where-Object { $_.Path -like '*node.js*' } | ForEach-Object {
        try {
            $cmd = (Get-CimInstance Win32_Process -Filter "ProcessId=$($_.Id)").CommandLine
            if ($cmd -like '*vite*') {
                Stop-Process -Id $_.Id -Force -ErrorAction SilentlyContinue
                Write-Host "  已停止残留的 vite 进程 #$($_.Id)" -ForegroundColor Green
            }
        } catch { }
    }

Write-Host "  --------------------------------------------------" -ForegroundColor DarkGray
Write-Host "  MySQL 服务未停止（数据还在，下次启动直接可用）" -ForegroundColor DarkGray
Write-Host ""