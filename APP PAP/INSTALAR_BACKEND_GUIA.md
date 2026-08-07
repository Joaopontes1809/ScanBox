# 🚀 INSTALAR BACKEND - PASSO A PASSO

## ⚡ SOLUÇÃO RÁPIDA (3 MINUTOS)

---

## 📌 PASSO 1: EXECUTAR SCRIPT DE INSTALAÇÃO

### **No PowerShell:**
```powershell
cd "C:\Users\AECE\Desktop\APP PAP"
.\INSTALAR_BACKEND.ps1
```

### **O que o script faz:**
1. ✅ Verifica se XAMPP está instalado
2. ✅ Copia pasta `backend` para `C:\xampp\htdocs\delivery-api\`
3. ✅ Verifica todos os arquivos
4. ✅ Mostra script SQL para criar base de dados

---

## 📌 PASSO 2: INICIAR XAMPP

### **Abrir XAMPP Control Panel:**
```
1. Procurar "XAMPP" no menu iniciar
2. Abrir "XAMPP Control Panel"
3. Clicar START no Apache
4. Clicar START no MySQL
```

### **Aguardar ficar verde:**
```
Apache  [Running] ✅
MySQL   [Running] ✅
```

---

## 📌 PASSO 3: CRIAR BASE DE DADOS

### **Abrir phpMyAdmin:**
```
1. Abrir navegador
2. Ir para: http://localhost/phpmyadmin
```

### **Executar Script SQL:**
```
1. Clicar na aba "SQL" (no topo)
2. Copiar e colar o script abaixo
3. Clicar botão "Executar" (GO)
```

### **SCRIPT SQL (COPIAR TUDO):**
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

-- Inserir utilizador de teste
INSERT INTO users (email, name, password_hash) VALUES 
('admin', 'Admin User', '$2y$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi')
ON DUPLICATE KEY UPDATE email=email;

-- Verificar
SELECT 'Base de dados criada com sucesso!' AS status;
SELECT COUNT(*) AS total_users FROM users;
```

### **Verificar sucesso:**
```
Deve aparecer:
✅ "Base de dados criada com sucesso!"
✅ "total_users: 1"
```

---

## 📌 PASSO 4: TESTAR CONEXÃO

### **Executar diagnóstico:**
```powershell
.\DIAGNOSTICO_BD.ps1
```

### **Resultado esperado:**
```
[1/5] Verificando portas XAMPP...
  ✅ Apache rodando na porta 80
  ✅ MySQL rodando na porta 3306

[2/5] Verificando arquivos backend...
  ✅ Pasta backend existe: C:\xampp\htdocs\delivery-api
  ✅ config\database.php
  ✅ api\login.php
  ✅ api\deliveries.php
  ✅ api\statistics.php

[4/5] Testando API de login...
  ✅ API de login funciona!
     User ID: 1
     Token: eyJ0eXAiOiJKV1Qi...
```

### **Se aparecer ❌:**
O script mostra EXATAMENTE o que está errado e como corrigir!

---

## 📌 PASSO 5: CONFIGURAR APP

### **A) Se usar EMULADOR:**
O app já está configurado corretamente! ✅  
(Usa `http://10.0.2.2/delivery-api/`)

### **B) Se usar DISPOSITIVO FÍSICO:**

#### **1. Ver IP da máquina:**
```powershell
.\DIAGNOSTICO_BD.ps1
```
Vai aparecer algo como:
```
📱 IP: 192.168.1.100
   URL para app: http://192.168.1.100/delivery-api/
```

#### **2. Editar código do app:**
```
Arquivo: app\src\main\java\com\example\app\api\RetrofitClient.kt
Linha 18:
```

**ANTES:**
```kotlin
private const val BASE_URL = "http://10.0.2.2/delivery-api/"
```

**DEPOIS:**
```kotlin
private const val BASE_URL = "http://192.168.1.100/delivery-api/"
```
(Substituir `192.168.1.100` pelo seu IP!)

#### **3. Recompilar APK:**
```powershell
.\gradlew.bat assembleDebug
```

---

## 📌 PASSO 6: TESTAR NO APP

