# Guia de Produção, Nuvem Multiusuário e Monetização — Família Segura GPS

Este guia reúne os passos finais de configuração externa (chaves de nuvem e loja) para publicar e monetizar o **Família Segura GPS** na Google Play Store. Toda a arquitetura de código (identidade única por aparelho, GPS em 2º plano sincronizado na nuvem, cercas virtuais, notificações FCM, R8/ProGuard e fluxo real Google Play Billing via RevenueCat) já está implementada.

---

## 1. Configurar Nuvem Multiusuário (Firebase Auth + Cloud Firestore + FCM)

Para que o celular do Pai/Mãe e os celulares dos Filhos se vejam no mapa em tempo real à distância:

1. Acesse o [Firebase Console](https://console.firebase.google.com/) e crie um projeto (ex: `familia-segura-gps`).
2. Adicione um aplicativo **Android** com o `applicationId` exato configurado em `app/build.gradle.kts` (ou ajuste o `applicationId` para seu domínio próprio, ex: `br.com.suaempresa.familiasegura`).
3. Baixe o arquivo **`google-services.json`** e coloque-o em:
   ```text
   app/google-services.json
   ```
   *(Alternativamente, você também pode preencher `FIREBASE_PROJECT_ID`, `FIREBASE_API_KEY` e `FIREBASE_APPLICATION_ID` no arquivo `.env` na raiz).*
4. No menu **Authentication > Sign-in method**, ative o provedor **Anônimo (Anonymous)** (o app autentica automaticamente cada celular via `FirebaseAuth.getInstance().signInAnonymously()`).
5. No menu **Firestore Database**, crie o banco em modo Produção e publique as regras de segurança do arquivo [`firestore.rules`](./firestore.rules) na aba **Rules**.

---

## 2. Configurar Monetização Real (Google Play Console + RevenueCat)

A progressão comercial do app está calibrada da seguinte forma:
- **Plano Gratuito:** até **2 membros** e **1 Zona Segura** (24h de histórico).
- **Plano Família 3 (`plan_req_3_members`):** até **3 membros**, Zonas ilimitadas e até 30 dias de histórico (`R$ 34,90/mês`).
- **Plano Família 4 (`plan_req_4_members`):** até **4 membros** (`R$ 39,90/mês`).
- **Plano Família Completo (`plan_online_unlimited`):** até **5 membros** (`R$ 59,90/mês`).
- **Add-on Vaga Extra (`extra_member_slot_monthly`):** `+1 membro` por `R$ 10,00/mês` (até o teto de 10 membros).

### Passo a passo no Google Play Console e RevenueCat:
1. No **Google Play Console > Monetizar > Produtos > Assinaturas**, crie as assinaturas com os IDs:
   - `plan_req_3_members` (com oferta de avaliação gratuita de 7 dias se desejar)
   - `plan_req_4_members`
   - `plan_online_unlimited`
   - `extra_member_slot_monthly` (opcional para vagas avulsas)
2. Crie uma conta gratuita no [RevenueCat](https://app.revenuecat.com/), conecte sua conta do Google Play (Service Account JSON) e crie:
   - **Entitlement:** `premium_access` (anexe os 3 planos principais a este entitlement).
   - **Offering padrão (`default`):** adicione os pacotes com identificadores:
     - `rc_req_3m` -> vinculado a `plan_req_3_members`
     - `rc_req_4m` -> vinculado a `plan_req_4_members`
     - `rc_online` -> vinculado a `plan_online_unlimited`
     - `rc_extra_member` -> vinculado a `extra_member_slot_monthly`
3. Copie a **Public Google Play API Key** do RevenueCat (`goog_...`) e adicione no seu arquivo `.env` na raiz do projeto:
   ```properties
   MAPS_API_KEY=AIzaSy...
   REVENUECAT_API_KEY=goog_sua_chave_publica_real_aqui
   ```

---

## 3. Gerar Keystore de Produção e App Bundle (`.aab`)

1. Gere sua chave de assinatura definitiva (guarde em local seguro com backup):
   ```powershell
   keytool -genkey -v -keystore release-keystore.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```
2. Configure as credenciais no arquivo `.env` ou variáveis de ambiente (nunca commite no Git):
   ```properties
   STORE_FILE=../release-keystore.jks
   STORE_PASSWORD=sua_senha_forte
   KEY_ALIAS=upload
   KEY_PASSWORD=sua_senha_forte
   ```
3. Gere o pacote otimizado com R8/ProGuard para enviar à Play Store:
   ```powershell
   .\gradlew.bat bundleRelease
   ```
   O arquivo final estará em `app/build/outputs/bundle/release/app-release.aab`.
