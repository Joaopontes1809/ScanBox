# 🔧 PROBLEMAS IDENTIFICADOS E SOLUÇÕES

## Data: 10/02/2026

---

## ❌ **PROBLEMA 1: Encomendas Desaparecem ao Fechar App**

### **Causa:**
O sistema usa `MutableStateFlow` que armazena dados apenas na **memória RAM**. Quando o app fecha, tudo é perdido.

### **Solução:**
Adicionar **Room Database** para persistência local.

### **Status:**
✅ Room Database configurado parcialmente  
⚠️ Requer recompilação completa

---

## ❌ **PROBLEMA 2: Pontos Pré-definidos no Mapa**

### **Causa:**
Sistema tem dados de exemplo hardcoded no código.

### **Solução:**
Remover dados de exemplo e só mostrar encomendas extraídas.

### **Locais a Verificar:**
```kotlin
// Procurar e remover linhas como:
deliveries (user_id, cx_number, company_name, ...)
VALUES (1, 1, 'Amazon', 'Rua da República', ...)
```

---

## ❌ **PROBLEMA 3: Popup Só Aparece no Destino Final**

### **Causa:**
Popup está programado para aparecer apenas quando abrir Waze.

### **Solução:**
Popup deve ficar SEMPRE VISÍVEL durante toda a rota, com botões para:
- ✓ Próxima CX (marcar atual como entregue e passar para próxima)
- ✗ Falha (marcar como falhada)
- 📍 Abrir Waze (abrir Waze para navegação)

---

## 🔥 **DECISÃO CRÍTICA:**

Tenho 2 opções:

### **OPÇÃO A: Corrigir Agora (Longo)**
```
Tempo: ~30-40 min
Passos:
1. Adicionar Room Database completo
2. Atualizar AddressRepository
3. Remover dados pré-definidos
4. Reescrever sistema de popup
5. Recompilar (~10 min)
6. Testar
```

### **OPÇÃO B: Sistema Rápido Simplificado (5-10 min)**
```
Tempo: 5-10 min
Passos:
1. Criar SharedPreferences para salvar encomendas
2. Limpar dados de exemplo
3. Ajustar popup para ser permanente
4. Recompilar (~10 min)
```

---

## 🎯 **QUAL VOCÊ PREFERE?**

**OPÇÃO A (Profissional):**
- ✅ Banco de dados real (Room)
- ✅ Performance ótima
- ✅ Escalável
- ❌ Mais demorado

**OPÇÃO B (Rápido):**
- ✅ Funciona imediatamente
- ✅ Mais simples
- ✅ Resolve problemas principais
- ⚠️ SharedPreferences tem limite de tamanho

---

## 📊 **RECOMENDAÇÃO:**

Para um sistema profissional de entregas com 90+ encomendas:
→ **OPÇÃO A (Room Database)**

Para teste rápido ou POC:
→ **OPÇÃO B (SharedPreferences)**

---

## 💬 **ME DIGA:**

**Qual opção você quer?**
- Digite "A" para solução profissional com Room
- Digite "B" para solução rápida com SharedPreferences

---

## 🔍 **DETALHES TÉCNICOS (para referência):**

### **Arquivos que precisam ser modificados:**

#### **OPÇÃO A (Room):**
```
✅ Criado: app/src/main/java/com/example/app/data/AppDatabase.kt
✅ Modificado: gradle/libs.versions.toml
✅ Modificado: app/build.gradle.kts

Falta:
- AddressRepository.kt (integrar Room)
- MapScreen.kt (remover pontos pré-definidos)
- OverlayService.kt (popup permanente)
```

#### **OPÇÃO B (SharedPreferences):**
```
Criar:
- AddressPreferences.kt (salvar/carregar JSON)

Modificar:
- AddressRepository.kt (usar SharedPreferences)
- MapScreen.kt (remover pontos pré-definidos)
- OverlayService.kt (popup permanente)
```

---

**AGUARDANDO SUA DECISÃO: A ou B?** 🚀
