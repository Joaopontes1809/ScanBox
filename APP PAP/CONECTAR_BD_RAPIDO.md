# 🚀 CONECTAR BASE DE DADOS EM 5 MINUTOS

## ⚡ GUIA RÁPIDO

### **PASSO 1: INSTALAR BACKEND**
```powershell
.\INSTALAR_BACKEND.ps1
```

Este script:
- ✅ Copia pasta `backend` para `C:\xampp\htdocs\delivery-api\`
- ✅ Verifica todos os arquivos
- ✅ Mostra script SQL para copiar

---

### **PASSO 2: INICIAR XAMPP**
```
1. Abrir "XAMPP Control Panel"
2. Clicar START no Apache (porta 80)
3. Clicar START no MySQL (porta 3306)
4. Aguardar ficarem verdes ✅
```

---

### **PASSO 3: CRIAR BASE DE DADOS**

#### **Método 1 - Copiar/Colar (RECOMENDADO):**
```
1. Abrir: http://localhost/phpmyadmin
2. Clicar "SQL" no topo
3. Copiar e colar o script abaixo:
```

```sql
-- Criar base de dados
CREATE DATABASE IF NOT EXISTS delivery_system 
CHARACTER SET utf8mb4 
COLLATE utf8mb4_unicode_ci;

USE delivery_system;

-- Tabela de utilizadores
CREATE TABLE IF NOT EXISTS users (
    id INT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(255) UNIQUE NOT NULL,
    name VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_email (email)
) ENGINE=InnoDB;

-- Tabela de entregas
CREATE TABLE IF NOT EXISTS deliveries (
    id VARCHAR(50) PRIMARY KEY,
    user_id INT NOT NULL,
    cx_number INT NOT NULL,
    company_name VARCHAR(255) NOT NULL,
    street TEXT NOT NULL,
    postal_code VARCHAR(20) NOT NULL,
    city VARCHAR(100) NOT NULL,
    lat DOUBLE NULL,
    lng DOUBLE NULL,
    status ENUM('PENDING', 'DELIVERED', 'FAILED') DEFAULT 'PENDING',
    delivery_date DATE NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_user_date (user_id, delivery_date),
    INDEX idx_status (status),
    INDEX idx_cx_number (cx_number)
) ENGINE=InnoDB;

-- Tabela de estatísticas
CREATE TABLE IF NOT EXISTS statistics (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    month INT NOT NULL,
    year INT NOT NULL,
    total_deliveries INT DEFAULT 0,
    successful_deliveries INT DEFAULT 0,
    failed_deliveries INT DEFAULT 0,
    success_rate DECIMAL(5,2) DEFAULT 0.00,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    UNIQUE KEY unique_user_month (user_id, month, year),
    INDEX idx_user_period (user_id, year, month)
) ENGINE=InnoDB;

-- Inserir utilizador padrão
INSERT INTO users (email, name, password_hash) VALUES 
('admin@wise.com', 'Admin', '$2y$10$YourHashedPasswordHere')
ON DUPLICATE KEY UPDATE email=email;

-- Verificar
SELECT 'Base de dados criada com sucesso!' AS status;
SELECT COUNT(*) AS total_users FROM users;
```

```
4. Clicar "Executar" (botão GO)
5. Verificar mensagem: "Base de dados criada com sucesso!"
```

#### **Método 2 - Importar Arquivo:**
```
1. Abrir: http://localhost/phpmyadmin
2. Clicar "Importar"
3. Escolher arquivo: C:\xampp\htdocs\delivery-api\init_db.sql
4. Clicar "Executar"
```

---

### **PASSO 4: TESTAR CONEXÃO**
```powershell
.\DIAGNOSTICO_BD.ps1
```

**Esperado:**
```
[1/5] Verificando portas XAMPP...
  ✅ Apache rodando na porta 80
  ✅ MySQL rodando na porta 3306

[2/5] Verificando arquivos backend...
  ✅ Pasta backend existe
  ✅ config\database.php
  ✅ api\login.php
  ...

[4/5] Testando API de login...
  ✅ API de login funciona!
     User ID: 1
     Token: eyJ0eXAiOiJKV1Qi...
```

**Se aparecer ❌:** Script mostra exatamente como corrigir!

---

### **PASSO 5: CONECTAR APP**

#### **A) Para Emulador Android:**
```kotlin
// app/src/main/java/com/example/app/api/RetrofitClient.kt
private const val BASE_URL = "http://10.0.2.2/delivery-api/"
```

#### **B) Para Dispositivo Físico:**
```
1. Rodar: .\DIAGNOSTICO_BD.ps1
2. Ver "IP da máquina": 192.168.1.XXX
3. Editar: app/src/main/java/com/example/app/api/RetrofitClient.kt
4. Alterar linha 18:
   private const val BASE_URL = "http://192.168.1.XXX/delivery-api/"
