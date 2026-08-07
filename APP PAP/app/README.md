# Sistema de Extração de Endereços de PDF

Aplicação Android desenvolvida para extrair automaticamente endereços de documentos PDF e organizá-los na plataforma Wise, otimizando o processo de preparação de entregas.

## Funcionalidades

### 1. Sistema de Autenticação
- Login com email e password
- Registo de novos utilizadores
- Gestão de sessão persistente (SharedPreferences)
- Logout com confirmação
- Contas de teste disponíveis:
  - Admin: `admin@wise.com` / `admin123`
  - User: `user@wise.com` / `user123`

### 2. Extração Automática
- **PDFs**: Selecionar ficheiros PDF do dispositivo
- **Fotos**: Tirar foto de endereços com a câmera
- **Imagens**: Selecionar imagens da galeria
- Extrair texto completo usando OCR (ML Kit)
- Identificar automaticamente endereços, códigos postais, telefones e emails
- Suporte para formato de endereços portugueses
- Sistema melhorado de leitura de PDF (cópia para cache temporário)
- Logging detalhado para debug

### 3. Reconhecimento Inteligente
- Detecção de códigos postais (formato: XXXX-XXX)
- Identificação de moradas (Rua, Avenida, Travessa, etc.)
- Extração de contactos telefónicos (formato português)
- Reconhecimento de endereços de email
- Identificação automática de cidades portuguesas

### 4. Organização por Caixas
- Sistema de caixas de entrega (cx1, cx2, cx3, etc.)
- Atribuição manual de endereços a caixas
- Visualização de endereços por caixa
- Gestão de capacidade de caixas

### 5. Integração com Wise
- API REST para comunicação com plataforma Wise
- Envio de endereços organizados
- Atualização de entregas
- Sincronização de dados

## Arquitetura

### Estrutura de Pacotes

```
com.example.app/
├── auth/                   # Autenticação
│   ├── AuthRepository.kt
│   └── SessionManager.kt
├── data/                   # Modelos de dados
│   ├── Address.kt
│   ├── Contact.kt
│   ├── DeliveryBox.kt
│   └── User.kt
├── pdf/                    # Extração de PDFs
│   └── PDFExtractor.kt
├── ocr/                    # OCR com ML Kit
│   └── OCRProcessor.kt
├── parser/                 # Processamento de texto
│   └── AddressParser.kt
├── repository/             # Gestão de dados
│   └── AddressRepository.kt
├── viewmodel/              # Lógica de apresentação
│   ├── AddressViewModel.kt
│   └── AuthViewModel.kt
├── api/                    # Integração Wise
│   ├── WiseApiService.kt
│   └── WiseApiClient.kt
├── integration/            # Lógica de integração
│   └── WiseIntegration.kt
├── ui/
│   ├── screens/           # Ecrãs da aplicação
│   │   ├── LoginScreen.kt
│   │   ├── PDFExtractorScreen.kt
│   │   ├── CameraScreen.kt
│   │   ├── AddressListScreen.kt
│   │   └── DeliveryBoxesScreen.kt
│   └── theme/             # Tema da aplicação
└── MainActivity.kt         # Atividade principal
```

## Tecnologias Utilizadas

### Android
- **Kotlin**: Linguagem de programação
- **Jetpack Compose**: UI moderna e declarativa
- **Material Design 3**: Design system
- **ViewModel & StateFlow**: Gestão de estado
- **SharedPreferences**: Persistência de sessão

### Bibliotecas
- **PDFBox Android**: Extração de texto de PDFs
- **ML Kit Text Recognition**: OCR para reconhecimento de texto em imagens
- **CameraX**: API moderna de câmera
- **Coil**: Carregamento de imagens
- **Retrofit**: Cliente HTTP para API REST
- **OkHttp**: Cliente HTTP robusto
- **Gson**: Serialização/deserialização JSON
- **Coroutines**: Programação assíncrona

## Padrões Utilizados

### MVVM (Model-View-ViewModel)
- **Model**: Modelos de dados (Address, User, etc.)
- **View**: UI em Compose (Screens)
- **ViewModel**: Lógica de apresentação e estado

### Repository Pattern
- Abstração da fonte de dados
- Centralização da lógica de acesso a dados
- Facilita testes e manutenção

