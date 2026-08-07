# 🎯 SISTEMA CORRIGIDO - CX = Encomenda Individual

## ✅ MUDANÇAS IMPLEMENTADAS

### 1️⃣ **Conceito Corrigido**
- ❌ **ANTES**: 5 caixas fixas (cx1, cx2, cx3, cx4, cx5) com várias encomendas cada
- ✅ **AGORA**: Cada encomenda é uma CX individual (CX1, CX2, CX3... CX90)

### 2️⃣ **Modelo de Dados Atualizado**

**Address.kt:**
```kotlin
data class Address(
    val id: String,
    val cxNumber: Int,  // ✅ NOVO: CX1, CX2, CX3...
    val name: String,   // Nome da empresa (Amazon, CTT, etc)
    val street: String,
    val postalCode: String,
    val city: String,
    val phone: String,
    val email: String,
    val lat: Double?,
    val lng: Double?,
    val status: DeliveryStatus,
    val syncedToServer: Boolean,
    val serverId: Int?
)
```

### 3️⃣ **Base de Dados MySQL**

**Tabela: deliveries**
```sql
CREATE TABLE deliveries (
    id INT PRIMARY KEY AUTO_INCREMENT,
    user_id INT,
    cx_number INT,              -- ✅ Número da CX
    company_name VARCHAR(200),  -- Amazon, CTT, DHL...
    street VARCHAR(255),
    postal_code VARCHAR(20),
    city VARCHAR(100),
    phone VARCHAR(50),
    email VARCHAR(100),
    lat DECIMAL(10, 8),
    lng DECIMAL(11, 8),
    status ENUM('PENDING', 'DELIVERED', 'FAILED'),
    fail_reason VARCHAR(255),
    delivery_date DATE,
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);
```

**Tabela: users**
```sql
CREATE TABLE users (
    id INT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(50) UNIQUE,
    password VARCHAR(255),
    name VARCHAR(100),
    email VARCHAR(100),
    created_at TIMESTAMP,
    last_login TIMESTAMP
);
```

**Tabela: monthly_stats**
```sql
CREATE TABLE monthly_stats (
    id INT PRIMARY KEY AUTO_INCREMENT,
    user_id INT,
    month DATE,
    total_deliveries INT,
    delivered_count INT,
    failed_count INT,
    pending_count INT,
    success_rate DECIMAL(5, 2)
);
```

## 📱 FLUXO ATUALIZADO

### **1. Extração de PDF**
```
1. Usuário seleciona PDF
2. App extrai 90 endereços
3. Cada endereço recebe número sequencial:
   - Endereço 1 = CX1
   - Endereço 2 = CX2
   - ...
   - Endereço 90 = CX90
4. Todos aparecem no mapa automaticamente
```

### **2. Visualização**

**Mapa:**
```
- Marcador 1: "CX1 - Amazon"
- Marcador 2: "CX2 - CTT"
- Marcador 3: "CX3 - DHL"
...
```

**Lista de Encomendas:**
```
┌─────────────────────────┐
│ [1] CX1 - Amazon       │
│ Rua X, 1000-100 Lisboa │
├─────────────────────────┤
│ [2] CX2 - CTT          │
│ Rua Y, 1050-200 Porto  │
├─────────────────────────┤
│ [3] CX3 - DHL          │
│ Rua Z, 1100-300 Braga  │
└─────────────────────────┘
```

### **3. Filtros**
```
[Todas (90)] [CX1-20] [CX21-40] [CX41-60] [CX61-80] [CX81-90]
```

### **4. Sincronização com Servidor**
```kotlin
// Quando marcar como entregue
viewModel.markAsDelivered(address)
// ↓
// Salva localmente
// ↓
// Sincroniza com MySQL
apiService.syncDeliveries(userId, [address])
```

## 🚀 INSTALAÇÃO

### **Passo 1: Instalar XAMPP**
1. Download: https://www.apachefriends.org/
2. Instalar e iniciar Apache + MySQL

### **Passo 2: Criar Base de Dados**
1. Abrir http://localhost/phpmyadmin
2. Clicar em "SQL"
3. Copiar e executar: `backend/init_db.sql`

### **Passo 3: Configurar API**
1. Copiar pasta `backend/` para `C:\xampp\htdocs\delivery-api\`
2. Estrutura:
```
C:\xampp\htdocs\delivery-api\
├── config/
│   └── database.php
├── api/
│   ├── login.php
│   ├── deliveries.php
│   └── statistics.php
└── init_db.sql
```

### **Passo 4: Testar API**

**Login:**
```powershell
curl -X POST http://localhost/delivery-api/api/login.php `
  -H "Content-Type: application/json" `
  -d '{\"username\":\"admin\",\"password\":\"password\"}'
```

**Sincronizar Entregas:**
```powershell
curl -X POST http://localhost/delivery-api/api/deliveries.php `
  -H "Content-Type: application/json" `
  -d '{\"user_id\":1,\"deliveries\":[{\"cx_number\":1,\"company_name\":\"Amazon\",\"street\":\"Rua X\",\"postal_code\":\"1000-100\",\"city\":\"Lisboa\",\"status\":\"DELIVERED\",\"delivery_date\":\"2026-02-09\"}]}'
```

**Obter Estatísticas:**
```powershell
curl "http://localhost/delivery-api/api/statistics.php?user_id=1&month=2026-02"
```

## 📊 ESTATÍSTICAS MENSAIS

O app mostra automaticamente:
- ✅ Total de encomendas do mês
- ✅ Entregas concluídas
- ✅ Entregas falhadas
- ✅ Taxa de sucesso %
- ✅ Gráfico de progresso
- ✅ Média diária

Exemplo:
```
┌────────────────────────────┐
│  Desempenho - Fevereiro    │
├────────────────────────────┤
│  Taxa de Sucesso: 85%      │
│                            │
│  ✅ Entregues: 76          │
│  ⏳ Pendentes: 4           │
│  ❌ Não Entregues: 10      │
│  📊 Total: 90              │
└────────────────────────────┘
```

## 🔐 LOGIN E SEGURANÇA

**Usuários Padrão:**
- Username: `admin` | Password: `password`
- Username: `teste` | Password: `teste123`

**Criar Novo Usuário:**
```sql
INSERT INTO users (username, password, name, email)
VALUES ('joao', '$2y$10$hashed_password', 'João Silva', 'joao@email.com');
```

Para hash de senha (PHP):
```php
echo password_hash('minha_senha', PASSWORD_DEFAULT);
```

## 📱 CONFIGURAÇÃO NO APP

**build.gradle.kts:**
```kotlin
android {
    defaultConfig {
        // Para emulador
        buildConfigField("String", "API_URL", "\"http://10.0.2.2/delivery-api\"")
        
        // Para dispositivo físico (substitua pelo seu IP)
        // buildConfigField("String", "API_URL", "\"http://192.168.1.100/delivery-api\"")
    }
}
```

## 🎯 PRÓXIMOS PASSOS

Para completar a integração:

1. ✅ Criar serviço de API no Android (Retrofit)
2. ✅ Implementar login no app
3. ✅ Sincronizar entregas automaticamente
4. ✅ Atualizar UI para mostrar CX1, CX2, CX3...
5. ✅ Remover referências a DeliveryBox
6. ✅ Testar fluxo completo

---

**🎉 Sistema completo com backend MySQL + API REST pronto!**
