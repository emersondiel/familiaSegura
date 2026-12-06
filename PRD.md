# PRD - Familia Segura GPS (Family Tracker & Safety)
**Product Requirements Document (Documento de Requisitos do Produto)**

* **Versão:** 1.3
* **Status:** Aprovado / Em Produção
* **Última Atualização:** Setembro de 2026
* **Plataforma Alvo:** Android (API 24+ / Android 7.0 até Android 15 / 16)
* **Arquitetura Base:** Modern Android (Jetpack Compose, Kotlin Coroutines & Flow, Room SQLite, Google Maps SDK, Cloud Firestore)

---

## 1. Visão Geral e Proposta de Valor

O **Familia Segura GPS** é um aplicativo mobile nativo Android concebido para proporcionar tranquilidade, proteção e conexão contínua para famílias modernas. O app combina:

1. **Rastreamento Geográfico em Tempo Real:** Localização de alta precisão com visualização no Google Maps, satélite e cálculo de velocidade/telemetria.
2. **Geofencing Inteligente (Zonas Seguras):** Monitoramento de áreas vitais (Casa, Escola, Trabalho, Natação) com notificações imediatas de entrada e saída.
3. **Segurança Crítica & Botão SOS:** Canal de socorro instantâneo com envio de coordenadas métricas e disparo de sirene audível mesmo com o aparelho configurado em modo silencioso.
4. **Tutela Parental Responsável:** Proteção inviolável para os papéis de Pai e Mãe e supervisão de crianças com desativação administrativa do Modo Fantasma.
5. **Agenda Familiar Integrada:** Planejamento compartilhado de atividades, transporte escolar e rotinas com repetição ampla e lembretes por push.
6. **Privacidade e Controle de Histórico:** Retenção configurável de trajetos (desde 0 horas / tempo real puro para privacidade máxima até 30 dias de registros no plano Premium).

---

## 2. Personas e Público-Alvo

### Persona 1: Carlos, 42 anos (Pai / Administrador da Família)
* **Necessidade:** Saber se os filhos chegaram bem ao colégio e às aulas extracurriculares sem precisar ligar ou enviar mensagens repetitivas enquanto trabalha.
* **Dor:** Preocupação com o trânsito da cidade e bateria fraca no celular das crianças.
* **Benefício:** Notificações automáticas de geofence, velocímetro ao vivo e alerta de bateria crítica (<20%).

### Persona 2: Mariana, 39 anos (Mãe / Administradora)
* **Necessidade:** Centralizar as caronas, consultas médicas e rotinas de Sofia (9 anos) e Lucas (13 anos) em uma agenda familiar sincronizada.
* **Dor:** Conflitos de horários e esquecimento de compromissos escolares.
* **Benefício:** Agenda sincronizada com associação de locais e avisos prévios de 15, 30 ou 60 minutos.

### Persona 3: Lucas, 13 anos (Filho / Adolescente)
* **Necessidade:** Ter privacidade com os amigos nos finais de semana, mas estar seguro caso ocorra qualquer imprevisto ou emergência.
* **Benefício:** Modo Fantasma temporário (com duração máxima de 6 horas) e botão SOS de um toque para chamar os pais imediatamente.

---

## 3. Objetivos de Negócio e Métricas (KPIs)

* **Retenção D30:** > 65% de famílias ativas após 30 dias de instalação.
* **Conversão Freemium:** > 12% dos grupos familiares convertendo para o plano Premium após o período de teste de 7 dias.
* **Latência de Alerta SOS:** Entrega do aviso sonoro e visual em menos de 2 segundos após o acionamento.
* **Precisão de Geofence:** Taxa de falso-positivo de entrada/saída de zonas inferior a 1%.
* **Eficiência Energética:** Consumo de bateria pelo serviço em segundo plano menor que 3.5% ao dia.

---

## 4. Requisitos Funcionais (FR)

### 4.1 Rastreamento e Mapa Interativo (FR-01)
* **FR-01.1 (Google Maps SDK):** Exibição da posição ao vivo de todos os membros ativos com pinos customizados (iniciais, cor temática do membro e selo de ADM/Criança).
* **FR-01.2 (Camadas de Mapa):** Alternância instantânea entre Mapa de Ruas (Vetor) e Satélite/Híbrido.
* **FR-01.3 (Telemetria):** Exibição em tempo real de nível de bateria (%), indicador de carregamento e velocidade de deslocamento (km/h).
* **FR-01.4 (Serviço de Segundo Plano):** `ForegroundService` com notificação persistente para assegurar atualização ininterrupta sem suspensão pelo sistema operacional.
* **FR-01.5 (Simulação de Cidades):** Seletor de cidades brasileiras (São Paulo, RJ, Curitiba, etc.) para testes eficientes em emuladores na nuvem.