### Session Management
- Gestão centralizada de autenticação
- Persistência de dados de sessão
- Controlo de acesso baseado em estado

## Como Usar

### 1. Login
1. Abrir a aplicação
2. Inserir email e password
3. Ou criar nova conta com "Registar"
4. Usar contas de teste para demo

### 2. Extrair Endereços
1. Após login, no ecrã "Extrair"
2. Escolher uma das opções:
   - **Selecionar PDF**: Escolher ficheiro PDF do dispositivo
   - **Tirar Foto**: Usar câmera para fotografar endereço
   - **Selecionar Imagem**: Escolher imagem da galeria
3. Aguardar processamento automático (PDF ou OCR)
4. Ver endereços extraídos

### 3. Visualizar Endereços
- No ecrã "Endereços": lista de todos extraídos
- Informações: nome, morada, código postal, cidade, contactos
- Opção de eliminar endereços incorretos

### 4. Organizar por Caixas
1. No ecrã "Caixas"
2. Visualizar caixas disponíveis (cx1, cx2, etc.)
3. Ver endereços atribuídos a cada caixa
4. Remover endereços se necessário

### 5. Terminar Sessão
- Tocar no ícone de logout no topo
- Confirmar logout
- Retorna ao ecrã de login

## Configuração

### Requisitos
- Android Studio Hedgehog ou superior
- Android SDK 24+ (Android 7.0+)
- Gradle 8.0+
- Kotlin 1.9+

### Permissões
```xml
<uses-feature android:name="android.hardware.camera" android:required="false" />
<uses-permission android:name="android.permission.CAMERA" />
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" android:maxSdkVersion="32" />
<uses-permission android:name="android.permission.READ_MEDIA_IMAGES" />
<uses-permission android:name="android.permission.READ_MEDIA_VIDEO" />
<uses-permission android:name="android.permission.READ_MEDIA_AUDIO" />
<uses-permission android:name="android.permission.READ_MEDIA_VISUAL_USER_SELECTED" />
<uses-permission android:name="android.permission.MANAGE_EXTERNAL_STORAGE" />
```

## Funcionalidades Implementadas

### 1. Problema: PDF não abre no emulador
**Solução:**
1. Adicionadas permissões INTERNET e MANAGE_EXTERNAL_STORAGE
2. PDFExtractor melhorado:
   - Copia PDF para cache temporário antes de processar
   - Usa File em vez de InputStream direto
   - Logging detalhado para debug
   - Mensagens de erro em português
3. Tratamento robusto de erros

### 2. Sistema de Login
**Implementação:**
1. AuthRepository com mock de utilizadores
2. SessionManager com SharedPreferences
3. AuthViewModel para gestão de estado
4. LoginScreen com UI moderna
5. Navegação condicional baseada em estado de login

### 3. Captura de Foto e OCR
**Implementação:**
1. CameraX para captura de fotos
2. ML Kit Text Recognition para OCR
3. OCRProcessor para processar imagens
4. Integração com AddressParser existente
5. Três opções de entrada:
   - Selecionar PDF
   - Tirar foto com câmera
   - Selecionar imagem da galeria
6. Permissões de câmera com solicitação em runtime

## Solução de Problemas

### PDF não é extraído
- Verificar se o PDF contém texto (não imagem escaneada)
- Verificar permissões de leitura nas configurações do dispositivo
- Verificar formato do PDF (deve ser válido)
- Ver logs do logcat para detalhes do erro

### Endereços não reconhecidos
- Verificar formato dos endereços no PDF
- Deve conter código postal formato XXXX-XXX
- Morada deve começar com Rua, Avenida, etc.

### Erro de login
- Verificar email e password
- Usar contas de teste fornecidas

## Estrutura de Navegação

```
AppMain
├── LoginScreen (se não autenticado)
└── MainScreen (se autenticado)
    ├── PDFExtractorScreen (Extrair)
    ├── AddressListScreen (Endereços)
    └── DeliveryBoxesScreen (Caixas)
```

## Segurança

- Passwords em AuthRepository (mock para demo)
- Token de sessão gerado localmente
- Session expira ao fazer logout
- Validação de inputs no registo

## Licença

Projeto desenvolvido para Prova de Aptidão Profissional (PAP).
