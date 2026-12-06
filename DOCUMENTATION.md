# Documentação Completa e Especificação Técnica - Familia Segura GPS

Guia abrangente de arquitetura de software, componentes, fluxos de negócio e **catálogo completo de todos os recursos implementados** no aplicativo Android **Familia Segura GPS**.

---

## 1. Visão Geral do Produto

O **Familia Segura GPS** é uma solução completa de segurança pessoal e proteção familiar em tempo real, desenvolvida com os padrões mais modernos do ecossistema Android (Jetpack Compose, Clean Architecture, Room Database, Cloud Firestore e RevenueCat).

O aplicativo permite que famílias compartilhem suas localizações com alta precisão e privacidade absoluta, recebam alertas imediatos de cerca virtual (geofencing), acionem socorro de emergência via botão SOS e atalhos físicos silenciosos, e sincronizem uma agenda familiar colaborativa.

---

## 2. Catálogo Completo de Recursos Implementados

### 2.1. Rastreamento e Geolocalização em Tempo Real
* **Mapa Interativo Duplo:** Suporte nativo ao **Google Maps SDK** (com marcadores dinâmicos, rotas com `Polyline` e círculos de geofence) e renderizador alternativo WebView baseado em OpenStreetMap/Leaflet.
* **Velocímetro e Telemetria ao Vivo:** Medição contínua de velocidade em km/h, precisão do sinal GPS em metros (±Xm), rumo (heading degrees) e horário da última sincronização (*Last Seen*).
* **Serviço Contínuo em Segundo Plano (Foreground Service):** Execução contínua mesmo com a tela do aparelho desligada ou com outros apps abertos, mantida por uma notificação persistente na barra de status do Android (`LocationForegroundService`).
* **Três Modos de Otimização de Bateria:**
  * **Alto Desempenho / Tempo Real:** Amostragem contínua a cada poucos segundos.
  * **Equilibrado (Padrão):** Otimizado para o dia a dia com baixo consumo de bateria.
  * **Economia de Energia:** Atualizações espaçadas com menor consumo de rede e GPS.

---

### 2.2. Segurança, Emergência e Botão SOS
* **Botão SOS de Emergência em Destaque:** Disparo de socorro visual e telemétrico que envia instantaneamente as coordenadas de máxima precisão aos familiares conectados.
* **Alarme Sonoro Remoto (Sirene Synthetizada / Ringtone):** Capacidade de acionar remotamente uma sirene sonoro de alta intensidade no aparelho de um familiar ou no próprio dispositivo para socorro imediato ou localização de aparelho perdido (`SoundAlertManager`).
* **SOS Físico Silencioso (Hardware Power Button Detector):** Detector inteligente de toques rápidos no botão físico de Power/Liga-desliga do aparelho. Permite enviar socorro em situações de risco sem precisar tirar o telefone do bolso ou desbloquear a tela.
* **Atalhos Rápidos de Discagem de Emergência no Brasil:**
  * **190:** Polícia Militar
  * **192:** SAMU / Ambulância
  * **193:** Corpo de Bombeiros

---

### 2.3. Cerca Virtual e Zonas Seguras (Geofencing)
* **Criação de Zonas Personalizadas:** Definição de locais como Casa, Escola, Trabalho, Academia e Casa dos Avós com raio configurável em metros (50m a 2000m).
* **Alertas Automáticos de Entrada e Saída:** Notificações push e sonoras em tempo real quando qualquer membro da família entra ou sai do perímetro seguro.
* **Mapeamento Visual:** Círculos translúcidos coloridos renderizados diretamente no mapa interativo com ícone da categoria.

---

### 2.4. Histórico de Trajetos e Privacidade Absoluta
* **Rastro de Percurso (Breadcrumbs):** Visualização da rota percorrida pelo membro no mapa através de linha conectada (`Polyline`) com pontos de parada e velocidade registrada.
* **Política de Retenção Configurável:** O administrador pode escolher o tempo de retenção do histórico no banco de dados:
  * **0 Horas (Apenas Tempo Real):** O aplicativo opera 100% ao vivo sem gravar absolutamente nenhum rastro ou histórico anterior. Máxima privacidade e consumo zero de armazenamento.
  * **24 Horas:** Padrão gratuito.
  * **7 Dias / 15 Dias / 30 Dias:** Histórico estendido para assinantes Premium.
