# portal-contador

Portal para contadores acompanharem a legislação tributária (com foco na reforma tributária) e um assistente
de SQL com IA. Uso pessoal, com login de usuário único.

**Pronto nesta versão**

- **Linha do tempo da reforma tributária:** marcos de 2023 a 2077 e um quadro com a situação de cada tributo
  por ano, com links para a EC 132/2023 e a LC 214/2025 no Planalto. O conteúdo está em
  `src/main/resources/reforma/linha-do-tempo.json` e **ainda precisa ser revisado por um contador**.
- **Assistente de SQL:** gera scripts a partir das tabelas e de uma descrição, ou explica um script passo a
  passo. Suporta PostgreSQL, MySQL, SQL Server, Oracle, SQLite e Firebird.
- **Login** com cookie "lembrar de mim" por 30 dias, limite de tentativas e proteção contra CSRF.

**Próximos passos:** coleta diária (DOU, Receita Federal, notas técnicas) com banco PostgreSQL + pgvector,
chat com citação das fontes, comparador de versões e simuladores.

---

## Sumário

1. [Arquitetura](#arquitetura)
2. [Rodar localmente](#rodar-localmente)
3. [Variáveis de ambiente](#variáveis-de-ambiente)
4. [Deploy gratuito no Cloud Run](#deploy-gratuito-no-google-cloud-run)
5. [Custos](#custos)
6. [Testes](#testes)

---

## Arquitetura

```
frontend/   React + TypeScript + Vite + Tailwind (telas)
src/main/java/com/portalcontador/
├── seguranca/  SecurityConfig (login, lembrar de mim), CabecalhoAntiCsrfFilter, LimiteDeLogin
├── llm/        LlmClient (interface), AnthropicLlmClient, LlmConfig
├── sql/        SqlController, SqlAssistenteService (prompts e JSON Schema das respostas)
├── reforma/    LinhaDoTempoController + linha-do-tempo.json
└── web/        ContaController (/api/me, /api/health), SpaConfig, ApiExceptionHandler
```

- **Um container só:** o `npm run build` grava o frontend em `src/main/resources/static`, e o Spring Boot serve
  as telas e a API. Isso cabe no plano gratuito do Cloud Run e evita configurar CORS.
- **Rotas da tela** (`/sql`, `/linha-do-tempo`, `/login`) são encaminhadas para o `index.html` pelo `SpaConfig`.
  Ao criar uma rota nova em `frontend/src/App.tsx`, adicione-a também em `SpaConfig.ROTAS`.
- **Login de usuário único** com usuário e senha em variáveis de ambiente. No Cloud Run a instância é
  desligada quando ninguém usa e a sessão em memória se perde; o cookie `portal-lembrar` (assinado com
  `APP_CHAVE_LEMBRAR`) refaz o login sozinho. Trocar a chave desloga todos os dispositivos.
- **CSRF:** toda chamada que altera algo em `/api` exige o cabeçalho `X-Portal: 1`, que outro site não consegue
  enviar sem CORS (e o app não libera CORS).
- **IA:** a interface `LlmClient` usa o SDK oficial da Anthropic com *structured outputs* (a resposta vem em JSON
  validado por um schema). O modelo é configurável por `LLM_MODEL`. Sem `ANTHROPIC_API_KEY`, as telas funcionam e
  a aba de SQL avisa que a IA está desligada. Nos modelos que aceitam, o pedido vai com o *fallback* do servidor:
  se um filtro de segurança recusar por engano, a Anthropic tenta outro modelo sozinha.

## Rodar localmente

Pré-requisitos: Java 21 ou mais novo, Maven e Node.js 22 ou mais novo.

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

Login local: **admin / admin**. Para ligar a IA localmente, defina a chave antes de subir o backend:

```powershell
$env:ANTHROPIC_API_KEY = "sk-ant-..."; mvn spring-boot:run
```

## Variáveis de ambiente

| Variável | Obrigatória | Descrição |
|---|---|---|
| `APP_USUARIO` | em produção | Usuário de login (local: `admin`) |
| `APP_SENHA` | em produção | Senha de login (local: `admin`). Use uma senha longa. |
| `APP_CHAVE_LEMBRAR` | em produção | Texto aleatório longo que assina o cookie "lembrar de mim" |
| `ANTHROPIC_API_KEY` | não | Liga a IA. Sem ela, a aba de SQL fica desligada. |
| `LLM_MODEL` | não | Padrão `claude-opus-5-5`. Mais baratos: `claude-sonnet-5-5`, `claude-haiku-5-5`. |

## Deploy gratuito no Google Cloud Run

Mesma receita do `chatbot-financeiro`. Os comandos abaixo são para o Git Bash ou o Cloud Shell.

**1. Projeto e APIs** (pode reaproveitar o projeto do chatbot e pular a criação)

```bash
export PROJECT_ID="portal-contador-$RANDOM"
export REGION="us-central1"
gcloud projects create "$PROJECT_ID" && gcloud config set project "$PROJECT_ID"
gcloud billing projects link "$PROJECT_ID" --billing-account="XXXXXX-XXXXXX-XXXXXX"
gcloud services enable run.googleapis.com cloudbuild.googleapis.com artifactregistry.googleapis.com secretmanager.googleapis.com
```

**2. Segredos**

```bash
printf '%s' "SUA_SENHA_LONGA" | gcloud secrets create portal-senha --data-file=-
printf '%s' "$(openssl rand -hex 32)" | gcloud secrets create portal-chave-lembrar --data-file=-
printf '%s' "sk-ant-..." | gcloud secrets create anthropic-api-key --data-file=-
PROJECT_NUMBER="$(gcloud projects describe "$PROJECT_ID" --format='value(projectNumber)')"
gcloud projects add-iam-policy-binding "$PROJECT_ID" --member="serviceAccount:${PROJECT_NUMBER}-compute@developer.gserviceaccount.com" --role="roles/secretmanager.secretAccessor"
```

Se reaproveitar o projeto do chatbot, o segredo `anthropic-api-key` já existe: pule a linha dele.

**3. Variáveis não secretas**

```bash
cp deploy/env.example.yaml deploy/env.yaml
```

Edite `deploy/env.yaml` com o seu `APP_USUARIO`. O arquivo é ignorado pelo Git.

**4. Deploy** (na raiz do repositório; o Cloud Build usa o `Dockerfile`, que compila o frontend e o backend)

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
  --timeout 300 \
  --env-vars-file deploy/env.yaml \
  --set-secrets "APP_SENHA=portal-senha:latest,APP_CHAVE_LEMBRAR=portal-chave-lembrar:latest,ANTHROPIC_API_KEY=anthropic-api-key:latest"
```

- `--allow-unauthenticated`: o navegador acessa sem login do Google. A proteção é o login do próprio portal.
- `--min-instances 0`: nada fica ligado quando ninguém usa. A primeira abertura depois de um tempo leva alguns
  segundos.
- `--timeout 300`: as respostas da IA podem levar mais de um minuto.

O comando mostra a URL do serviço (`https://portal-contador-....run.app`).

## Custos

| Item | Custo para um usuário |
|---|---|
| Cloud Run (`min-instances 0`) | Dentro da cota gratuita |
| Secret Manager (3 segredos) | Dentro da cota gratuita |
| IA (Anthropic) | Por uso. Com `claude-opus-5-5`, alguns centavos de dólar por script gerado; com `claude-haiku-5-5`, bem menos. |

## Testes

```powershell
mvn test
```

Cobrem login, bloqueio por tentativas, cabeçalho anti-CSRF, validação, a aba de SQL (com IA falsa), a linha do
tempo e as rotas da tela. A chamada real à API da Anthropic não é testada automaticamente.
