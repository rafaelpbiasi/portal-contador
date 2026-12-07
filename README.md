# portal-contador

Portal para contadores acompanharem a legislação tributária (com foco na reforma tributária) e um assistente
de SQL com IA. Uso pessoal, com login de usuário único.

**Pronto nesta versão**

- **Legislação e notícias:** coleta diária dos atos do **Diário Oficial da União** (Ministério da Fazenda, o que
  inclui Receita Federal, PGFN, CARF, CONFAZ e CGSN, mais leis e decretos) e das **notícias da Receita Federal**.
  Busca sem diferenciar acentos, filtros por fonte, tipo e período, e leitura do texto completo com link para a
  fonte oficial.
- **Linha do tempo da reforma tributária:** marcos de 2023 a 2077 e um quadro com a situação de cada tributo
  por ano, com links para a EC 132/2023 e a LC 214/2025 no Planalto. O conteúdo está em
  `src/main/resources/reforma/linha-do-tempo.json` e **ainda precisa ser revisado por um contador**.
- **Assistente de SQL:** gera scripts a partir das tabelas e de uma descrição, ou explica um script passo a
  passo. Suporta PostgreSQL, MySQL, SQL Server, Oracle, SQLite e Firebird.
- **Login** com cookie "lembrar de mim" por 30 dias, limite de tentativas e proteção contra CSRF.

**Próximos passos:** chat com citação das fontes (busca por significado com pgvector), comparador de versões e
simuladores.

---

## Sumário