* **Expurgo Automático (TTL):** Limpeza automática periódica que apaga de forma irreversível os registros que ultrapassam a janela configurada.
* **Modo Fantasma Voluntário (Ghost Mode):** Permite que qualquer membro congele sua localização por até 6 horas para preservar sua privacidade pessoal. O status é indicado visualmente com badge de fantasma no mapa e na lista de membros.
* **Tutela Parental sobre o Modo Fantasma:** Pais e administradores possuem o privilégio de desativar remotamente o Modo Fantasma de filhos caso haja preocupação de segurança.

---

### 2.5. Gestão Familiar e Controle de Acesso
* **Grupos Familiares Isolados:** Cada família opera em um ambiente protegido por código único (`FAM-XXXX`).
* **Convites Simples via WhatsApp e QR Code:**
  * Geração instantânea de QR Code nativo para leitura rápida de câmera entre aparelhos.
  * Compartilhamento direto com texto formatado e link para WhatsApp, Telegram ou SMS.
* **Papéis e Hierarquia Familiar:**
  * **Administrador / Pai / Mãe:** Gestão de zonas seguras, histórico estendido, cancelamento de modo fantasma e convite de membros.
  * **Regra de Tutela Parental:** Proteção de código que impede a revogação acidental ou indevida de privilégios de pais/mães.
  * **Filhos e Dependentes:** Visualização do mapa e envio de SOS com proteção parental.
* **Telemetria de Dispositivo dos Filhos:**
  * Alerta preventivo automático quando a bateria do celular de um membro estiver abaixo de 15%.
  * Indicação visual se o aparelho está carregando na tomada e status online/offline.

---

### 2.6. Agenda Familiar Colaborativa
* **Visualização Multidimensional:** Abas dedicadas para **Hoje**, **Semana** e **Todos os Eventos**.
* **Recorrência Avançada de Compromissos:**
  * Não se repete (Evento único)
  * Diário (Todos os dias)
  * Dias Úteis (Segunda a Sexta-feira)
  * Semanal (com seleção múltipla de dias da semana: Seg, Ter, Qua, Qui, Sex, Sáb, Dom)
  * Mensal
* **Vinculação com Zonas Seguras:** Associação de um compromisso a uma zona (ex: *Aula de Natação na Academia* ou *Aulas na Escola*).
* **Atribuição de Membros:** Designação de um responsável principal e convite para múltiplos membros da família.
* **Sincronização com o Calendário Nativo:** Exportação com um clique para o Google Agenda do aparelho Android.
* **Compartilhamento Completo da Agenda:** Envio da pauta de compromissos da família formatada por WhatsApp.

---

### 2.7. Monetização e Assinaturas (RevenueCat + Google Play Billing)
* **Três Níveis de Planos com 7 Dias Grátis:**
  * **Plano Família 3 (`plan_req_3_members`):** R$ 34,90/mês para até 3 membros.
  * **Plano Família 4 (`plan_req_4_members`):** R$ 39,90/mês para até 4 membros.
  * **Plano Família Completo (`plan_online_unlimited`):** R$ 59,90/mês para até 5 membros, tempo real ilimitado e suporte VIP.
* **Vagas Extras para Membros Adicionais:**
  * Adição de vagas avulsas por **R$ 10,00 / membro / mês** (com limite de expansão até 10 membros na família).
* **Arquitetura Resiliente com Sandbox:**
  * Validação inteligente de chave de produção (`isRealRevenueCatConfigured`).
  * Em ambiente de desenvolvimento e emuladores, o app opera em **Modo Sandbox / Simulação local segura**, permitindo testar compras, upgrades, cancelamentos e restaurações sem gerar erros no console.
  * Em produção, integra nativamente ao Google Play Billing.

---

### 2.8. Arquitetura de Produção e Separação de Ambientes
* **Isolamento de Dados de Teste (`BuildConfig.DEBUG`):**
  * **Em compilações de Produção (Release):** Nenhum dado de exemplo (membros fictícios, zonas ou compromissos falsos) é carregado. O banco SQLite inicia **100% limpo**, contendo apenas o perfil real do usuário administrador.
  * **Em compilações de Desenvolvimento (Debug):** Dados demonstrativos são carregados para validação da interface.
* **Botão "Limpar Dados Simulados":** Na tela Conta, permite zerar instantaneamente os dados fictícios a qualquer momento para testes em branco no mundo real.
* **Em conformidade com a LGPD e Google Play:**
  * Opção de **Exclusão Definitiva de Conta e Dados**.
  * Criptografia ponta a ponta em trânsito (HTTPS / TLS 1.3).
  * Documentos completos gerados no projeto: `PRIVACY_POLICY.md` e `CHECKLIST_PUBLICACAO_GOOGLE_PLAY.md`.

---

## 3. Stack Tecnológica e Bibliotecas