### **1. Instalar APK atualizado**
```
app\build\outputs\apk\debug\app-debug.apk
```

### **2. Abrir app**
```
1. Ir para aba "Estatísticas"
2. Clicar botão "Login"
```

### **3. Fazer login:**
```
Utilizador: admin
Password: password
```

### **4. Sincronizar:**
```
Clicar botão "Sincronizar Agora"
```

### **5. Verificar sucesso:**

**No app:**
```
✅ Mensagem: "Sincronizado com sucesso!"
✅ Estatísticas aparecem (se tiver dados)
```

**No phpMyAdmin:**
```
1. http://localhost/phpmyadmin
2. Clicar base de dados "delivery_system"
3. Clicar tabela "deliveries"
4. Deve aparecer CX1, CX2, CX3...
```

---

## ❌ PROBLEMAS E SOLUÇÕES

### **❌ Script INSTALAR_BACKEND.ps1 não funciona:**
```powershell
# Executar com permissões:
Set-ExecutionPolicy -ExecutionPolicy RemoteSigned -Scope CurrentUser
.\INSTALAR_BACKEND.ps1
```

### **❌ Apache não inicia (porta 80 ocupada):**
```
Ver no XAMPP Control Panel qual programa está usando porta 80

Comum: Skype, IIS, outro servidor web

Solução Skype:
Skype → Ferramentas → Opções → Avançado → Conexão
→ Desmarcar "Usar portas 80 e 443"
→ Reiniciar Skype
```

### **❌ MySQL não inicia (porta 3306 ocupada):**
```powershell
# Ver quem está usando:
netstat -ano | findstr :3306

# Parar outro MySQL:
Stop-Service -Name MySQL* -Force
```

### **❌ Erro "Access denied for user 'root'":**
```
phpMyAdmin → Usuários → root → Editar privilégios
→ Marcar "Todos os privilégios"
→ Executar
```

### **❌ App não conecta:**

**Emulador:**
```
URL DEVE SER: http://10.0.2.2/delivery-api/
NÃO USE: localhost ou 127.0.0.1
```

**Dispositivo físico:**
```
1. PC e celular na mesma WiFi?
2. Firewall bloqueando porta 80?
   Windows Firewall → Permitir app → Apache
3. Testar no navegador do celular:
   http://192.168.1.XXX/delivery-api/api/login.php
```

---

## ✅ CHECKLIST FINAL

- [ ] Script `.\INSTALAR_BACKEND.ps1` executado ✅
- [ ] XAMPP Apache rodando ✅
- [ ] XAMPP MySQL rodando ✅
- [ ] Base de dados criada (phpMyAdmin SQL) ✅
- [ ] Script `.\DIAGNOSTICO_BD.ps1` sem erros ✅
- [ ] RetrofitClient configurado (emulador ou IP) ✅
- [ ] App faz login com sucesso ✅
- [ ] Sincronização grava no MySQL ✅

---

## 🎉 SUCESSO!

**Quando tudo funcionar:**
```
App → Estatísticas → Login (admin/password) → Sincronizar
→ Mensagem "Sincronizado com sucesso!" ✅
→ phpMyAdmin mostra dados ✅
```

**Sistema 100% conectado! 🚀**

---

## 📞 COMANDOS ÚTEIS

### **Reiniciar XAMPP:**
```powershell
# Parar
Stop-Process -Name httpd, mysqld -Force -ErrorAction SilentlyContinue

# Iniciar pelo Control Panel
```

### **Ver logs de erro:**
```powershell
# Apache
Get-Content C:\xampp\apache\logs\error.log | Select-Object -Last 20

# MySQL
Get-Content C:\xampp\mysql\data\mysql_error.log | Select-Object -Last 20
```

### **Testar API manualmente:**
```powershell
$body = @{username="admin";password="password"} | ConvertTo-Json
Invoke-RestMethod -Uri "http://localhost/delivery-api/api/login.php" -Method POST -Body $body -ContentType "application/json"
```

---

**Agora é só seguir os passos! Qualquer erro, os scripts mostram a solução! 🎯**
