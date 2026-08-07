# INSTALACAO AUTOMATICA DO BACKEND
Write-Host ""
Write-Host "================================" -ForegroundColor Cyan
Write-Host "  INSTALAR BACKEND NO XAMPP  " -ForegroundColor Cyan
Write-Host "================================" -ForegroundColor Cyan
Write-Host ""

# Verificar XAMPP
Write-Host "[1/4] Verificando XAMPP..." -ForegroundColor Yellow

if (Test-Path "C:\xampp\htdocs") {
    Write-Host "  OK XAMPP encontrado!" -ForegroundColor Green
} else {
    Write-Host "  ERRO XAMPP nao encontrado em C:\xampp\" -ForegroundColor Red
    Write-Host "     Instale o XAMPP primeiro: https://www.apachefriends.org/" -ForegroundColor Yellow
    exit
}

# Verificar backend local
Write-Host ""
Write-Host "[2/4] Verificando arquivos backend..." -ForegroundColor Yellow

$localBackend = ".\backend"

if (Test-Path $localBackend) {
    Write-Host "  OK Pasta backend encontrada!" -ForegroundColor Green
} else {
    Write-Host "  ERRO Pasta 'backend' nao existe!" -ForegroundColor Red
    Write-Host "     Voce esta em: $(Get-Location)" -ForegroundColor Yellow
    exit
}

# Copiar arquivos
Write-Host ""
Write-Host "[3/4] Copiando arquivos para XAMPP..." -ForegroundColor Yellow

$destination = "C:\xampp\htdocs\delivery-api"

try {
    if (Test-Path $destination) {
        Write-Host "  Removendo pasta antiga..." -ForegroundColor Yellow
        Remove-Item -Path $destination -Recurse -Force
    }
    
    Copy-Item -Path $localBackend -Destination $destination -Recurse -Force
    Write-Host "  OK Arquivos copiados com sucesso!" -ForegroundColor Green
    
} catch {
    Write-Host "  ERRO ao copiar:" -ForegroundColor Red
    Write-Host "     $($_.Exception.Message)" -ForegroundColor Red
    exit
}

# Verificar arquivos copiados
Write-Host ""
Write-Host "[4/4] Verificando arquivos..." -ForegroundColor Yellow

$files = @(
    "config\database.php",
    "api\login.php",
    "api\deliveries.php",
    "api\statistics.php"
)

$allOk = $true
foreach ($file in $files) {
    $fullPath = Join-Path $destination $file
    if (Test-Path $fullPath) {
        Write-Host "  OK $file" -ForegroundColor Green
    } else {
        Write-Host "  ERRO $file - FALTANDO!" -ForegroundColor Red
        $allOk = $false
    }
}

# Resumo
if ($allOk) {
    Write-Host ""
    Write-Host "================================" -ForegroundColor Cyan
    Write-Host "    PROXIMOS PASSOS" -ForegroundColor Cyan
    Write-Host "================================" -ForegroundColor Cyan
    Write-Host ""
    
    Write-Host "OK Backend instalado com sucesso!" -ForegroundColor Green
    Write-Host "   Local: C:\xampp\htdocs\delivery-api\" -ForegroundColor Cyan
    Write-Host ""
    
    Write-Host "AGORA VOCE PRECISA:" -ForegroundColor Yellow
    Write-Host ""
    Write-Host "1. Iniciar XAMPP:" -ForegroundColor White
    Write-Host "   - Abrir XAMPP Control Panel" -ForegroundColor Cyan
    Write-Host "   - Clicar START no Apache" -ForegroundColor Cyan
    Write-Host "   - Clicar START no MySQL" -ForegroundColor Cyan
    Write-Host ""
    
    Write-Host "2. Criar Base de Dados:" -ForegroundColor White
    Write-Host "   - Abrir: http://localhost/phpmyadmin" -ForegroundColor Cyan
    Write-Host "   - Clicar 'SQL' no topo" -ForegroundColor Cyan
    Write-Host "   - Copiar script do arquivo: backend\init_db.sql" -ForegroundColor Cyan
    Write-Host "   - Executar" -ForegroundColor Cyan
    Write-Host ""
    
    Write-Host "3. Testar API:" -ForegroundColor White
    Write-Host "   Rodar: .\DIAGNOSTICO_BD.ps1" -ForegroundColor Cyan
    Write-Host ""
    
    $ip = (Get-NetIPAddress -AddressFamily IPv4 | Where-Object {$_.InterfaceAlias -notlike "*Loopback*" -and $_.IPAddress -notlike "169.254.*"} | Select-Object -First 1).IPAddress
    
    if ($ip) {
        Write-Host "4. IP da maquina (dispositivo fisico): $ip" -ForegroundColor White
        Write-Host "   URL para app: http://$ip/delivery-api/" -ForegroundColor Cyan
        Write-Host ""
    }
    
} else {
    Write-Host ""
    Write-Host "================================" -ForegroundColor Red
    Write-Host "  ERRO ALGUNS ARQUIVOS FALTAM" -ForegroundColor Red
    Write-Host "================================" -ForegroundColor Red
    Write-Host ""
}

Write-Host "================================" -ForegroundColor Cyan
Write-Host ""
