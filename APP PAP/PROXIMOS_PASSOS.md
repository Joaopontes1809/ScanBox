# ✅ BACKEND INSTALADO COM SUCESSO!

## 📍 Status Atual:
```
✅ Pasta backend copiada para: C:\xampp\htdocs\delivery-api\
✅ Arquivos verificados: config, api/login, api/deliveries, api/statistics
✅ IP da máquina: 192.168.80.1
```

---

## 🎯 PRÓXIMOS PASSOS (EM ORDEM):

### **PASSO 1: Iniciar XAMPP** ⚡
```
1. Abrir "XAMPP Control Panel" (procurar no menu iniciar)
2. Clicar START no Apache (deve ficar verde)
3. Clicar START no MySQL (deve ficar verde)
```

---

### **PASSO 2: Criar Base de Dados** 💾

#### **A) Abrir phpMyAdmin:**
```
Abrir navegador e ir para:
http://localhost/phpmyadmin
```

#### **B) Executar SQL:**
```
1. Clicar na aba "SQL" (no topo)
2. APAGAR tudo que estiver na caixa
3. Copiar e colar o script abaixo
4. Clicar botão "Executar" (ou "GO")
```

#### **C) SCRIPT SQL (COPIAR TUDO):**
```sql
CREATE DATABASE IF NOT EXISTS delivery_system CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE delivery_system;

CREATE TABLE IF NOT EXISTS users (
    id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(100),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_login TIMESTAMP NULL,
    active BOOLEAN DEFAULT TRUE,
    INDEX idx_username (username),
    INDEX idx_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS deliveries (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    cx_number INT NOT NULL,
    company_name VARCHAR(200) NOT NULL,
    street VARCHAR(255) NOT NULL,
    postal_code VARCHAR(20) NOT NULL,
    city VARCHAR(100) NOT NULL,
    phone VARCHAR(50),
    email VARCHAR(100),
    lat DECIMAL(10, 8),
    lng DECIMAL(11, 8),
    status ENUM('PENDING', 'DELIVERED', 'FAILED') DEFAULT 'PENDING',
    fail_reason VARCHAR(255),
    fail_note TEXT,
    extracted_from VARCHAR(255),
    delivery_date DATE,
    delivered_at TIMESTAMP NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_user_date (user_id, delivery_date),
    INDEX idx_status (status),
    INDEX idx_cx_number (cx_number),
    INDEX idx_user_status (user_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS monthly_stats (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    month DATE NOT NULL,
    total_deliveries INT DEFAULT 0,
    delivered_count INT DEFAULT 0,
    failed_count INT DEFAULT 0,
    pending_count INT DEFAULT 0,
    success_rate DECIMAL(5, 2) DEFAULT 0.00,
    avg_per_day DECIMAL(5, 2) DEFAULT 0.00,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    UNIQUE KEY unique_user_month (user_id, month),
    INDEX idx_month (month)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO users (username, password, name, email) 
VALUES ('admin', '$2y$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'Admin User', 'admin@delivery.com')
ON DUPLICATE KEY UPDATE username=username;

INSERT INTO deliveries (user_id, cx_number, company_name, street, postal_code, city, status, delivery_date) VALUES
(1, 1, 'Amazon', 'Rua da República, 123', '1000-100', 'Lisboa', 'DELIVERED', CURDATE()),
(1, 2, 'CTT', 'Av. da Liberdade, 456', '1050-200', 'Lisboa', 'DELIVERED', CURDATE()),
(1, 3, 'DPD', 'Rua Augusta, 789', '1100-300', 'Lisboa', 'PENDING', CURDATE()),
(1, 4, 'DHL', 'Praça do Comércio, 10', '1100-400', 'Lisboa', 'DELIVERED', CURDATE()),
(1, 5, 'UPS', 'Rua das Flores, 20', '1200-500', 'Lisboa', 'FAILED', CURDATE());

SELECT 'Base de dados criada com sucesso!' as message;
SELECT COUNT(*) as total_users FROM users;
SELECT COUNT(*) as total_deliveries FROM deliveries;
```

#### **D) Verificar sucesso:**
Deve aparecer no final:
```
✅ "Base de dados criada com sucesso!"
✅ "total_users: 1"
✅ "total_deliveries: 5"
```

---

### **PASSO 3: Testar Conexão** 🧪
```powershell
.\DIAGNOSTICO_BD.ps1
```

**Deve aparecer:**
```
✅ Apache rodando na porta 80
✅ MySQL rodando na porta 3306
✅ Pasta backend existe
✅ API de login funciona!
   User ID: 1
   Token: eyJ0eXAi...
```

---

### **PASSO 4: Configurar App** 📱

#### **A) Para EMULADOR:**
Já está configurado! ✅  
(Usa `http://10.0.2.2/delivery-api/`)

#### **B) Para DISPOSITIVO FÍSICO:**

**1. Seu IP:** `192.168.80.1`  
**2. Editar arquivo:**
```
app\src\main\java\com\example\app\api\RetrofitClient.kt
```

**3. Mudar linha 18:**
```kotlin
// ANTES:
private const val BASE_URL = "http://10.0.2.2/delivery-api/"

// DEPOIS:
private const val BASE_URL = "http://192.168.80.1/delivery-api/"
```

**4. Recompilar:**
```powershell
.\gradlew.bat assembleDebug
```

---

### **PASSO 5: Testar no App** 📲

```
1. Instalar APK: app\build\outputs\apk\debug\app-debug.apk
2. Abrir app → Aba "Estatísticas"
3. Clicar "Login"
4. Utilizador: admin
5. Password: password
6. Clicar "Entrar"
7. Clicar "Sincronizar Agora"

ESPERADO:
✅ Mensagem: "Sincronizado com sucesso!"
✅ Estatísticas aparecem
```

---

## 🔥 RESUMO VISUAL DOS COMANDOS:

```powershell
# JÁ EXECUTADO:
✅ .\INSTALAR_BACKEND.ps1

# AGORA FAZER:
1. Abrir XAMPP → START Apache + MySQL
2. http://localhost/phpmyadmin → SQL → Copiar script acima
3. .\DIAGNOSTICO_BD.ps1 (verificar se tudo OK)
4. Se usar celular: editar RetrofitClient.kt com IP
5. Testar app!
```

---

## ❓ SE DER ERRO:

### **Apache não inicia:**
```
Ver qual programa está usando porta 80:
netstat -ano | findstr :80

Comum: Skype, IIS
Fechar e tentar novamente
```

### **MySQL não inicia:**
```
Ver qual programa está usando porta 3306:
netstat -ano | findstr :3306

Parar outro MySQL:
Stop-Service -Name MySQL* -Force
```

### **API não responde:**
```
Testar no navegador:
http://localhost/delivery-api/api/login.php

Se der erro 404:
- Verificar se Apache está rodando
- Verificar se arquivos estão em C:\xampp\htdocs\delivery-api\
```

---

## ✅ CHECKLIST:

- [✅] Backend copiado para XAMPP
- [ ] XAMPP Apache rodando
- [ ] XAMPP MySQL rodando
- [ ] Base de dados criada (SQL executado)
- [ ] Teste .\DIAGNOSTICO_BD.ps1 OK
- [ ] App conecta e sincroniza

---

**Agora siga os passos! Começa pelo PASSO 1 (abrir XAMPP)! 🚀**
