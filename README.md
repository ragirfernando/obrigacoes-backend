# Obrigações: backend (API REST)

[![CI](https://github.com/ragirfernando/obrigacoes-backend/actions/workflows/ci.yml/badge.svg)](https://github.com/ragirfernando/obrigacoes-backend/actions/workflows/ci.yml)
[![CD](https://github.com/ragirfernando/obrigacoes-backend/actions/workflows/cd.yml/badge.svg)](https://github.com/ragirfernando/obrigacoes-backend/actions/workflows/cd.yml)

API REST do desafio técnico **"Sistema de Gerenciamento de Obrigações"**. Um escritório de contabilidade cadastra as
empresas clientes e os usuários responsáveis, cria obrigações para cada empresa, acompanha o andamento
(Pendente → Em andamento → Concluída) e guarda os documentos de cada obrigação.

| Recurso | Link |
|---|---|
| Quadro no Trello | https://trello.com/b/gOpszvDK/desafio-tecnico-gerenciamento-de-obrigacoes |
| Repositório frontend (Flutter) | https://github.com/ragirfernando/obrigacoes-frontend |
| Documentação interativa da API (com a aplicação rodando) | http://localhost:8080/swagger-ui.html |

## Sumário

- [Início rápido](#início-rápido)
- [Requisitos do desafio e onde foram atendidos](#requisitos-do-desafio-e-onde-foram-atendidos)
- [Arquitetura](#arquitetura)
- [Modelo de dados](#modelo-de-dados)
- [Regras de negócio](#regras-de-negócio)
- [API](#api)
- [Tratamento de erros](#tratamento-de-erros)
- [Testes](#testes)
- [Tecnologias utilizadas](#tecnologias-utilizadas)
- [Instruções de execução](#instruções-de-execução)
- [Configuração do ambiente](#configuração-do-ambiente)
- [CI/CD](#cicd-github-actions)
- [Estrutura do projeto](#estrutura-do-projeto)
- [Decisões arquiteturais](#decisões-arquiteturais)
- [Melhorias futuras](#melhorias-futuras)

## Início rápido

Pré-requisito: Docker com Compose.

```bash
git clone https://github.com/ragirfernando/obrigacoes-backend.git
cd obrigacoes-backend
cp .env.example .env
docker compose up -d --build
```

A API sobe em http://localhost:8080 quando o MySQL fica saudável. As migrations rodam sozinhas na inicialização.

Para usar pela interface, suba também o frontend:

```bash
git clone https://github.com/ragirfernando/obrigacoes-frontend.git
cd obrigacoes-frontend
docker compose up -d --build
```

Depois acesse http://localhost:8081.

## Requisitos do desafio e onde foram atendidos

| Requisito | Como foi atendido |
|---|---|
| Java 21, Spring Boot e MySQL | Java 21, Spring Boot 4.2 e MySQL 8.4 (`pom.xml`, `docker-compose.yml`) |
| Flutter | Repositório [obrigacoes-frontend](https://github.com/ragirfernando/obrigacoes-frontend) (Flutter Web) |
| Docker e Docker Compose | `Dockerfile` multi-stage e `docker-compose.yml` com MySQL e API, healthchecks e volumes |
| Migrations executadas na inicialização | Flyway (`src/main/resources/db/migration`), com `ddl-auto: validate`: o Hibernate nunca altera o banco |
| CI/CD | GitHub Actions: `ci.yml` (Checkstyle, build, testes, imagem Docker e smoke test com Compose) e `cd.yml` (publica a imagem no GHCR) |
| Cadastrar, consultar e editar empresas e usuários, com situação Ativo/Inativo | Pacotes `empresa` e `usuario`: CRUD sem exclusão, com `PATCH .../ativar` e `PATCH .../inativar` |
| Inativos não recebem novas atribuições, mas continuam consultáveis | Regra na entidade `Obrigacao` (`exigirEmpresaAtiva`, `exigirResponsavelAtivo`). Inativos aparecem nas consultas e nos filtros |
| Cadastrar, consultar e editar obrigações vinculadas a empresa e responsável | Pacote `obrigacao`: `POST`, `GET`, `PUT` e listagem paginada com filtros |
| Toda obrigação nasce Pendente; fluxo sem retorno; concluída não muda; garantido pelo backend | `StatusObrigacao.podeAvancarPara` e `Obrigacao.alterarStatus`. Qualquer violação retorna 422 |
| Vários anexos por obrigação: upload, consulta e recuperação | Pacote `anexo`: upload multipart, listagem e download com o nome original |
| API REST organizada, com validação e tratamento de exceções | Pacotes por funcionalidade, Bean Validation nos DTOs e `GlobalExceptionHandler` no padrão RFC 7807 |
| Quadro no Trello | Link no topo deste README |
| README com tecnologias, execução, ambiente, estrutura, decisões e melhorias | Este documento e o README do frontend |

Além do pedido: histórico de status com data e hora de cada etapa, exclusão de anexos, paginação e filtros
combináveis nas listagens, Swagger UI, testes de integração contra MySQL real (Testcontainers) e smoke test do
`docker compose` no CI.

## Arquitetura

```mermaid
flowchart LR
    U[Navegador] --> F["Frontend Flutter Web<br/>nginx :8081"]
    F -- "/api (proxy)" --> A["API Spring Boot<br/>:8080"]
    A --> DB[("MySQL 8.4<br/>volume mysql_data")]
    A --> FS[("Arquivos dos anexos<br/>volume uploads")]
```

Dentro da API, cada funcionalidade (`empresa`, `usuario`, `obrigacao`, `anexo`) tem as mesmas camadas:

```mermaid
flowchart TB
    C["Controller + DTOs<br/>(entrada HTTP e Bean Validation)"] --> S["Service<br/>(caso de uso e transação)"]
    S --> E["Entidade<br/>(regras de negócio)"]
    S --> R["Repository<br/>(Spring Data JPA + Specification)"]
    S --> ST["ArmazenamentoArquivos<br/>(disco, trocável por S3)"]
    H["GlobalExceptionHandler"] -. "ProblemDetail (RFC 7807)" .-> C
```

- O **controller** só traduz HTTP. Ele valida a entrada e converte a entidade no DTO de resposta.
- O **service** orquestra o caso de uso dentro de uma transação.
- A **entidade** guarda as regras: fluxo de status, inativos e obrigação concluída imutável. Assim nenhum caminho
  consegue alterar uma obrigação sem passar por elas.
- O **repository** acessa o banco. Os filtros opcionais das listagens são montados com JPA Specification.

## Modelo de dados

```mermaid
erDiagram
    EMPRESA ||--o{ OBRIGACAO : "possui"
    USUARIO ||--o{ OBRIGACAO : "e responsavel por"
    OBRIGACAO ||--o{ ANEXO : "tem"
    OBRIGACAO ||--o{ OBRIGACAO_STATUS_HISTORICO : "registra"

    EMPRESA {
        bigint id PK
        varchar razao_social
        varchar cnpj UK "14 digitos, sem mascara"
        varchar email UK "opcional"
        varchar situacao "ATIVO ou INATIVO"
    }
    USUARIO {
        bigint id PK
        varchar nome
        varchar email UK
        varchar situacao "ATIVO ou INATIVO"
    }
    OBRIGACAO {
        bigint id PK
        varchar titulo
        text descricao
        date data_vencimento
        varchar status "PENDENTE, EM_ANDAMENTO ou CONCLUIDA"
        bigint empresa_id FK
        bigint responsavel_id FK
    }
    ANEXO {
        bigint id PK
        bigint obrigacao_id FK
        varchar nome_original
        varchar nome_armazenado UK "UUID no disco"
        varchar content_type
        bigint tamanho_bytes
    }
    OBRIGACAO_STATUS_HISTORICO {
        bigint id PK
        bigint obrigacao_id FK
        varchar status_anterior "nulo na criacao"
        varchar status_novo
        datetime alterado_em
    }
```

Empresa, usuário e obrigação têm `criado_em` e `atualizado_em`. O anexo tem `criado_em`, e o histórico tem
`alterado_em`. As migrations são `V1__criar_tabelas_iniciais.sql`, `V2__criar_historico_status.sql`,
`V3__indices_ordenacao_criado_em.sql` (índices da ordenação das listagens) e `V4__email_empresa_unico.sql`. Os valores válidos de situação e de
status também são garantidos no banco, por `CHECK`.

## Regras de negócio

Fluxo de status da obrigação:

```mermaid
stateDiagram-v2
    state "Em andamento" as EmAndamento
    state "Concluída" as Concluida
    [*] --> Pendente: cadastro
    Pendente --> EmAndamento: avançar
    EmAndamento --> Concluida: avançar
    Concluida --> [*]
```

| Regra | Onde é garantida | Testes que cobrem |
|---|---|---|
| Toda obrigação nasce Pendente | Construtor de `Obrigacao` | `ObrigacaoTest.obrigacaoNasceComoPendente` |
| O vencimento não pode ser anterior a hoje no cadastro, nem quando é trocado na edição (400, com o erro no campo `dataVencimento`). Uma obrigação vencida pode ser editada mantendo o vencimento dela | `Obrigacao.exigirVencimentoAPartirDe`, chamado pelo construtor e por `atualizar` quando o vencimento muda. "Hoje" vem de um `Clock` no fuso America/Sao_Paulo | `ObrigacaoTest`, `ObrigacaoServiceTest` e, na integração, `vencimentoAnteriorAHojeRetorna400NoCampoNoCadastroENaEdicao` e `obrigacaoVencidaPodeSerEditadaMantendoOVencimento` |
| Só avança um passo por vez, sem pular nem voltar (422) | `StatusObrigacao.podeAvancarPara` e `Obrigacao.alterarStatus` | `ObrigacaoTest`, `StatusObrigacaoTest` e, na integração, `naoPermitePularEtapaDoFluxo` e `naoPermiteRetornarParaEstadoAnterior` |
| Obrigação concluída não muda status, não é editada e não recebe nem perde anexos (422) | `Obrigacao.alterarStatus`, `Obrigacao.atualizar` e `Obrigacao.exigirAnexosEditaveis` | `obrigacaoConcluidaNaoPodeSerAlteradaNemEditada`, `anexoNaoPodeSerEnviadoParaObrigacaoConcluida` e `anexoDeObrigacaoConcluidaNaoPodeSerExcluido` |
| Empresa ou usuário inativo não pode ser vinculado a uma nova obrigação (422) | Construtor de `Obrigacao` | `empresaInativaNaoPodeReceberNovasObrigacoesMasContinuaConsultavel` e `usuarioInativoNaoPodeReceberNovasObrigacoesMasContinuaConsultavel` |
| Na edição, não dá para **trocar** para um inativo, mas um vínculo que ficou inativo depois pode ser mantido, para corrigir obrigações antigas | `Obrigacao.atualizar` (só valida quando o vínculo muda) | `edicaoNaoPodeTrocarParaEmpresaOuUsuarioInativo` e `edicaoMantendoVinculoQueFicouInativoEPermitida` |
| Inativos continuam consultáveis e podem ser reativados | `ativar` e `inativar` em `Empresa` e `Usuario` (sem exclusão) | `reativarEmpresaEUsuarioLiberaNovasObrigacoes` |
| CNPJ único (com ou sem máscara), e-mail de usuário único e e-mail de empresa único quando informado (sem diferenciar maiúsculas), com 409 | Normalização nas entidades, verificação no service e `UNIQUE` no banco (o do e-mail da empresa vem na migration V4 e aceita várias empresas sem e-mail) | `cnpjDuplicadoRetorna409MesmoComMascaraDiferente`, `emailDeUsuarioDuplicadoRetorna409IgnorandoMaiusculas` e `emailDeEmpresaDuplicadoRetorna409NoCadastroENaEdicao` |
| Cada mudança de status fica registrada com data e hora; transição inválida não deixa registro | `ObrigacaoService` grava `HistoricoStatus` na mesma transação | `historicoRegistraACriacaoEACadaAvancoEmOrdem` e `transicaoInvalidaNaoAcrescentaLinhaNoHistorico` |
| Anexo só é acessado pela obrigação dona dele (404 se for de outra) | `AnexoRepository.findByIdAndObrigacaoId` | `anexoNaoPodeSerBaixadoPorOutraObrigacao` e `excluirAnexoInexistenteOuDeOutraObrigacaoRetorna404` |

Os testes citados sem classe são de `FluxoPrincipalIntegrationTest`, que roda contra um MySQL real.

## API

Todos os endpoints estão documentados no Swagger UI (`/swagger-ui.html`).

| Recurso | Endpoints |
|---|---|
| Empresas | `GET /api/empresas`, `POST /api/empresas`, `GET /api/empresas/{id}`, `PUT /api/empresas/{id}`, `PATCH /api/empresas/{id}/ativar`, `PATCH /api/empresas/{id}/inativar` |
| Usuários | `GET /api/usuarios`, `POST /api/usuarios`, `GET /api/usuarios/{id}`, `PUT /api/usuarios/{id}`, `PATCH /api/usuarios/{id}/ativar`, `PATCH /api/usuarios/{id}/inativar` |
| Obrigações | `GET /api/obrigacoes`, `POST /api/obrigacoes`, `GET /api/obrigacoes/{id}`, `PUT /api/obrigacoes/{id}`, `PATCH /api/obrigacoes/{id}/status`, `GET /api/obrigacoes/{id}/historico` |
| Anexos | `POST /api/obrigacoes/{id}/anexos` (multipart, campo `arquivo`), `GET /api/obrigacoes/{id}/anexos`, `GET /api/obrigacoes/{id}/anexos/{anexoId}/download`, `DELETE /api/obrigacoes/{id}/anexos/{anexoId}` |

**Listagens paginadas.** `GET` em empresas, usuários e obrigações aceita `pagina` (padrão `0`) e `tamanho` (padrão
`20`, máximo `100`). A ordem é fixa: data de criação decrescente (mais recentes primeiro), com o `id` como
desempate.

Resposta: `{"conteudo":[...],"pagina":0,"tamanho":20,"totalElementos":37,"totalPaginas":2}`.

**Filtros combináveis**, todos opcionais:
- Texto busca por "contém", sem diferenciar maiúsculas.
- Datas usam `yyyy-MM-dd` e são inclusivas. As de cadastro seguem o fuso America/Sao_Paulo.
- Período invertido retorna 400.

| Listagem | Filtros |
|---|---|
| `GET /api/empresas` | `razaoSocial`, `email`, `cnpj` (com ou sem máscara, inteiro ou parcial), `situacao`, `criadoEmDe`, `criadoEmAte` |
| `GET /api/usuarios` | `nome`, `email`, `situacao`, `criadoEmDe`, `criadoEmAte` |
| `GET /api/obrigacoes` | `titulo`, `descricao`, `status`, `empresaId`, `responsavelId`, `dataVencimentoDe`, `dataVencimentoAte`, `criadoEmDe`, `criadoEmAte` |

### Roteiro de demonstração

Os comandos abaixo percorrem as principais regras com a aplicação rodando pelo Compose. São exemplos em bash, para
Linux, macOS ou WSL. No Windows, o mais simples é fazer as mesmas chamadas pelo Swagger UI (o curl do Git Bash pode
enviar acentos fora de UTF-8).

```bash
API=http://localhost:8080
JSON='Content-Type: application/json'

# Cadastros (o CNPJ pode vir com máscara: é guardado só com dígitos)
curl -s -X POST $API/api/empresas -H "$JSON" \
  -d '{"razaoSocial":"Padaria Pão Quente Ltda","cnpj":"11.222.333/0001-81","email":"contato@paoquente.com.br"}'
curl -s -X POST $API/api/usuarios -H "$JSON" -d '{"nome":"Maria Souza","email":"maria@escritorio.com.br"}'
curl -s -X POST $API/api/obrigacoes -H "$JSON" \
  -d '{"titulo":"Entregar DCTF","descricao":"Declaração mensal","dataVencimento":"2026-12-20","empresaId":1,"responsavelId":1}'
# -> "status":"PENDENTE"

# Fluxo de status
curl -s -X PATCH $API/api/obrigacoes/1/status -H "$JSON" -d '{"status":"CONCLUIDA"}'     # 422: não pode pular etapa
curl -s -X PATCH $API/api/obrigacoes/1/status -H "$JSON" -d '{"status":"EM_ANDAMENTO"}'  # 200
curl -s -X PATCH $API/api/obrigacoes/1/status -H "$JSON" -d '{"status":"PENDENTE"}'      # 422: não pode voltar

# Anexos
echo "relatório de teste" > relatorio.txt
curl -s -F "arquivo=@relatorio.txt;type=text/plain" $API/api/obrigacoes/1/anexos   # 201
curl -s $API/api/obrigacoes/1/anexos                                               # lista
curl -s -OJ $API/api/obrigacoes/1/anexos/1/download                                # baixa com o nome original

# Concluída fica imutável
curl -s -X PATCH $API/api/obrigacoes/1/status -H "$JSON" -d '{"status":"CONCLUIDA"}'     # 200
curl -s -F "arquivo=@relatorio.txt;type=text/plain" $API/api/obrigacoes/1/anexos         # 422
curl -s $API/api/obrigacoes/1/historico                                  # criação e os dois avanços, com data e hora

# Inativos
curl -s -X PATCH $API/api/empresas/1/inativar                            # 200: continua consultável
curl -s -X POST $API/api/obrigacoes -H "$JSON" \
  -d '{"titulo":"GIA","dataVencimento":"2026-12-20","empresaId":1,"responsavelId":1}'  # 422: empresa inativa
```

Os IDs `1` supõem um banco vazio. Para recomeçar do zero, use `docker compose down -v`.

## Tratamento de erros

Todos os erros seguem o padrão RFC 7807 (`ProblemDetail`), com `title`, `detail`, `status`, `instance` e `timestamp`.
Exemplo de erro de validação:

```json
{
  "title": "Requisição inválida",
  "status": 400,
  "detail": "Dados inválidos na requisição.",
  "erros": { "razaoSocial": "A razão social é obrigatória", "cnpj": "CNPJ inválido" },
  "instance": "/api/empresas",
  "timestamp": "2026-12-05T19:05:23.206Z"
}
```

| Status | Quando |
|---|---|
| 400 | Dados inválidos (com o mapa `erros` por campo), JSON malformado, parâmetro com tipo errado, filtro com período invertido, paginação fora do limite ou arquivo vazio |
| 404 | Recurso inexistente, ou anexo que não pertence à obrigação informada |
| 405 / 415 | Método HTTP ou tipo de conteúdo não suportado |
| 409 | CNPJ ou e-mail já cadastrado |
| 413 | Arquivo acima do limite (10 MB por arquivo) |
| 422 | Regra de negócio violada: transição de status inválida, obrigação concluída ou vínculo com inativo |
| 500 | Erro inesperado ou falha no armazenamento. A resposta não expõe detalhes internos, que ficam só no log |

## Testes

273 testes, todos passando, com cobertura de **96,0% das linhas** e **81,1% dos branches** (JaCoCo). A medição é de
06/12/2026, com `./mvnw verify`.

| Camada | O que garante | Classes | Testes |
|---|---|---|---|
| Domínio (unitário, sem Spring) | Regras das entidades e do fluxo de status | `EmpresaTest`, `UsuarioTest`, `ObrigacaoTest`, `StatusObrigacaoTest` | 45 |
| Service (Mockito) | Casos de uso, orquestração e histórico | `*ServiceTest` | 72 |
| Controller (`@WebMvcTest`) | Contrato HTTP: rotas, validação, JSON e códigos de erro | `*ControllerTest` | 82 |
| Infraestrutura compartilhada | Tratamento de erros e armazenamento em disco | `GlobalExceptionHandlerTest`, `ArmazenamentoLocalTest` | 32 |
| Integração (Testcontainers + MySQL 8.4 real) | A API ponta a ponta, as migrations Flyway e o mapeamento JPA | `FluxoPrincipalIntegrationTest` e o teste de contexto | 42 |

```bash
./mvnw verify   # Checkstyle, compilação, testes e relatório de cobertura (Docker precisa estar rodando)
```

O relatório de cobertura fica em `target/site/jacoco/index.html`.

## Tecnologias utilizadas

- Java 21
- Spring Boot 4.2 (Web MVC, Data JPA, Validation, Actuator)
- MySQL 8.4
- Flyway (migrations executadas na inicialização)
- springdoc-openapi (Swagger UI)
- JUnit 5, Mockito e Testcontainers (testes de integração com MySQL real)
- Checkstyle e JaCoCo (estilo e cobertura)
- Docker e Docker Compose
- GitHub Actions (CI/CD) e GitHub Container Registry

## Instruções de execução

### Com Docker Compose (recomendado)

Pré-requisito: Docker com Compose.

```bash
cp .env.example .env          # segredos e portas; o .env não é versionado
docker compose up -d --build
```

- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health

Sem o `.env`, o Compose para e avisa quais segredos faltam: `MYSQL_PASSWORD` e `MYSQL_ROOT_PASSWORD` não têm valor
padrão.

Como funciona:

- **Imagem em dois estágios**:
  - o estágio de build compila o JAR com Maven e JDK;
  - o de runtime leva só o JRE e o JAR, roda com usuário não-root e tem healthcheck em `/actuator/health`.
- **Ordem de inicialização**: o MySQL tem healthcheck e a API só sobe quando ele está saudável. O Flyway aplica as
  migrations no startup.
- **Volumes**: `mysql_data` (dados do banco) e `uploads` (anexos). Os dois sobrevivem a `docker compose down`.

Para parar: `docker compose down`. Para apagar também o banco e os anexos: `docker compose down -v`.

### Local (API fora do container)

Pré-requisitos: JDK 21 e um MySQL acessível. Para subir só o banco: `docker compose up -d mysql`.

```bash
./mvnw spring-boot:run
```

Sem MySQL instalado, execute `TestObrigacoesBackendApplication`, em `src/test`. Ele sobe a aplicação com um MySQL
descartável via Testcontainers.

### Testes e validação

```bash
./mvnw verify
```

## Configuração do ambiente

Copie `.env.example` para `.env`. Esse passo é obrigatório para o Docker Compose. O `.env` fica fora do Git: o
repositório versiona só o `.env.example`, com valores de desenvolvimento. Troque as senhas em qualquer outro ambiente.

| Variável | Padrão | Descrição |
|---|---|---|
| `MYSQL_DATABASE` | `obrigacoes` | Nome do banco (container MySQL) |
| `MYSQL_USER` | `obrigacoes` | Usuário da aplicação |
| `MYSQL_PASSWORD` | _sem padrão (obrigatória)_ | Senha da aplicação |
| `MYSQL_ROOT_PASSWORD` | _sem padrão (obrigatória)_ | Senha root do container |
| `JAVA_OPTS` | `-XX:MaxRAMPercentage=75` | Opções da JVM no container |
| `MYSQL_PORT` / `API_PORT` | `3307` / `8080` | Portas expostas no host (a 3307 evita conflito com um MySQL local) |
| `DB_URL` | `jdbc:mysql://localhost:3306/obrigacoes?...` | JDBC URL (execução local) |
| `DB_USERNAME` / `DB_PASSWORD` | `obrigacoes` / `obrigacoes` | Credenciais (execução local) |
| `UPLOAD_DIR` | `./uploads` (`/app/uploads` no Docker) | Diretório dos anexos |
| `MAX_FILE_SIZE` / `MAX_REQUEST_SIZE` | `10MB` / `20MB` | Limites de upload |
| `SERVER_PORT` | `8080` | Porta da aplicação |

## CI/CD (GitHub Actions)

| Workflow | Quando roda | O que faz |
|---|---|---|
| `ci.yml` | A cada push (exceto na `main`) e a cada pull request | **build-and-test**: JDK 21 e `./mvnw verify` (Checkstyle, compilação, testes com Testcontainers e relatório JaCoCo, publicado como artefato). **docker-build**: constrói a imagem, sobe a stack com `docker compose up --build --wait` a partir de uma pasta limpa e faz smoke test em `/actuator/health` e `/api/empresas` |
| `cd.yml` | A cada push na `main` | Reaproveita o `ci.yml` e, se estiver verde, publica a imagem em `ghcr.io/ragirfernando/obrigacoes-backend` (tags `latest` e `sha`) |

Execuções antigas da mesma branch são canceladas quando chega um push novo. O cache do Maven, inclusive do wrapper,
acelera os builds.

## Estrutura do projeto

```
.
├── .github/workflows/        # ci.yml (build, validação, testes, smoke test) e cd.yml (publicação da imagem)
├── src/main/java/br/com/player/obrigacoes/
│   ├── empresa/              # entidade, controller, service, repository, specs (filtros) e dto/
│   ├── usuario/              # idem
│   ├── obrigacao/            # entidade Obrigacao (regras de status e de inativos), StatusObrigacao,
│   │                         #   HistoricoStatus, controller, service, repository, specs e dto/
│   ├── anexo/                # entidade, controller (upload, listagem, download, exclusão), service e dto/
│   ├── shared/
│   │   ├── domain/           # Situacao (Ativo/Inativo)
│   │   ├── exception/        # exceções de negócio e GlobalExceptionHandler (ProblemDetail)
│   │   ├── persistence/      # critérios reutilizados pelos filtros (JPA Specification)
│   │   ├── storage/          # ArmazenamentoArquivos (abstração) e ArmazenamentoLocal (disco)
│   │   └── web/              # paginação (Paginacao, PaginaResponse)
│   └── ObrigacoesBackendApplication.java
├── src/main/resources/
│   ├── application.yml       # configuração por variáveis de ambiente
│   └── db/migration/         # Flyway: V1 (tabelas iniciais), V2 (histórico) e V3 (índices de ordenação)
├── src/test/java/            # testes por pacote (domínio, service, controller) e FluxoPrincipalIntegrationTest
├── checkstyle.xml
├── Dockerfile                # build multi-stage, usuário não-root, healthcheck
├── docker-compose.yml        # mysql + api
└── pom.xml
```

## Decisões arquiteturais

| Decisão | Motivo |
|---|---|
| Maven Wrapper | O build não depende de Maven instalado na máquina nem no CI |
| Pacotes por funcionalidade (`empresa`, `usuario`, `obrigacao`, `anexo`) e um `shared` | Cada parte do domínio fica coesa e fácil de achar, e pode ser extraída depois |
| Regras de negócio na entidade, não no service nem no front | O fluxo de status, os inativos e a imutabilidade da concluída valem para qualquer caminho que altere uma obrigação. São testáveis sem Spring e sem banco. O front só reflete as regras; quem garante é a API |
| Inativação em vez de exclusão | Preserva o histórico. Empresas e usuários antigos continuam visíveis nas obrigações e nos filtros |
| Schema só pelo Flyway (`ddl-auto: validate`) | O banco evolui por migrations versionadas. Se a entidade divergir da migration, a aplicação nem sobe, e o problema aparece no CI |
| Erros no padrão RFC 7807 com um único `GlobalExceptionHandler` | Todos os erros têm o mesmo formato. O front mostra os erros de validação no próprio campo, usando o mapa `erros` |
| Histórico de status em tabela própria | O status atual fica em `obrigacao` e cada mudança é registrada com data e hora, na mesma transação, então nunca há avanço sem registro. Não há tabela de cadastro de status: são três valores fixos, o enum define o fluxo e o `CHECK` garante os valores no banco |
| Histórico num endpoint separado (`/historico`) | Só o detalhe precisa dele, e a listagem paginada não carrega dados que não usa |
| Migration V2 preenche o histórico das obrigações existentes | A data de criação é exata. As dos avanços são aproximadas (`atualizado_em`), porque antes o momento de cada avanço não era guardado |
| Anexos em disco, atrás da interface `ArmazenamentoArquivos` | É simples para rodar com Docker (volume `uploads`). Para trocar por S3 ou MinIO, basta uma nova implementação, sem mudar o service. No disco o nome é um UUID, o que evita colisão e caminhos maliciosos. O nome original fica no banco e volta no download |
| Exclusão de anexo: registro na transação, arquivo depois do commit | Uma falha ao apagar o arquivo deixa no máximo um arquivo órfão (registrado em log), nunca um registro apontando para um arquivo inexistente |
| Vencimento validado na entidade, com `Clock` injetável | A regra vale no cadastro e na troca de vencimento, mas não ao manter o vencimento na edição nem no avanço de status: uma obrigação atrasada ainda pode ser concluída. O relógio é um bean, então os testes fixam o dia e não quebram conforme o calendário avança. O erro vem como 400 no campo, e o front o mostra embaixo do próprio campo |
| Concluída imutável também nos anexos | Envio e exclusão retornam 422 (`exigirAnexosEditaveis`), antes de qualquer gravação em disco. Consulta e download continuam liberados |
| Na edição, inativo só é bloqueado quando o vínculo muda | Uma obrigação antiga cujo responsável foi inativado ainda pode ter título ou data corrigidos, mas não pode ser atribuída a um inativo |
| Paginação com tamanho máximo de 100 e ordem por data de criação decrescente | O que acabou de ser cadastrado aparece no topo. O `id` desempata registros criados no mesmo instante, então a ordem é estável entre páginas. Os índices `(criado_em, id)` da V3 evitam ordenar a tabela inteira. Não há como pedir tudo de uma vez, e o front usa busca sob demanda nos campos de seleção |
| Filtros opcionais com JPA Specification | Só entram na consulta os filtros informados, em qualquer combinação, sem um método de repositório por combinação |
| Testes de integração com Testcontainers (MySQL real) | Validam as migrations e o SQL de verdade, sem um banco em memória com dialeto diferente |
| CI com smoke test do `docker compose` | Garante que o passo a passo deste README funciona em uma pasta limpa, não só que o código compila |

## Melhorias futuras

- Autenticação e autorização (JWT com Spring Security), com perfis de acesso.
- Auditoria completa (quem alterou o quê). O histórico de status já guarda quando; falta o autor, que depende de
  autenticação.
- Armazenamento de anexos em S3/MinIO, com antivírus e limite de tipos de arquivo.
- Ordenação configurável e filtros adicionais nas listagens.
- Notificações de obrigações próximas do vencimento ou vencidas.
- Observabilidade: métricas (Micrometer/Prometheus) e logs estruturados.
