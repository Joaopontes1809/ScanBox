# 🗺️ GUIA: Como Configurar Google Maps API Key

## ⚠️ PROBLEMA: Mapa não aparece

**Motivo:** A chave da API do Google Maps é de demonstração e não funciona.

## ✅ SOLUÇÃO RÁPIDA (5 minutos)

### **Passo 1: Obter API Key Grátis**

1. Ir para: https://console.cloud.google.com/
2. Fazer login com conta Google
3. Criar novo projeto (nome: "App Entregas")
4. No menu lateral: **APIs & Services** → **Credentials**
5. Clicar: **+ CREATE CREDENTIALS** → **API key**
6. Copiar a chave gerada (ex: `AIzaSyABC123...xyz789`)

### **Passo 2: Ativar APIs Necessárias**

1. No menu: **APIs & Services** → **Library**
2. Pesquisar e ativar:
   - ✅ **Maps SDK for Android**
   - ✅ **Geocoding API** (opcional, para endereços)
3. Clicar em **ENABLE** em cada uma

### **Passo 3: Configurar no App**

Editar arquivo: `app/src/main/res/values/google_maps_api.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <!-- Substituir pela sua chave real -->
    <string name="google_maps_key" translatable="false">SUA_CHAVE_AQUI</string>
</resources>
```

**Exemplo:**
```xml
<string name="google_maps_key" translatable="false">AIzaSyABC123def456GHI789jkl012MNO345pqr</string>
```

### **Passo 4: Recompilar App**

```bash
cd "C:\Users\AECE\Desktop\APP PAP"
.\gradlew.bat clean assembleDebug
```

---

## 🔐 ALTERNATIVA: Usar Mapa Sem API Key (Limitado)

Se não quiser configurar agora, pode usar coordenadas fixas de Lisboa:

**Editar:** `app/src/main/java/com/example/app/ui/screens/MapScreen.kt`

Linha 62-69, alterar para:
```kotlin
val defaultPosition = LatLng(38.7223, -9.1393) // Lisboa
val centerPosition = defaultPosition // Sempre centralizado em Lisboa
```

**Limitações:**
- ❌ Mapa não carrega (fundo cinza)
- ✅ Lista de endereços funciona normalmente
- ✅ Waze funciona (usa link direto)

---

## 📝 CHECKLIST

- [ ] Criar conta Google Cloud
- [ ] Criar projeto
- [ ] Gerar API key
- [ ] Ativar Maps SDK for Android
- [ ] Copiar chave para `google_maps_api.xml`
- [ ] Recompilar app
- [ ] Testar no dispositivo

---

## 💡 IMPORTANTE

**API Key Grátis Inclui:**
- ✅ 28.500 visualizações de mapa/mês GRÁTIS
- ✅ 40.000 geocoding requests/mês GRÁTIS
- ✅ Sem cartão de crédito necessário (até exceder limite)

**Para uso pessoal/testes é 100% grátis!**

---

## 🐛 TROUBLESHOOTING

### Mapa continua cinza após configurar?

1. **Verificar SHA-1 do app:**
```bash
cd "C:\Users\AECE\Desktop\APP PAP"
.\gradlew.bat signingReport
```

2. Copiar SHA-1 da linha `SHA1:` (em "Variant: debug")

3. Google Cloud Console → **Credentials** → clicar na API key

4. **Application restrictions** → Android apps

5. **Add an item:**
   - Package name: `com.example.app`
   - SHA-1: colar o valor copiado

6. Salvar e aguardar 5 minutos

### Ainda não funciona?

- Aguardar 10-15 minutos (propagação da API key)
- Limpar cache do app: Configurações → Apps → Gestor Entregas → Limpar dados
- Reinstalar app

---

## 📞 SUPORTE

Se ainda tiver problemas, verifique:
- [ ] API key copiada corretamente (sem espaços)
- [ ] Maps SDK for Android está ENABLED
- [ ] Aguardou 15 minutos após criar a key
- [ ] App foi recompilado após alterar XML
