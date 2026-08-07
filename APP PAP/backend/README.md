# Backend API - Sistema de Entregas

## Estrutura de Pastas

```
backend/
├── config/
│   └── database.php
├── api/
│   ├── login.php
│   ├── register.php
│   ├── deliveries.php
│   ├── update_status.php
│   └── statistics.php
├── models/
│   ├── User.php
│   └── Delivery.php
└── init_db.sql
```

## Instalação

### 1. XAMPP
1. Instale o XAMPP: https://www.apachefriends.org/
2. Inicie Apache e MySQL
3. Acesse: http://localhost/phpmyadmin

### 2. Criar Base de Dados

Execute o SQL abaixo no phpMyAdmin:

```sql
-- Criar base de dados
CREATE DATABASE delivery_system CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE delivery_system;

-- Tabela de usuários
CREATE TABLE users (
    id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(100),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_login TIMESTAMP NULL,
    INDEX idx_username (username)
) ENGINE=InnoDB;

-- Tabela de entregas
CREATE TABLE deliveries (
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
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_user_date (user_id, delivery_date),
    INDEX idx_status (status),
    INDEX idx_cx_number (cx_number)
) ENGINE=InnoDB;

-- Tabela de estatísticas mensais (cache)
CREATE TABLE monthly_stats (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    month DATE NOT NULL,
    total_deliveries INT DEFAULT 0,
    delivered_count INT DEFAULT 0,
    failed_count INT DEFAULT 0,
    pending_count INT DEFAULT 0,
    success_rate DECIMAL(5, 2) DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    UNIQUE KEY unique_user_month (user_id, month)
) ENGINE=InnoDB;

-- Inserir usuário de teste
INSERT INTO users (username, password, name, email) 
VALUES ('admin', '$2y$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'Admin User', 'admin@example.com');
-- Senha: password
```

### 3. Configuração

Coloque todos os arquivos PHP na pasta: `C:\xampp\htdocs\delivery-api\`

### 4. Testar API

```bash
# Login
curl -X POST http://localhost/delivery-api/api/login.php \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"password"}'

# Estatísticas
curl http://localhost/delivery-api/api/statistics.php?user_id=1&month=2026-02
```

## Endpoints da API

### 1. **POST** `/api/login.php`
Login de usuário

**Request:**
```json
{
  "username": "admin",
  "password": "password"
}
```

**Response:**
```json
{
  "success": true,
  "user": {
    "id": 1,
    "username": "admin",
    "name": "Admin User",
    "email": "admin@example.com"
  },
  "token": "generated_jwt_token"
}
```

### 2. **POST** `/api/register.php`
Registrar novo usuário

**Request:**
```json
{
  "username": "joao",
  "password": "senha123",
  "name": "João Silva",
  "email": "joao@email.com"
}
```

### 3. **POST** `/api/deliveries.php`
Sincronizar entregas do app para o servidor

**Request:**
```json
{
  "user_id": 1,
  "deliveries": [
    {
      "cx_number": 1,
      "company_name": "Amazon",
      "street": "Rua da República, 123",
      "postal_code": "1000-100",
      "city": "Lisboa",
      "phone": "+351 123 456 789",
      "email": "contato@amazon.pt",
      "lat": 38.7223,
      "lng": -9.1393,
      "status": "DELIVERED",
      "delivery_date": "2026-02-09"
    }
  ]
}
```

### 4. **PUT** `/api/update_status.php`
Atualizar status de uma entrega

**Request:**
```json
{
  "delivery_id": 1,
  "status": "DELIVERED",
  "fail_reason": null,
  "fail_note": null
}
```

### 5. **GET** `/api/statistics.php`
Obter estatísticas mensais

**Parâmetros:**
- `user_id`: ID do usuário
- `month`: Mês no formato YYYY-MM (ex: 2026-02)

**Response:**
```json
{
  "success": true,
  "month": "2026-02",
  "stats": {
    "total_deliveries": 90,
    "delivered_count": 75,
    "failed_count": 10,
    "pending_count": 5,
    "success_rate": 83.33
  }
}
```

## Configuração no App Android

No arquivo `local.properties` ou `BuildConfig`:

```properties
API_BASE_URL=http://10.0.2.2/delivery-api
# 10.0.2.2 = localhost do emulador Android
```

Para dispositivo físico:
```properties
API_BASE_URL=http://SEU_IP_LOCAL/delivery-api
# Ex: http://192.168.1.100/delivery-api
```
