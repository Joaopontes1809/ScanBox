# SCRIPT DE DIAGNOSTICO - BASE DE DADOS
Write-Host ""
Write-Host "================================" -ForegroundColor Cyan
Write-Host "  DIAGNOSTICO MYSQL + APP  " -ForegroundColor Cyan
Write-Host "================================" -ForegroundColor Cyan
Write-Host ""

# 1. VERIFICAR PORTAS
Write-Host "[1/5] Verificando portas XAMPP..." -ForegroundColor Yellow

$apache = netstat -ano | Select-String ":80 " | Select-Object -First 1
$mysql = netstat -ano | Select-String ":3306 " | Select-Object -First 1

if ($apache) {
    Write-Host "  OK Apache rodando na porta 80" -ForegroundColor Green
} else {
    Write-Host "  ERRO Apache NAO esta rodando!" -ForegroundColor Red
    Write-Host "     Abra XAMPP e clique START no Apache" -ForegroundColor Yellow
}

if ($mysql) {
    Write-Host "  OK MySQL rodando na porta 3306" -ForegroundColor Green
} else {
    Write-Host "  ERRO MySQL NAO esta rodando!" -ForegroundColor Red
    Write-Host "     Abra XAMPP e clique START no MySQL" -ForegroundColor Yellow
}

# 2. VERIFICAR ARQUIVOS BACKEND
Write-Host ""
Write-Host "[2/5] Verificando arquivos backend..." -ForegroundColor Yellow

$xamppPath = "C:\xampp\htdocs\delivery-api"
$backendFiles = @(
    "config\database.php",
    "api\login.php",
    "api\deliveries.php",
    "api\statistics.php"
)

if (Test-Path $xamppPath) {
    Write-Host "  OK Pasta backend existe: $xamppPath" -ForegroundColor Green
    
    foreach ($file in $backendFiles) {
        $fullPath = Join-Path $xamppPath $file
        if (Test-Path $fullPath) {
            Write-Host "  OK $file" -ForegroundColor Green
        } else {
            Write-Host "  ERRO $file - FALTANDO!" -ForegroundColor Red
        }
    }
} else {
    Write-Host "  ERRO Pasta backend NAO existe!" -ForegroundColor Red
    Write-Host "     Copie a pasta 'backend' para C:\xampp\htdocs\" -ForegroundColor Yellow
    Write-Host "     Comando: .\INSTALAR_BACKEND.ps1" -ForegroundColor Cyan
}

# 3. TESTAR CONEXAO MYSQL
Write-Host ""
Write-Host "[3/5] Testando conexao MySQL..." -ForegroundColor Yellow

try {
    $mysqlTest = & mysql -u root -e "SELECT 1" 2>&1
    if ($LASTEXITCODE -eq 0) {
        Write-Host "  OK Conexao MySQL OK (sem password)" -ForegroundColor Green
    } else {
        Write-Host "  INFO MySQL requer password" -ForegroundColor Yellow
    }
} catch {
    Write-Host "  INFO Cliente mysql nao encontrado no PATH" -ForegroundColor Yellow
    Write-Host "     Teste manual: http://localhost/phpmyadmin" -ForegroundColor Cyan
}

# 4. TESTAR API DE LOGIN
Write-Host ""
Write-Host "[4/5] Testando API de login..." -ForegroundColor Yellow

$loginUrl = "http://localhost/delivery-api/api/login.php"
$loginBody = @{
    username = "admin"
    password = "password"
} | ConvertTo-Json

try {
    $response = Invoke-RestMethod -Uri $loginUrl -Method POST -Body $loginBody -ContentType "application/json" -ErrorAction Stop
    
    if ($response.success) {
        Write-Host "  OK API de login funciona!" -ForegroundColor Green
        Write-Host "     User ID: $($response.userId)" -ForegroundColor Cyan
        $tokenPreview = $response.token.Substring(0, [Math]::Min(20, $response.token.Length))
        Write-Host "     Token: ${tokenPreview}..." -ForegroundColor Cyan
    } else {
        Write-Host "  ERRO Login falhou: $($response.message)" -ForegroundColor Red
    }
} catch {
    Write-Host "  ERRO ao chamar API:" -ForegroundColor Red
    Write-Host "     $($_.Exception.Message)" -ForegroundColor Red
    Write-Host ""
    Write-Host "  SOLUCOES:" -ForegroundColor Yellow
    Write-Host "  1. Verificar se Apache esta rodando" -ForegroundColor Cyan
    Write-Host "  2. Verificar se arquivos estao em C:\xampp\htdocs\delivery-api\" -ForegroundColor Cyan
    Write-Host "  3. Testar manualmente: $loginUrl" -ForegroundColor Cyan
}