### 4.2 Zonas Seguras e Geofencing (FR-02)
* **FR-02.1 (Criação de Zonas):** Criação e edição de perímetros circulares com raio configurável (100m a 2000m), categorias (Casa, Escola, Trabalho, Lazer) e paleta de cores.
* **FR-02.2 (Disparo de Alertas):** Gatilhos configuráveis por zona: alertar ao entrar, alertar ao sair ou ambos.
* **FR-02.3 (Visualização Gráfica):** Renderização dos círculos no mapa com transparência, borda colorida e centralização ao toque.

### 4.3 Gestão Familiar e Tutela Parental (FR-03)
* **FR-03.1 (Convite Familiar):** Ingresso simplificado via Código Familiar de 8 dígitos (ex: `FAM-7892`), leitura de QR Code nativo ou compartilhamento via WhatsApp/E-mail.
* **FR-03.2 (Hierarquia de Papéis):** Classificação clara entre Administrador, Membro e Criança.
* **FR-03.3 (Tutela Parental Inviolável):** Bloqueio estrito impedindo que privilégios de Administrador de Pai ou Mãe sejam revogados.
* **FR-03.4 (Modo Fantasma Temporário):** Membros podem ocultar a localização por até 6 horas. Administradores (pais) possuem permissão exclusiva para revogar o Modo Fantasma de filhos a qualquer momento.

### 4.4 Alertas Críticos e Emergência SOS (FR-04)
* **FR-04.1 (Botão SOS com Confirmação):** Botão proeminente para disparo de emergência com diálogo de confirmação prevenindo toques acidentais.
* **FR-04.2 (Sirene Audible Override):** Disparo de alarme sonoro com volume máximo para localização imediata do aparelho mesmo em modo Não Perturbe ou Silencioso.
* **FR-04.3 (Envio de Aviso Rápido):** Disparo de avisos contextuais pré-definidos ("Onde você está? Me responda urgente!").

### 4.5 Agenda e Calendário Familiar (FR-05)
* **FR-05.1 (Eventos Compartilhados):** Cadastro de compromissos com data, horário de início, horário de término, local e zona segura associada.
* **FR-05.2 (Recorrência Flexível):** Suporte a eventos pontuais, diários, em dias úteis (Seg a Sex), semanais e mensais.
* **FR-05.3 (Múltiplos Envolvidos):** Atribuição de responsável principal e seleção de múltiplos membros convidados.
* **FR-05.4 (Painéis de Resumo):** Aba "Hoje" (resumo estatístico e status), "Semana" (visão dos 7 dias com contagem) e "Todos" (filtros rápidos por categoria).

### 4.6 Histórico de Trajetos e Privacidade (FR-06)
* **FR-06.1 (Rastro de Linha Polyline):** Ao selecionar um membro no mapa, uma linha contínua do percurso realizado é desenhada com marcadores de paradas.
* **FR-06.2 (Linha do Tempo Detalhada):** Na aba Membros ou ficha de detalhes, exibição cronológica de horários, velocidades e coordenadas.
* **FR-06.3 (Retenção Configurável):** Opções de 0h (apenas tempo real / zero armazenamento), 24h (padrão gratuito) e 7d, 15d ou 30d (plano Premium).

### 4.7 Modelo de Monetização (FR-07)
* **FR-07.1 (Plano Gratuito / Demonstração):** Até 2 membros, 1 zona segura, histórico de 24h e 7 dias de teste completo ilimitado.
* **FR-07.2 (Plano Premium Família):** Membros ilimitados, zonas ilimitadas, 30 dias de histórico, velocímetro analítico e suporte SOS prioritário via RevenueCat.

---

## 5. Requisitos Não Funcionais (NFR)

* **NFR-01 (Compatibilidade):** Suporte a dispositivos Android a partir da API 24 (Nougat) até a API 36+.
* **NFR-02 (Arquitetura Offline-First):** Toda a leitura e persistência local é executada pelo Room SQLite. A aplicação funciona plenamente sem internet, sincronizando via Cloud Firestore quando reconectada.
* **NFR-03 (Segurança e LGPD):** Coordenadas criptografadas em trânsito (TLS 1.3) e purga periódica automática de posições antigas de acordo com a janela de retenção selecionada.
* **NFR-04 (Acessibilidade & Material 3):** Componentes com touch targets mínimos de 48dp, contrastes compatíveis com WCAG 2.1 AA e suporte a Dark Mode / Dynamic Color.

---

## 6. Histórico de Versões

| Versão | Data | Autor | Principais Entregas |
|---|---|---|---|
| 1.0 | 2026-09-29 | AI Studio Team | Lançamento inicial: Mapa GPS, Zonas Seguras, SOS e Membros. |
| 1.1 | 2026-09-29 | AI Studio Team | Recorrência de eventos na agenda, painel resumido dia/semana, tutela parental protegida e controles demo/real. |
| 1.2 | 2026-09-29 | AI Studio Team | Trajetos Polyline no Google Maps, Linha do tempo de histórico na ficha de membros e ajustes de retenção de dados. |