```

---

### **PASSO 6: TESTAR NO APP**
```
1. Abrir app
2. Ir para "Estatísticas"
3. Clicar "Login"
4. Utilizador: admin@wise.com
5. Password: admin123
6. Clicar "Entrar"
7. Clicar "Sincronizar Agora"

VERIFICAR:
- Mensagem: "Sincronizado com sucesso!" ✅
- phpMyAdmin → deliveries → Ver CX1, CX2, CX3...
```

---

## 🐛 PROBLEMAS COMUNS

### **❌ Apache não inicia (porta 80 ocupada):**
```powershell
# Ver quem está usando porta 80
netstat -ano | findstr :80

# Se for Skype:
Skype → Ferramentas → Opções → Avançado → Conexão
→ Desmarcar "Usar portas 80 e 443"

# Se for IIS:
Painel de Controle → Programas → Ativar/Desativar
→ Desmarcar "Internet Information Services"
```

### **❌ MySQL não inicia (porta 3306 ocupada):**
```powershell
# Ver quem está usando porta 3306
netstat -ano | findstr :3306

# Parar serviço MySQL Windows:
Stop-Service -Name MySQL80 -Force
```

### **❌ API retorna erro 404:**
```
1. Verificar: http://localhost/delivery-api/api/login.php
2. Se não abrir:
   - Verificar se Apache está rodando
   - Verificar se pasta existe: C:\xampp\htdocs\delivery-api\
   - Rodar: .\INSTALAR_BACKEND.ps1 novamente
```

### **❌ Erro "Unknown database 'delivery_system'":**
```
Base de dados não foi criada!

Solução:
1. http://localhost/phpmyadmin
2. SQL → Colar script do PASSO 3
3. Executar
```

### **❌ App não conecta (emulador):**
```
Verificar URL:
app/src/main/java/com/example/app/api/RetrofitClient.kt

DEVE SER:
private const val BASE_URL = "http://10.0.2.2/delivery-api/"

NÃO USE:
- http://localhost/... ❌
- http://127.0.0.1/... ❌
```

### **❌ App não conecta (dispositivo físico):**
```
1. Ver IP: .\DIAGNOSTICO_BD.ps1
2. Testar no navegador do celular:
   http://192.168.1.XXX/delivery-api/api/login.php
3. Se não abrir:
   - PC e celular na mesma WiFi?
   - Firewall bloqueando porta 80?
```

---

## 📋 CHECKLIST RÁPIDO

- [ ] XAMPP instalado
- [ ] Apache rodando (porta 80) ✅
- [ ] MySQL rodando (porta 3306) ✅
- [ ] Backend copiado: `.\INSTALAR_BACKEND.ps1`
- [ ] Base de dados criada (phpMyAdmin SQL)
- [ ] Diagnóstico OK: `.\DIAGNOSTICO_BD.ps1`
- [ ] RetrofitClient configurado (emulador ou IP)
- [ ] App conecta e sincroniza ✅

---

## 🎯 RESUMO DOS COMANDOS

```powershell
# 1. Instalar backend
.\INSTALAR_BACKEND.ps1

# 2. Criar BD (copiar script SQL no phpMyAdmin)
# http://localhost/phpmyadmin → SQL → Executar

# 3. Testar
.\DIAGNOSTICO_BD.ps1

# 4. Ver logs de erro (se falhar)
Get-Content C:\xampp\apache\logs\error.log | Select-Object -Last 20
```

---

## 📞 SUPORTE RÁPIDO

### **Verificar logs Apache:**
```powershell
Get-Content C:\xampp\apache\logs\error.log | Select-Object -Last 50
```

### **Verificar logs MySQL:**
```powershell
Get-Content C:\xampp\mysql\data\mysql_error.log | Select-Object -Last 50
```

### **Testar API manualmente:**
```powershell
$body = @{username="admin@wise.com";password="admin123"} | ConvertTo-Json
Invoke-RestMethod -Uri "http://localhost/delivery-api/api/login.php" -Method POST -Body $body -ContentType "application/json"
```

---

## 🎉 SUCESSO!

**Quando tudo funcionar:**
- ✅ Apache + MySQL rodando
- ✅ API responde no navegador
- ✅ App faz login
- ✅ Sincronização grava no MySQL
- ✅ phpMyAdmin mostra dados

**Sistema completo e conectado! 🚀**
