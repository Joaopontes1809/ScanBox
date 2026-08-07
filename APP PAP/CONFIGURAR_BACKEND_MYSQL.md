# 🗄️ GUIA COMPLETO: Configurar Backend MySQL + XAMPP

## ⚠️ PROBLEMA: Base de dados não atualiza

**Motivos:**
1. Backend MySQL não está rodando
2. XAMPP não instalado/configurado
3. Tabelas não foram criadas

---

## ✅ SOLUÇÃO COMPLETA (15 minutos)

### **Passo 1: Instalar XAMPP**

1. **Download:** https://www.apachefriends.org/download.html
   - Escolher: **XAMPP para Windows**
   - Versão: 8.2.x ou superior

2. **Instalar:**
   - Executar instalador
   - Aceitar padrões
   - Instalar em: `C:\xampp\`
   - Componentes: Apache + MySQL (obrigatório)

3. **Iniciar Serviços:**
   - Abrir: **XAMPP Control Panel**
   - Clicar: **Start** em **Apache**
   - Clicar: **Start** em **MySQL**
   - Os dois devem ficar **verde**

### **Passo 2: Criar Base de Dados**

1. **Abrir phpMyAdmin:**
   - Navegador: http://localhost/phpmyadmin
   - Ou clicar **Admin** ao lado de MySQL no XAMPP

2. **Criar Database:**
   - Clicar em **New** (ou "Novo")
   - Nome: `delivery_system`
   - Collation: `utf8mb4_general_ci`
   - Clicar: **Create**

3. **Importar Estrutura:**
   - Selecionar database `delivery_system`
   - Aba **SQL**
   - Copiar e colar o conteúdo do arquivo `backend/init_db.sql`
   - Clicar: **Go** (Executar)

### **Passo 3: Copiar Arquivos Backend**

1. **Criar Pasta:**
```bash
# No Windows Explorer:
C:\xampp\htdocs\delivery-api\
```

2. **Copiar Arquivos:**
```
Origem: C:\Users\AECE\Desktop\APP PAP\backend\
Destino: C:\xampp\htdocs\delivery-api\

Estrutura final:
C:\xampp\htdocs\delivery-api\
├── api\
│   ├── login.php
│   ├── deliveries.php
│   └── statistics.php
├── config\
│   └── database.php
├── init_db.sql
└── README.md
```

3. **Verificar Permissões:**
   - Pasta deve ter permissão de leitura/escrita
   - Se der erro, clicar direito → Propriedades → Segurança

### **Passo 4: Configurar Conexão**

**Editar:** `C:\xampp\htdocs\delivery-api\config\database.php`

```php
<?php
$host = 'localhost';
$dbname = 'delivery_system';
$username = 'root';
$password = ''; // VAZIO por padrão no XAMPP

try {
    $pdo = new PDO("mysql:host=$host;dbname=$dbname;charset=utf8mb4", $username, $password);
    $pdo->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
} catch (PDOException $e) {
    die(json_encode(['success' => false, 'message' => 'Erro de conexão: ' . $e->getMessage()]));
}
?>
```

### **Passo 5: Testar Backend**

**1. Testar Conexão:**
- Navegador: http://localhost/delivery-api/config/database.php
- **Esperado:** Página em branco (se funcionar) ou erro de conexão

**2. Testar Login:**
- URL: http://localhost/delivery-api/api/login.php
- **Método:** POST (usar Postman ou curl)
- **Body:**
```json
{
  "username": "admin",
  "password": "password"
}
```

**Usando PowerShell:**
```powershell
$body = @{
    username = "admin"
    password = "password"
} | ConvertTo-Json