# 5. VERIFICAR BASE DE DADOS
Write-Host ""
Write-Host "[5/5] Verificando base de dados..." -ForegroundColor Yellow

try {
    $testResponse = Invoke-WebRequest -Uri $loginUrl -Method GET -ErrorAction Stop
    
    if ($testResponse.StatusCode -eq 200) {
        Write-Host "  OK Endpoint acessivel" -ForegroundColor Green
        
        $content = $testResponse.Content | ConvertFrom-Json -ErrorAction SilentlyContinue
        
        if ($content.error -like "*database*" -or $content.error -like "*Unknown database*") {
            Write-Host "  ERRO Base de dados 'delivery_system' NAO existe!" -ForegroundColor Red
            Write-Host ""
            Write-Host "  CRIAR BASE DE DADOS:" -ForegroundColor Yellow
            Write-Host "  1. Abrir: http://localhost/phpmyadmin" -ForegroundColor Cyan
            Write-Host "  2. Clicar 'SQL' no topo" -ForegroundColor Cyan
            Write-Host "  3. Colar script do arquivo: PROXIMOS_PASSOS.md" -ForegroundColor Cyan
            Write-Host "  4. Clicar 'Executar'" -ForegroundColor Cyan
        }
    }
} catch {
    Write-Host "  INFO Nao foi possivel verificar BD automaticamente" -ForegroundColor Yellow
    Write-Host "     Verificar manualmente: http://localhost/phpmyadmin" -ForegroundColor Cyan
}

# 6. OBTER IP PARA DISPOSITIVO FISICO
Write-Host ""
Write-Host "[6/5] IP da maquina (para dispositivo fisico):" -ForegroundColor Yellow

try {
    $ip = (Get-NetIPAddress -AddressFamily IPv4 | Where-Object {$_.InterfaceAlias -notlike "*Loopback*" -and $_.IPAddress -notlike "169.254.*"} | Select-Object -First 1).IPAddress

    if ($ip) {
        Write-Host "  IP: $ip" -ForegroundColor Green
        Write-Host "     URL para app: http://$ip/delivery-api/" -ForegroundColor Cyan
        Write-Host ""
        Write-Host "  ATENCAO: Editar no app:" -ForegroundColor Yellow
        Write-Host "     app\src\main\java\com\example\app\api\RetrofitClient.kt" -ForegroundColor Cyan
        Write-Host "     Linha 18: private const val BASE_URL = `"http://$ip/delivery-api/`"" -ForegroundColor Cyan
    } else {
        Write-Host "  INFO IP nao encontrado" -ForegroundColor Yellow
    }
} catch {
    Write-Host "  INFO Nao foi possivel obter IP" -ForegroundColor Yellow
}

# RESUMO
Write-Host ""
Write-Host "================================" -ForegroundColor Cyan
Write-Host "         RESUMO" -ForegroundColor Cyan
Write-Host "================================" -ForegroundColor Cyan
Write-Host ""

Write-Host "OK = Funciona | ERRO = Problema | INFO = Atencao" -ForegroundColor Gray

Write-Host ""
Write-Host "SE TUDO ESTIVER OK:" -ForegroundColor Green
Write-Host "  -> App deve conectar!" -ForegroundColor Green
Write-Host "  -> Estatisticas -> Login (admin/password)" -ForegroundColor Cyan
Write-Host "  -> Sincronizar Agora" -ForegroundColor Cyan

Write-Host ""
Write-Host "SE TEM ERRO:" -ForegroundColor Red
Write-Host "  -> Resolver problema indicado acima" -ForegroundColor Yellow
Write-Host "  -> Rodar script novamente" -ForegroundColor Cyan

Write-Host ""
Write-Host "================================" -ForegroundColor Cyan
Write-Host ""