| Camada | Tecnologia | Detalhes |
|---|---|---|
| **Linguagem** | Kotlin 2.0+ | Coroutines, Flow, StateFlow |
| **Interface (UI)** | Jetpack Compose (M3) | Material Design 3, Design Adaptativo |
| **Arquitetura** | MVVM + Clean Architecture | Unidirectional Data Flow (UDF) |
| **Banco Local** | Room SQLite (KSP) | Migrations automáticas, DAOs reativos |
| **Nuvem / Sync** | Firebase Cloud Firestore | Sincronização em tempo real |
| **Mapas** | Google Maps SDK + Leaflet | `maps-compose`, `play-services-maps` |
| **Serviço Contínuo** | Android Foreground Service | Notificação contínua persistente |
| **Assinaturas** | RevenueCat SDK (v8+) | Google Play Billing nativo |
| **QR Code** | ZXing Embedded | Geração e leitura nativa |
| **Áudio / Sirene** | MediaPlayer + AudioTrack | Alarme de emergência com canal de alerta |

---

## 4. Estrutura de Arquivos do Projeto

```
app/src/main/
├── AndroidManifest.xml
├── java/com/example/
│   ├── MainActivity.kt                      # Ponto de entrada, navegação e bottom sheets
│   ├── FamilyTrackerApplication.kt          # Classe Application
│   ├── viewmodel/
│   │   └── FamilyViewModel.kt               # Centralizador de estado e regras de negócio
│   ├── data/
│   │   ├── model/
│   │   │   ├── Models.kt                    # Modelos de domínio (Membros, Zonas, Alertas, etc.)
│   │   │   └── FirestoreCalendarEvent.kt    # DTOs para nuvem
│   │   ├── local/
│   │   │   ├── AppDatabase.kt               # Banco Room SQLite
│   │   │   ├── Entities.kt                  # Entidades Room
│   │   │   ├── DAOs.kt                      # Acesso a dados
│   │   │   └── Converters.kt                # Conversores de tipos
│   │   ├── remote/
│   │   │   └── FirestoreSyncService.kt      # Sincronização Firestore em tempo real
│   │   ├── repository/
│   │   │   └── FamilyRepository.kt          # Repositório único com lógica de produção e debug
│   │   └── subscription/
│   │       ├── SubscriptionModels.kt        # Modelos de planos e benefícios
│   │       └── RevenueCatManager.kt         # Gerenciamento de assinaturas e sandbox
│   ├── service/
│   │   ├── LocationForegroundService.kt     # Serviço de segundo plano contínuo
│   │   └── LocationServiceManager.kt        # Controle de ciclo de vida do serviço
│   ├── util/
│   │   ├── CalendarNotificationHelper.kt    # Agendamento de alarmes de compromissos
│   │   ├── SoundAlertManager.kt             # Disparo de sirene de emergência
│   │   ├── HardwareSosDetector.kt           # Detector físico de 3 toques no botão Power
│   │   └── QrCodeGenerator.kt               # Geração nativa de QR Code
│   └── ui/
│       ├── screens/
│       │   ├── MapScreen.kt                 # Mapa, velocímetro e cartões de status
│       │   ├── MembersScreen.kt             # Gestão de membros, papéis e permissões
│       │   ├── CalendarScreen.kt            # Agenda familiar (Hoje, Semana, Todos)
│       │   ├── SafeZonesScreen.kt           # Gestão de perímetros de geofencing
│       │   ├── AlertsScreen.kt              # Histórico de alertas de segurança
│       │   ├── AccountScreen.kt             # Configuração de retenção, ambiente e perfil
│       │   ├── ArchitectureScreen.kt        # Painel de documentação visual
│       │   └── PaywallScreen.kt             # Tela de planos e assinaturas
│       └── components/
│           ├── GoogleMapComponent.kt        # Mapa Google Maps SDK
│           ├── RevenueCatPaywallOfferingsComponent.kt # Ofertas e botões de compra
│           ├── DialogsAndSheets.kt          # Ficha do membro, histórico e emergência
│           ├── AddCalendarEventDialog.kt    # Criação de compromissos com recorrência
│           └── FamilyInviteDialog.kt        # Compartilhamento de convites e QR Code
```

---

## 5. Documentos Auxiliares no Projeto

* **`PRIVACY_POLICY.md`**: Minuta jurídica completa e estruturada da Política de Privacidade (em conformidade com a LGPD e exigências da Google Play Store para aplicativos com localização).
* **`CHECKLIST_PUBLICACAO_GOOGLE_PLAY.md`**: Guia passo a passo desde a solicitação do D-U-N-S gratuito até a aprovação e lançamento da versão de produção na Play Store.
