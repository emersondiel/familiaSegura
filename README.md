# Família Segura GPS

![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![MinSDK](https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-informational?style=flat-square)
![TargetSDK](https://img.shields.io/badge/Target%20SDK-36-informational?style=flat-square)

Aplicativo Android nativo para **rastreamento familiar em tempo real**, **monitoramento de zonas seguras (geofencing)**, **alertas de emergência SOS** e **agenda familiar colaborativa**, desenvolvido com arquitetura *offline-first* e sincronização em nuvem.

---

## Sumário

- [Visão Geral](#visão-geral)
- [Funcionalidades](#funcionalidades)
- [Stack Tecnológica](#stack-tecnológica)
- [Estrutura do Projeto](#estrutura-do-projeto)
- [Pré-requisitos](#pré-requisitos)
- [Configuração e Execução](#configuração-e-execução)
- [Segurança e Privacidade](#segurança-e-privacidade)
- [Documentação Complementar](#documentação-complementar)

---

## Visão Geral

O **Família Segura GPS** conecta grupos familiares em um ambiente isolado por código único (`FAM-XXXX`), permitindo acompanhar deslocamentos em tempo real com baixo consumo de bateria, configurar perímetros seguros com alertas instantâneos e acionar socorro imediato — mesmo com o aparelho bloqueado ou no modo silencioso.

---

## Funcionalidades

- **Rastreamento em Tempo Real & Telemetria**
  - Mapa interativo com suporte ao **Google Maps SDK** (`maps-compose`) e renderização alternativa via **OpenStreetMap/Leaflet**.
  - Execução contínua em segundo plano via `LocationForegroundService` com notificação persistente.
  - Exibição ao vivo de velocidade (km/h), precisão do GPS, nível de bateria, status de carregamento e último visto.
  - Três perfis de consumo de energia: *Alto Desempenho*, *Equilibrado* e *Economia de Energia*.

- **Segurança & Emergência (SOS)**
  - **Botão SOS** com confirmação para envio imediato de coordenadas de alta precisão aos familiares.
  - **SOS Físico Discreto** (`DiscreetHardwareSosDetector`) via toques rápidos no botão Power.
  - **Sirene Remota** (`SoundAlertManager`) com override de volume para localização de aparelho ou pedido de socorro.
  - Atalhos rápidos de emergência no Brasil (**190**, **192** e **193**).

- **Zonas Seguras (Geofencing)**
  - Criação de perímetros circulares (Casa, Escola, Trabalho, etc.) com raio configurável.
  - Alertas automáticos de entrada e saída via push (**Firebase Cloud Messaging**) e som.

- **Privacidade & Histórico Configurável**
  - Visualização de trajetos percorridos (`Polyline`) com pontos de parada.
  - Política de retenção configurável (TTL): **0h** (apenas tempo real, sem histórico), **24h** ou até **30 dias**.
  - **Modo Fantasma** temporário (até 6 horas) com controle de tutela parental para administradores.

- **Gestão Familiar & Agenda Colaborativa**
  - Convites via código familiar, link compartilhável e **QR Code** nativo (geração e leitura via CameraX + ZXing).
  - Hierarquia de papéis (*Administrador / Pai / Mãe*, *Membro* e *Criança*) com proteção contra revogação indevida de tutela.
  - Agenda compartilhada com abas *Hoje*, *Semana* e *Todos*, recorrência flexível e vínculo com zonas seguras.

- **Monetização (Google Play Billing)**
  - Integração nativa com **RevenueCat SDK** e suporte a modo Sandbox local quando a chave de produção não está configurada.

---

## Stack Tecnológica

| Camada | Tecnologia | Versão / Detalhes |
|---|---|---|
| **Linguagem** | Kotlin | `2.2.10` (Coroutines, `Flow`, `StateFlow`) |
| **UI** | Jetpack Compose + Material 3 | Compose BOM `2024.09.00` |
| **Arquitetura** | MVVM + Clean Architecture + Offline-First | `FamilyViewModel` + `FamilyRepository` |
| **Banco Local** | Room SQLite (KSP) | `2.7.0` + DataStore Preferences `1.1.7` |
| **Nuvem & Push** | Firebase (Auth, Firestore, FCM, AI) | Firebase BOM `34.17.0` |
| **Mapas & GPS** | Google Maps SDK, Maps Compose, Play Services Location | `19.0.0` / `6.4.4` / `21.3.0` |
| **Assinaturas** | RevenueCat Purchases SDK | `8.12.0` |
| **Câmera & QR** | CameraX + ZXing | `1.5.0` / `3.5.3` |
| **Build** | Android Gradle Plugin + Secrets Gradle Plugin | AGP `9.1.1`, Java `11` |

---

## Estrutura do Projeto

```text
familiasegura/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       └── java/com/example/
│           ├── FamilyTrackerApplication.kt
│           ├── MainActivity.kt
│           ├── data/
│           │   ├── local/          # Room (AppDatabase, Entities, DAOs, Converters) e SessionPreferencesManager
│           │   ├── model/          # Modelos de domínio e DTOs do Firestore
│           │   ├── remote/         # FirestoreSyncService (sync multi-dispositivo em tempo real)
│           │   ├── repository/     # FamilyRepository (regra offline-first + isolamento Debug/Release)
│           │   └── subscription/   # RevenueCatManager e modelos de planos
│           ├── service/            # LocationForegroundService, DiscreetHardwareSosDetector, FCM
│           ├── ui/
│           │   ├── components/     # Mapas, diálogos, QR Code scanner, Paywall offerings
│           │   ├── screens/        # MapScreen, MembersScreen, CalendarScreen, SafeZonesScreen, AlertsScreen, AccountScreen, PaywallScreen
│           │   └── theme/          # Tema Material 3, cores e tipografia
│           ├── util/               # CalendarNotificationHelper, SoundAlertManager, QrCodeGenerator
│           └── viewmodel/          # FamilyViewModel
├── gradle/libs.versions.toml       # Catálogo centralizado de dependências
├── firestore.rules                 # Regras de segurança do Cloud Firestore
├── .env.example                    # Modelo de variáveis de ambiente
├── PRD.md                          # Documento de Requisitos do Produto
├── DOCUMENTATION.md                # Especificação técnica detalhada
└── GUIA_PRODUCAO_E_MONETIZACAO.md  # Roteiro de publicação Firebase + Play Store + RevenueCat
```

---

## Pré-requisitos

- **Android Studio** (versão compatível com AGP `9.1.1` / Kotlin `2.2.10`)
- **JDK 11** ou superior
- **Android SDK** com `compileSdk 36` (`minSdk 24`, `targetSdk 36`)
- Conta no **Google Cloud Console** (chave do *Maps SDK for Android*)
- Projeto no **Firebase Console** (Authentication Anônimo + Cloud Firestore + FCM)
- Conta no **RevenueCat** (opcional para desenvolvimento — o app opera em Sandbox local sem a chave)

---

## Configuração e Execução

1. **Clone o repositório:**
   ```bash
   git clone https://github.com/emersondiel/familiaSegura.git
   cd familiaSegura
   ```

2. **Configure as variáveis de ambiente:**
   Copie o arquivo `.env.example` para `.env` na raiz do projeto e preencha suas chaves:
   ```bash
   cp .env.example .env
   ```
   ```properties
   MAPS_API_KEY=SUA_CHAVE_GOOGLE_MAPS
   REVENUECAT_API_KEY=goog_sua_chave_publica_aqui
   FIREBASE_PROJECT_ID=
   FIREBASE_API_KEY=
   FIREBASE_APPLICATION_ID=
   ```

3. **Configure o Firebase:**
   - Adicione o arquivo `google-services.json` do seu projeto Firebase em `app/google-services.json` (ou preencha as variáveis `FIREBASE_*` no `.env`).
   - Ative o método de login **Anônimo** no Firebase Authentication.
   - Publique as regras contidas em [`firestore.rules`](./firestore.rules) no Cloud Firestore.

4. **Compile e execute o projeto:**
   ```bash
   # Compilar APK Debug
   ./gradlew assembleDebug

   # Instalar no dispositivo/emulador conectado
   ./gradlew installDebug

   # Executar testes unitários
   ./gradlew testDebugUnitTest
   ```
   *(No Windows PowerShell/CMD, utilize `.\gradlew.bat` em vez de `./gradlew`.)*

---

## Segurança e Privacidade

- **Credenciais protegidas:** Arquivos sensíveis (`.env`, `app/google-services.json`, `local.properties`, `*.jks`, `*.keystore`) estão listados no [`.gitignore`](./.gitignore) e nunca devem ser versionados.
- **Isolamento de ambientes:** Em builds `Release` (`!BuildConfig.DEBUG`), nenhum dado fictício é semeado; o banco local inicia limpo apenas com o usuário real.
- **Conformidade LGPD:** Retenção configurável de histórico (incluindo modo `0h` sem gravação de rastro), purga automática por TTL e opção de exclusão definitiva de conta e dados.

---

## Documentação Complementar

- [PRD — Documento de Requisitos do Produto](./PRD.md)
- [Documentação Técnica Completa](./DOCUMENTATION.md)
- [Guia de Produção e Monetização](./GUIA_PRODUCAO_E_MONETIZACAO.md)
- [Regras de Segurança do Firestore](./firestore.rules)