Invoke-RestMethod -Uri "http://localhost/delivery-api/api/login.php" -Method POST -Body $body -ContentType "application/json"
```

**Esperado:**
```json
{
  "success": true,
  "message": "Login bem-sucedido",
  "user": {
    "id": 1,
    "username": "admin",
    "name": "Administrador"
  },
  "token": null
}
```

### **Passo 6: Testar no App Android**

1. **Abrir App** → Aba **Estatísticas**

2. **Fazer Login:**
   - Clicar no ícone de login (canto superior)
   - Usuário: `admin`
   - Password: `password`
   - Clicar **Entrar**

3. **Verificar Mensagem:**
   - Se aparecer: "Login bem-sucedido!" → ✅ Funcionou!
   - Se aparecer: "Erro de conexão" → ⚠️ Ver troubleshooting

4. **Sincronizar Entregas:**
   - Extrair algumas encomendas (PDF/Excel)
   - Ir para Estatísticas
   - Clicar: **Sincronizar Agora**
   - Verificar mensagem de sucesso

5. **Verificar no phpMyAdmin:**
   - http://localhost/phpmyadmin
   - Selecionar `delivery_system` → `deliveries`
   - Ver se as encomendas aparecem

---

## 🔧 ESTRUTURA DO BANCO DE DADOS

### **Tabela: users**
```sql
id | username | password_hash | name           | email
---|----------|---------------|----------------|-------
1  | admin    | $2y$10$...   | Administrador  | NULL
```

### **Tabela: deliveries**
```sql
id | user_id | cx_number | company_name | street          | status
---|---------|-----------|--------------|-----------------|----------
1  | 1       | 1         | Amazon       | Rua ABC 123     | pending
2  | 1       | 2         | Amazon       | Av. XYZ 456     | delivered
```

### **Tabela: monthly_stats**
```sql
id | user_id | month   | total_deliveries | delivered_count | success_rate
---|---------|---------|------------------|-----------------|-------------
1  | 1       | 2026-02 | 50               | 45              | 90.00
```

---

## 🐛 TROUBLESHOOTING

### **Erro: "Não foi possível conectar ao servidor"**

**Solução 1: Verificar se XAMPP está rodando**
```powershell
# Verificar se Apache e MySQL estão ativos
netstat -ano | Select-String "80|3306"
```
- Porta 80: Apache
- Porta 3306: MySQL
- Se não aparecer, iniciar no XAMPP Control Panel

**Solução 2: Firewall do Windows**
- Permitir Apache e MySQL no Firewall
- XAMPP Control Panel → Config → Service and Port Settings

**Solução 3: Usar IP correto no emulador**
```kotlin
// RetrofitClient.kt
private const val BASE_URL = "http://10.0.2.2/delivery-api/"
```
- `10.0.2.2` = localhost no emulador Android
- Para dispositivo físico: usar IP da máquina (ex: `http://192.168.1.100/delivery-api/`)

### **Erro: "Tabela não encontrada"**

**Solução:**
1. Verificar se database `delivery_system` existe
2. Executar `backend/init_db.sql` novamente
3. Verificar se as 3 tabelas foram criadas:
   - users
   - deliveries
   - monthly_stats

### **Erro: "Access denied for user 'root'@'localhost'"**

**Solução:**
```php
// database.php
$password = ''; // Deixar VAZIO no XAMPP padrão

// Se definiu senha no MySQL:
$password = 'sua_senha_aqui';
```

### **App não sincroniza (dispositivo físico)**

**Solução: Descobrir IP do PC**
```powershell
ipconfig | Select-String "IPv4"
```
Exemplo: `192.168.1.100`

**Atualizar RetrofitClient:**
```kotlin
private const val BASE_URL = "http://192.168.1.100/delivery-api/"
```

**Recompilar app.**

---

## ✅ CHECKLIST FINAL

- [ ] XAMPP instalado
- [ ] Apache rodando (verde)
- [ ] MySQL rodando (verde)
- [ ] Database `delivery_system` criada
- [ ] Tabelas criadas (init_db.sql executado)
- [ ] Arquivos backend copiados para `C:\xampp\htdocs\delivery-api\`
- [ ] Login testado via navegador/Postman
- [ ] App faz login com sucesso
- [ ] Sincronização funciona
- [ ] Entregas aparecem no phpMyAdmin

---

## 📊 COMO SABER SE ESTÁ FUNCIONANDO

### **Teste Rápido:**

1. **Navegador:** http://localhost/delivery-api/api/login.php
   - ❌ Erro 404 → Backend não copiado
   - ❌ Erro MySQL → Database não criada
   - ✅ JSON com erro → Funcionando (só falta enviar POST)

2. **App Android:** Estatísticas → Login → "Login bem-sucedido!"
   - ✅ Mensagem verde → Conectado!
   - ❌ Erro vermelho → Ver troubleshooting

3. **phpMyAdmin:** `deliveries` tem linhas após sincronizar
   - ✅ Linhas aparecem → TUDO OK!

---

## 🎉 PARABÉNS!

Se chegou aqui, seu backend está 100% funcional:
- ✅ XAMPP rodando
- ✅ MySQL configurado
- ✅ API funcionando
- ✅ App sincronizando
- ✅ Estatísticas salvando

**Agora você pode:**
- Ver estatísticas mensais
- Sincronizar entregas automático
- Backup automático no servidor
- Múltiplos usuários (adicionar na tabela `users`)

🚀 **Sistema completo e operacional!**
