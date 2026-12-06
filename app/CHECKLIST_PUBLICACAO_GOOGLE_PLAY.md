# GUIA DEFINITIVO E CHECKLIST DE PUBLICAÇÃO: GOOGLE PLAY STORE
**Projeto:** Familia Segura GPS  
**Tipo de Conta:** Organização / Empresa (Pessoa Jurídica - CNPJ)  
**E-mail Vinculado:** emersondiel@gmail.com  
**Status Inicial:** Aguardando / Solicitando Número D-U-N-S  

---

## 📌 ÍNDICE DO GUIA

1. [Fase 0: Como Obter o Número D-U-N-S Gratuito para seu CNPJ](#fase-0-como-obter-o-número-d-u-n-s-gratuito-para-seu-cnpj)
2. [Fase 1: O Que Fazer Enquanto Aguarda o D-U-N-S (Sem Ficar Parado)](#fase-1-o-que-fazer-enquanto-aguarda-o-d-u-n-s-sem-ficar-parado)
3. [Fase 2: Criação e Validação da Conta de Desenvolvedor no Play Console](#fase-2-criação-e-validação-da-conta-de-desenvolvedor-no-play-console)
4. [Fase 3: Configuração dos Pagamentos e Assinaturas (Google Merchant + RevenueCat)](#fase-3-configuração-dos-pagamentos-e-assinaturas-google-merchant--revenuecat)
5. [Fase 4: Formulários Obrigatórios de Políticas do Google (Privacidade e GPS)](#fase-4-formulários-obrigatórios-de-políticas-do-google-privacidade-e-gps)
6. [Fase 5: Ficha da Loja e Ativos Gráficos (Screenshots, Ícone, Banner)](#fase-5-ficha-da-loja-e-ativos-gráficos-screenshots-ícone-banner)
7. [Fase 6: Geração do Pacote de Produção (.AAB) e Envio para Revisão](#fase-6-geração-do-pacote-de-produção-aab-e-envio-para-revisão)

---

## FASE 0: COMO OBTER O NÚMERO D-U-N-S GRATUITO PARA SEU CNPJ

O **D-U-N-S (Data Universal Numbering System)** é um identificador empresarial de 9 dígitos mantido pela empresa global **Dun & Bradstreet (D&B)**. O Google exige esse número para validar que seu CNPJ e razão social existem legalmente no Brasil.

> ⚠️ **IMPORTANTE:** Você **NÃO** precisa pagar nada! Há empresas cobrando até R$ 800 por "taxa de urgência", mas a emissão via parceria com o Google é **100% gratuita**.

### Passo a Passo para Obter o D-U-N-S:

- [ ] **Passo 0.1: Verificar se seu CNPJ já possui um D-U-N-S gerado**
  * Muitas empresas abertas há mais de 6 meses já têm um D-U-N-S criado automaticamente pelo banco de dados da Receita Federal.
  * Acesse a ferramenta oficial de busca da D&B para desenvolvedores Google:  
    👉 **Link oficial:** [https://www.dnb.com/duns-number/lookup.html](https://www.dnb.com/duns-number/lookup.html)
  * Selecione o país **Brazil** e digite a Razão Social ou CNPJ.
  * Se o número aparecer, anote os 9 dígitos e pule para a Fase 2!

- [ ] **Passo 0.2: Solicitar o D-U-N-S Gratuito (se não constar no banco)**
  * Se não encontrou, acesse o portal da **CIAL Dun & Bradstreet Brasil** (representante oficial no Brasil):  
    👉 **Link do formulário:** [https://www.cialdnb.com/pt-br/numero-duns/](https://www.cialdnb.com/pt-br/numero-duns/)
  * Ou utilize o formulário específico de desenvolvedores do Google Play:  
    👉 [https://developer.android.com/distribute/console/duns-lookup](https://developer.android.com/distribute/console/duns-lookup)
  * Preencha com os dados **idênticos** aos que constam no seu Cartão CNPJ na Receita Federal:
    * Razão Social Completa (sem abreviar).
    * Nome Fantasia (se houver).
    * CNPJ completo.
    * Endereço registrado na Receita Federal (Rua, Número, Bairro, CEP, Cidade, Estado).
    * Nome completo do sócio/administrador legal.
    * Telefone e e-mail corporativo (`emersondiel@gmail.com`).

- [ ] **Passo 0.3: Enviar Comprovante de Vínculo Empresarial**
  * A equipe da Dun & Bradstreet enviará um e-mail solicitando um documento comprovando que você representa a empresa.
  * Responda ao e-mail anexando:
    * **Cartão CNPJ atualizado** (emitido no site da Receita Federal).
    * **Contrato Social / Certificado MEI (CCMEI)** com seu nome como sócio ou titular.
    * Cópia do documento de identidade (CNH ou RG do titular).

- [ ] **Passo 0.4: Aguardar a Emissão e Propagação para o Google**
  * Prazo de emissão gratuito: **de 2 a 5 dias úteis**.
  * **Atenção:** Assim que você receber o número D-U-N-S por e-mail, **aguarde de 24 a 48 horas** antes de tentar cadastrá-lo no Google Play Console. O banco de dados global do Google leva até 2 dias para sincronizar com a base de dados da Dun & Bradstreet.

---

## FASE 1: O QUE FAZER ENQUANTO AGUARDA O D-U-N-S (SEM FICAR PARADO)

Enquanto o D-U-N-S está sendo processado, adiante as tarefas que levariam tempo depois:

- [ ] **1.1. Publicar a Política de Privacidade em uma URL Pública**
  * O Google **exige** que a URL da política esteja acessível antes mesmo de você enviar o app.
  * O texto completo e jurídico já foi criado na raiz do seu projeto no arquivo **`PRIVACY_POLICY.md`**.
  * **Como hospedar em 5 minutos (100% grátis):**
    1. Acesse o [Google Sites](https://sites.google.com).
    2. Crie uma página em branco com o título: *"Política de Privacidade - Familia Segura GPS"*.
    3. Cole o conteúdo de `PRIVACY_POLICY.md`.
    4. Clique em **Publicar** e configure como **Público na Web**.
    5. Copie o link final (ex.: `https://sites.google.com/view/familiaseguragps-privacidade`).

- [ ] **1.2. Criar a Conta Gratuita no RevenueCat**
  * Acesse [https://www.revenuecat.com](https://www.revenuecat.com) e crie uma conta gratuita com seu e-mail.
  * Crie um projeto chamado **Familia Segura GPS**.
  * Adicione um App do tipo **Android (Google Play)** com o pacote:
    * `com.aistudio.familytracker.mpxvke`

- [ ] **1.3. Gravar o Vídeo de 30 Segundos de Localização (Foreground Service)**
  * O Google exige um vídeo demonstrando por que o app usa localização com a tela apagada.
  * Grave a tela do celular:
    1. Abra o app e aceite a permissão de localização.
    2. Mostre o mapa centralizando na posição.
    3. Arraste a barra superior do Android mostrando a notificação: *"Familia Segura GPS - Monitoramento Ativo"*.
    4. Mostre o acionamento do botão SOS ou de uma cerca virtual.
  * Suba o vídeo no YouTube como **"Não Listado"** (Unlisted).

- [ ] **1.4. Preparar os Ativos Visuais da Loja**
  * **Ícone de Alta Resolução:** PNG de `512 x 512 px` (32 bits, sem transparência no fundo).
  * **Gráfico de Recursos (Banner de Destaque):** PNG ou JPEG de `1024 x 500 px`.
  * **Screenshots do Aplicativo:** Mínimo de 4 capturas de tela do celular (Mapa, Histórico de Trajetos, Zonas Seguras, Central SOS).

---

## FASE 2: CRIAÇÃO E VALIDAÇÃO DA CONTA NO PLAY CONSOLE

Assim que o D-U-N-S for emitido e tiver passado 48 horas:

- [ ] **2.1. Iniciar Cadastro de Conta de Organização**
  * Acesse: [https://play.google.com/console/signup](https://play.google.com/console/signup) com seu e-mail `emersondiel@gmail.com`.
  * Escolha a opção: **"Uma organização ou empresa"** (NÃO escolha pessoal).
- [ ] **2.2. Preencher Dados da Empresa**
  * Digite o Número D-U-N-S.
  * Digite a Razão Social e o endereço **exatamente iguais** aos que constam no D-U-N-S e na Receita Federal.
  * Nome Fantasia (este será o nome público do desenvolvedor exibido na Play Store).
  * Número de telefone para receber SMS de validação.
  * E-mail para contato público de suporte.
  * Site da empresa (se não tiver site próprio, insira o link do Google Sites criado na Fase 1).
- [ ] **2.3. Pagar a Taxa Única de Desenvolvedor**
  * Taxa de **US$ 25** (vitalícia, paga via cartão de crédito internacional).
- [ ] **2.4. Enviar Documento do Responsável**
  * Quando solicitado na verificação de identidade, envie:
    * Foto nítida da CNH ou RG do titular/administrador da empresa.
    * Comprovante de endereço da empresa ou Cartão CNPJ recente.
  * A aprovação do Google costuma levar de 24h a 48h para empresas.

---

## FASE 3: CONFIGURAÇÃO DE PAGAMENTOS E ASSINATURAS

Para poder receber pelas assinaturas do plano Premium na conta jurídica:

- [ ] **3.1. Criar Perfil de Comerciante (Google Merchant)**
  * No Play Console, vá em **Configurações > Perfil para pagamentos**.
  * Cadastre o CNPJ e a conta bancária da empresa no Brasil (para depósitos em BRL).
- [ ] **3.2. Cadastrar as Assinaturas no Play Console**
  * Dentro do app no Play Console, navegue até **Monetizar > Produtos por assinatura**.
  * Crie exatamente os 3 planos configurados no código do app:
    1. **ID da Assinatura:** `plan_req_3_members`
       * Nome: Plano Família 3 (Até 3 membros)
       * Preço: R$ 34,90 / mês
       * Período de teste gratuito (Free Trial): 7 dias
    2. **ID da Assinatura:** `plan_req_4_members`
       * Nome: Plano Família 4 (Até 4 membros)
       * Preço: R$ 39,90 / mês
       * Período de teste gratuito (Free Trial): 7 dias
    3. **ID da Assinatura:** `plan_online_unlimited`
       * Nome: Plano Família Completo (Até 5 membros)
       * Preço: R$ 59,90 / mês
       * Período de teste gratuito (Free Trial): 7 dias
- [ ] **3.3. Conectar RevenueCat ao Google Play**
  * No painel do RevenueCat, acesse as configurações do projeto > **Service Credentials**.
  * Siga as instruções para vincular a conta de serviço do Google Cloud com permissão de cobrança.
  * Copie a Chave de API Pública do RevenueCat (formato `goog_...`).
  * No AI Studio, adicione a chave no painel de Segredos com o nome:  
    `REVENUECAT_API_KEY` = `goog_sua_chave_real_aqui`.

---

## FASE 4: FORMULÁRIOS OBRIGATÓRIOS NO GOOGLE PLAY CONSOLE

No menu **Conteúdo do app** no Play Console:

- [ ] **4.1. Política de Privacidade:** Cole a URL pública criada na Fase 1.
- [ ] **4.2. Acesso a apps:** Selecione *"Todas as funcionalidades estão disponíveis sem restrições de acesso"*.
- [ ] **4.3. Anúncios:** Selecione *"Não, meu app não contém anúncios"*.
- [ ] **4.4. Classificação de Conteúdo (Questionário IARC):**
  * Categoria: Utilitários / Comunicação.
  * Responda "NÃO" para violência, conteúdo sexual, jogos de azar.
  * Responda "SIM" para *"O app permite que os usuários compartilhem a localização física com outras pessoas?"*.
- [ ] **4.5. Público-Alvo e Conteúdo:**
  * Faixa etária pretendida: **18 anos ou mais** (pais e responsáveis legais).
  * O app foi desenvolvido para crianças? Selecione: **Não** *(ferramenta de proteção e controle parental administrada por adultos)*.
- [ ] **4.6. Segurança dos Dados (Data Safety):**
  * Coleta de dados: **Sim**.
  * Criptografia em trânsito: **Sim**.
  * Exclusão de conta disponível: **Sim** (insira o link da política de privacidade).
  * **Localização precisa e aproximada:** Coletados e Compartilhados (entre os membros do grupo familiar privado) para **Funcionalidade do app**.
  * **Informações pessoais (Nome, E-mail, ID):** Coletados para **Funcionalidade do app** e **Gerenciamento de conta**.
  * **Histórico financeiro de compras:** Coletados para gerenciamento de assinaturas.
  * **Bateria do dispositivo:** Coletado para alerta preventivo de bateria fraca.
- [ ] **4.7. Declaração de Permissão de Localização (Foreground Service):**
  * Insira o texto de justificativa técnica e cole o link do vídeo de 30 segundos do YouTube (gravado na Fase 1.3).

---

## FASE 5: FICHA DA LOJA E ATIVOS GRÁFICOS

No menu **Presença na loja > Ficha principal da loja**:

- [ ] **Nome do app:** `Familia Segura GPS`
- [ ] **Breve descrição (máx 80 caracteres):**
  `Localizador familiar em tempo real com botão SOS imediato e zonas seguras.`
- [ ] **Descrição completa:**
  Destaque os benefícios de segurança:
  * Localização ao vivo com mapa interativo de alta precisão.
  * Botão de pânico SOS com disparo de alerta prioritário e sirene remota.
  * Criação de Zonas Seguras (Casa, Escola, Trabalho) com alerta de entrada e saída.
  * Histórico de percursos configurável (modo 0h em tempo real até 30 dias).
  * Modo Fantasma voluntário (até 6h) para momentos de privacidade individual.
  * Notificação automática de bateria baixa de dependentes.
  * 100% privado: dados criptografados e sem venda para anunciantes.
- [ ] **Upload dos Ativos Gráficos:**
  * Ícone (512x512 px PNG).
  * Gráfico de Recursos (1024x500 px PNG/JPEG).
  * Screenshots de Celular (mínimo 4).

---

## FASE 6: GERAÇÃO DO PACOTE (.AAB) E LANÇAMENTO EM PRODUÇÃO

- [ ] **6.1. Gerar o Pacote de Produção (.AAB):**
  * No AI Studio, faça o download do código do projeto via **Export ZIP** ou clone seu repositório GitHub.
  * No Android Studio, selecione no menu: **Build > Generate Signed Bundle / APK**.
  * Escolha **Android App Bundle (.aab)**.
  * Selecione a chave de assinatura de produção (`upload-key.jks`) ou utilize a assinatura gerenciada pelo Google Play (**Play App Signing**).
  * O arquivo `.aab` otimizado será gerado em:
    `app/build/outputs/bundle/release/app-release.aab`.
- [ ] **6.2. Fazer Upload no Play Console:**
  * No menu lateral, acesse **Produção > Versões**.
  * Clique em **Criar nova versão**.
  * Faça o upload do arquivo `.aab`.
  * Nome da versão: `1.0.0 (Lançamento Inicial)`.
  * Notas da versão: `Versão inicial do Familia Segura GPS com rastreamento familiar ao vivo, botão SOS e zonas seguras.`
- [ ] **6.3. Revisar e Enviar para Produção:**
  * Clique em **Revisar versão**.
  * Verifique se todos os itens do painel de controle estão com o ícone verde de concluído.
  * Clique em **Iniciar lançamento para Produção**!
  * O Google iniciará a análise formal do aplicativo. Como a sua conta é de **Organização (CNPJ)**, a revisão é direta para produção (geralmente aprovada entre 1 a 3 dias úteis).

---

### 📞 RESUMO DOS LINKS E FERRAMENTAS OFICIAIS

| Recurso | Finalidade | Link Oficial |
| :--- | :--- | :--- |
| **Busca D-U-N-S** | Consultar se seu CNPJ já possui código | [dnb.com/duns-number/lookup.html](https://www.dnb.com/duns-number/lookup.html) |
| **CIAL D&B Brasil** | Solicitar D-U-N-S gratuito no Brasil | [cialdnb.com/pt-br/numero-duns/](https://www.cialdnb.com/pt-br/numero-duns/) |
| **Google Play Console** | Criar conta PJ e enviar o app | [play.google.com/console](https://play.google.com/console) |
| **Google Sites** | Hospedar a Política de Privacidade grátis | [sites.google.com](https://sites.google.com) |
| **RevenueCat** | Painel de controle das assinaturas | [revenuecat.com](https://www.revenuecat.com) |
| **Receita Federal** | Emitir Cartão CNPJ atualizado | [servicos.receita.fazenda.gov.br](https://servicos.receita.fazenda.gov.br/servicos/cnpjreva/cnpjreva_solicitacao.asp) |