1. [Arquitetura](#arquitetura)
2. [Fontes de dados](#fontes-de-dados)
3. [Rodar localmente](#rodar-localmente)
4. [Variáveis de ambiente](#variáveis-de-ambiente)
5. [Deploy gratuito no Cloud Run](#deploy-gratuito-no-google-cloud-run)
6. [Custos](#custos)
7. [Testes](#testes)

---

## Arquitetura

```
frontend/   React + TypeScript + Vite + Tailwind (telas)
src/main/java/com/portalcontador/
├── coleta/     ColetaService (orquestra), ColetaController (/api/coleta), ColetaRepository (histórico)
│   ├── dou/    InlabsCliente (login e download), DouXmlParser, DouColetor (filtra órgãos e grava)
│   └── feed/   FeedParser (RSS 1.0/2.0), FeedColetor (grava e baixa o texto da notícia), Baixador
├── documento/  DocumentoRepository (gravação e busca), DocumentoController (/api/documentos)
├── seguranca/  SecurityConfig, LembrarDeMim, CabecalhoAntiCsrfFilter, LimiteDeLogin
├── llm/        LlmClient (interface), AnthropicLlmClient, LlmConfig
├── sql/        SqlController, SqlAssistenteService (prompts e JSON Schema das respostas)
├── reforma/    LinhaDoTempoController + linha-do-tempo.json
├── config/     AppProperties, BancoEmbutidoConfig (Postgres local), ClockConfig
└── web/        ContaController (/api/me, /api/health), SpaConfig, ApiExceptionHandler
src/main/resources/db/migration/   migrações Flyway
```

- **Um container só:** o `npm run build` grava o frontend em `src/main/resources/static`, e o Spring Boot serve
  as telas e a API. Isso cabe no plano gratuito do Cloud Run e evita configurar CORS.
- **Rotas da tela** (`/legislacao`, `/sql`, `/linha-do-tempo`, `/login`) são encaminhadas para o `index.html` pelo
  `SpaConfig`. Ao criar uma rota nova em `frontend/src/App.tsx`, adicione-a também em `SpaConfig.ROTAS`.
- **Banco:** PostgreSQL. Em produção, o plano gratuito do [Neon](https://neon.tech). Localmente e nos testes, um
  Postgres de verdade embutido no processo (biblioteca zonky), sem Docker e sem instalar nada; ele fica fora do
  jar de produção. Se o app for encerrado à força, o Postgres embutido que sobrar é encerrado na próxima subida.
- **Busca:** texto completo do Postgres (`tsvector` em português, índice GIN). O texto é gravado sem acentos e a
  busca também é feita sem acentos, então "tributaria" encontra "tributária". Aceita `"frase exata"`, `OR` e
  `-palavra`.
- **Coleta idempotente:** cada documento tem chave única (fonte + id do ato ou URL da notícia) e cada edição do DOU
  lida fica registrada na tabela `coleta`. Rodar a coleta várias vezes por dia não duplica nada. A edição do dia
  é conferida de novo a cada execução, porque pode sair edição extra.
- **Login de usuário único** com usuário e senha em variáveis de ambiente. No Cloud Run a instância é
  desligada quando ninguém usa e a sessão em memória se perde; o cookie `portal-lembrar` refaz o login sozinho.
  Ele é assinado com `APP_CHAVE_LEMBRAR` e com uma impressão da senha: trocar qualquer uma das duas desloga todos
  os dispositivos.
- **CSRF:** toda chamada que altera algo em `/api` exige o cabeçalho `X-Portal: 1`, que outro site não consegue
  enviar sem CORS (e o app não libera CORS). A exceção é `/api/coleta/agendada`, protegida pelo token próprio.
- **IA:** a interface `LlmClient` usa o SDK oficial da Anthropic com *structured outputs* (a resposta vem em JSON
  validado por um schema). O modelo é configurável por `LLM_MODEL`. Sem `ANTHROPIC_API_KEY`, as telas funcionam e
  a aba de SQL avisa que a IA está desligada.

## Fontes de dados

| Fonte | Como é lida | O que entra |
|---|---|---|
| **Diário Oficial da União** | [INLABS](https://inlabs.in.gov.br), serviço de dados abertos da Imprensa Nacional: um ZIP por dia e seção, com um XML por ato. **Precisa de cadastro gratuito.** | Seção 1 e edições extras (DO1, DO1E) dos órgãos em `app.coleta.orgaos-dou`: Ministério da Fazenda (Receita, PGFN, CARF, CONFAZ, CGSN...), Atos do Poder Legislativo (leis) e Atos do Poder Executivo (decretos). |
| **Notícias da Receita Federal** | RSS "últimas notícias" do gov.br. Para cada notícia nova, a página é baixada para guardar o texto completo. | Todas as notícias do feed. |

As **normas da Receita** (INs, Soluções de Consulta, Atos Declaratórios) entram pelo DOU, onde são publicadas
oficialmente. O site de normas da Receita (normasinternet2) bloqueia acesso automatizado, então não é usado.

Para acompanhar outros órgãos ou feeds, edite `app.coleta.orgaos-dou` e `app.coleta.feeds` em
`src/main/resources/application.yml`. O INLABS guarda só as edições recentes: o botão "Coletar agora" confere os
últimos 3 dias, e `POST /api/coleta/executar?desde=AAAA-MM-DD` volta até 31 dias.

**Cadastro no INLABS:** acesse https://inlabs.in.gov.br, clique em "Cadastre-se", preencha e confirme o e-mail.
Depois defina `INLABS_EMAIL` e `INLABS_SENHA`.

## Rodar localmente

Pré-requisitos: Java 21 ou mais novo, Maven e Node.js 22 ou mais novo. Não precisa instalar banco: o Postgres
embutido guarda os dados em `./data/pg`.

**Opção 1: tudo junto em http://localhost:8080**

```powershell
cd frontend; npm install; npm run build; cd ..
```

```powershell
mvn spring-boot:run
```

**Opção 2: desenvolvendo as telas** (recarrega sozinho a cada alteração, em http://localhost:5173)

```powershell
mvn spring-boot:run
```

Em outro terminal:

```powershell
cd frontend; npm run dev
```

Login local: **admin / admin**. Para ligar a IA e a coleta do DOU localmente, defina as variáveis antes de subir:

```powershell
$env:ANTHROPIC_API_KEY = "sk-ant-..."; $env:INLABS_EMAIL = "voce@exemplo.com"; $env:INLABS_SENHA = "..."; mvn spring-boot:run
```

Para começar com o banco local vazio, pare o app e apague a pasta `data/pg`.

## Variáveis de ambiente

| Variável | Obrigatória | Descrição |
|---|---|---|
| `APP_USUARIO` | em produção | Usuário de login (local: `admin`) |
| `APP_SENHA` | em produção | Senha de login (local: `admin`). Use uma senha longa. |
| `APP_CHAVE_LEMBRAR` | em produção | Texto aleatório longo que assina o cookie "lembrar de mim" |
| `DATABASE_URL` | em produção | JDBC do Neon, ex.: `jdbc:postgresql://ep-xxx.sa-east-1.aws.neon.tech/neondb?sslmode=require` |
| `DATABASE_USERNAME` / `DATABASE_PASSWORD` | em produção | Usuário e senha do Neon |
| `INLABS_EMAIL` / `INLABS_SENHA` | não | Conta do INLABS. Sem elas, a coleta do DOU fica desligada. |
| `COLETA_TOKEN` | para o agendamento | Segredo que o Cloud Scheduler envia em `X-Coleta-Token` |
| `ANTHROPIC_API_KEY` | não | Liga a IA. Sem ela, a aba de SQL fica desligada. |
| `LLM_MODEL` | não | Padrão `claude-opus-5-5`. Mais baratos: `claude-sonnet-5-5`, `claude-haiku-5-5`. |
| `BANCO_EMBUTIDO` | não | Local: `false` para usar outro Postgres (com `DATABASE_URL`) em vez do embutido |

## Deploy gratuito no Google Cloud Run

Mesma receita do `chatbot-financeiro`. Os comandos abaixo são para o Git Bash ou o Cloud Shell.

**1. Banco no Neon:** crie uma conta em https://neon.tech, crie um projeto (região São Paulo, `sa-east-1`, se
houver) e copie host, banco, usuário e senha da *connection string*. As tabelas são criadas sozinhas na primeira
subida (Flyway).

**2. Projeto e APIs** (pode reaproveitar o projeto do chatbot e pular a criação)

```bash
export PROJECT_ID="portal-contador-$RANDOM"
export REGION="us-central1"
gcloud projects create "$PROJECT_ID" && gcloud config set project "$PROJECT_ID"
gcloud billing projects link "$PROJECT_ID" --billing-account="XXXXXX-XXXXXX-XXXXXX"
gcloud services enable run.googleapis.com cloudbuild.googleapis.com artifactregistry.googleapis.com secretmanager.googleapis.com cloudscheduler.googleapis.com
```

**3. Segredos**

```bash
printf '%s' "SUA_SENHA_LONGA" | gcloud secrets create portal-senha --data-file=-
printf '%s' "$(openssl rand -hex 32)" | gcloud secrets create portal-chave-lembrar --data-file=-
printf '%s' "SENHA_DO_NEON" | gcloud secrets create portal-db-senha --data-file=-
printf '%s' "SENHA_DO_INLABS" | gcloud secrets create inlabs-senha --data-file=-
export COLETA_TOKEN="$(openssl rand -hex 32)"
printf '%s' "$COLETA_TOKEN" | gcloud secrets create portal-coleta-token --data-file=-
printf '%s' "sk-ant-..." | gcloud secrets create anthropic-api-key --data-file=-
PROJECT_NUMBER="$(gcloud projects describe "$PROJECT_ID" --format='value(projectNumber)')"
gcloud projects add-iam-policy-binding "$PROJECT_ID" --member="serviceAccount:${PROJECT_NUMBER}-compute@developer.gserviceaccount.com" --role="roles/secretmanager.secretAccessor"
```

Se reaproveitar o projeto do chatbot, o segredo `anthropic-api-key` já existe: pule a linha dele.

**4. Variáveis não secretas**

```bash
cp deploy/env.example.yaml deploy/env.yaml
```

Edite `deploy/env.yaml` com `APP_USUARIO`, `DATABASE_URL`, `DATABASE_USERNAME` e `INLABS_EMAIL`. O arquivo é
ignorado pelo Git.

**5. Deploy** (na raiz do repositório; o Cloud Build usa o `Dockerfile`, que compila o frontend e o backend)

```bash
gcloud run deploy portal-contador \
  --source . \
  --region "$REGION" \
  --allow-unauthenticated \
  --min-instances 0 \
  --max-instances 1 \
  --cpu 1 \
  --memory 512Mi \
  --cpu-boost \
  --timeout 900 \
  --env-vars-file deploy/env.yaml \
  --set-secrets "APP_SENHA=portal-senha:latest,APP_CHAVE_LEMBRAR=portal-chave-lembrar:latest,DATABASE_PASSWORD=portal-db-senha:latest,INLABS_SENHA=inlabs-senha:latest,COLETA_TOKEN=portal-coleta-token:latest,ANTHROPIC_API_KEY=anthropic-api-key:latest"
```

- `--allow-unauthenticated`: o navegador acessa sem login do Google. A proteção é o login do próprio portal.
- `--min-instances 0`: nada fica ligado quando ninguém usa. A primeira abertura depois de um tempo leva alguns
  segundos.
- `--timeout 900`: a coleta de vários dias do DOU e as respostas da IA podem levar alguns minutos.

**6. Coleta diária automática (Cloud Scheduler)**

O Cloud Run não fica ligado, então quem dispara a coleta é o Cloud Scheduler, chamando a rota com o token. Três
horários por dia (o DOU sai de madrugada e pode ter edição extra à tarde):

```bash
URL="$(gcloud run services describe portal-contador --region "$REGION" --format='value(status.url)')"
gcloud scheduler jobs create http portal-coleta \
  --location "$REGION" \
  --schedule "0 7,13,19 * * *" \
  --time-zone "America/Sao_Paulo" \
  --uri "$URL/api/coleta/agendada" \
  --http-method POST \
  --headers "X-Coleta-Token=$COLETA_TOKEN" \
  --attempt-deadline 900s
```

Para testar na hora: `gcloud scheduler jobs run portal-coleta --location "$REGION"`. O resultado aparece em
"Detalhes da coleta", na tela de Legislação.

## Custos

| Item | Custo para um usuário |
|---|---|
| Cloud Run (`min-instances 0`) | Dentro da cota gratuita |
| Cloud Scheduler (1 tarefa) | Gratuito (até 3 tarefas por conta de faturamento) |
| Secret Manager (6 segredos) | Dentro da cota gratuita |
| Neon (plano gratuito, 0,5 GB) | Gratuito. A coleta grava cerca de 50 a 100 atos por dia útil, algo como 60 a 100 MB por ano. |
| IA (Anthropic) | Por uso. Com `claude-opus-5-5`, alguns centavos de dólar por script gerado; com `claude-haiku-5-5`, bem menos. |

## Testes

```powershell
mvn test
```

Os testes sobem um Postgres embutido temporário. Cobrem login (incluindo o cookie "lembrar de mim" depois de
reiniciar), bloqueio por tentativas, cabeçalho anti-CSRF, a aba de SQL (com IA falsa), a linha do tempo, a leitura
dos XMLs do DOU e dos feeds, a coleta completa com fontes falsas (filtro de órgãos, sem duplicar, edição do dia
conferida de novo), a busca (acentos, frase exata, filtros) e as rotas da API. Não são testados automaticamente: a
chamada real à API da Anthropic e o login e download reais no INLABS.
