# obrigacoes-backend

[![CI](https://github.com/ragirfernando/obrigacoes-backend/actions/workflows/ci.yml/badge.svg)](https://github.com/ragirfernando/obrigacoes-backend/actions/workflows/ci.yml)
[![CD](https://github.com/ragirfernando/obrigacoes-backend/actions/workflows/cd.yml/badge.svg)](https://github.com/ragirfernando/obrigacoes-backend/actions/workflows/cd.yml)

API REST para gerenciamento de obrigações de empresas clientes de um escritório de contabilidade: cadastro de
empresas e usuários responsáveis, acompanhamento do andamento das obrigações e gestão dos documentos anexados.

> Projeto do desafio técnico "Sistema de Gerenciamento de Obrigações".

| Recurso | Link |
|---|---|
| Quadro no Trello | _a preencher (link público)_ |
| Repositório frontend (Flutter) | _a preencher_ |

## Status

Setup inicial concluído: projeto Spring Boot, Docker/Compose, Flyway, CI/CD e qualidade de código configurados.
As funcionalidades de domínio (empresas, usuários, obrigações e anexos) são implementadas nas próximas etapas, conforme o quadro do Trello.

## Tecnologias utilizadas

- Java 21
- Spring Boot 4.2 (Web MVC, Data JPA, Validation, Actuator)
- MySQL 8.4
- Flyway (migrations executadas automaticamente na inicialização)
- springdoc-openapi (Swagger UI)
- JUnit 5 + Testcontainers (testes de integração com MySQL real)
- Checkstyle e JaCoCo (estilo e cobertura)
- Docker e Docker Compose
- GitHub Actions (CI/CD)

## Instruções de execução

### Com Docker Compose (recomendado)

Pré-requisito: Docker com Compose. Em uma pasta limpa (recém-clonada), dois comandos:

```bash
cp .env.example .env          # segredos e portas; o .env não é versionado
docker compose up -d --build
```

- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health

Sem o `.env`, o Compose para e avisa quais segredos faltam (`MYSQL_PASSWORD` e `MYSQL_ROOT_PASSWORD` não têm valor padrão).

Como funciona:

- **Imagem em dois estágios**: o estágio de build compila o JAR com Maven/JDK; o de runtime só leva o JRE e o JAR,
  roda com usuário não-root e tem healthcheck em `/actuator/health`.
- **Ordem de inicialização**: o MySQL tem healthcheck (`mysqladmin ping` via TCP) e a API só sobe quando ele está
  saudável; o Flyway aplica as migrations no startup.
- **Volumes**: `mysql_data` (dados do banco) e `uploads` (anexos). Sobrevivem a `docker compose down`.

Para parar: `docker compose down` (adicione `-v` para apagar também os volumes de banco e uploads).

### Local (sem containers para a API)

Pré-requisitos: JDK 21 e um MySQL acessível (pode subir só o banco com `docker compose up -d mysql`).

```bash
./mvnw spring-boot:run
```

Alternativa sem MySQL instalado: execute `TestObrigacoesBackendApplication` (em `src/test`), que sobe a
aplicação com um MySQL descartável via Testcontainers.

### Testes e validação

```bash
./mvnw verify
```

Executa Checkstyle, compilação, testes (Testcontainers exige Docker em execução) e gera o relatório de cobertura
em `target/site/jacoco/index.html`.

## Configuração do ambiente

Copie `.env.example` para `.env` (obrigatório para o Docker Compose). O `.env` fica fora do Git: o repositório
versiona só o `.env.example`, com valores de desenvolvimento. Troque as senhas em qualquer outro ambiente.

| Variável | Default | Descrição |
|---|---|---|
| `MYSQL_DATABASE` | `obrigacoes` | Nome do banco (container MySQL) |
| `MYSQL_USER` | `obrigacoes` | Usuário da aplicação |
| `MYSQL_PASSWORD` | _sem padrão (obrigatória)_ | Senha da aplicação |
| `MYSQL_ROOT_PASSWORD` | _sem padrão (obrigatória)_ | Senha root do container |
| `JAVA_OPTS` | `-XX:MaxRAMPercentage=75` | Opções da JVM no container |
| `MYSQL_PORT` / `API_PORT` | `3307` / `8080` | Portas expostas no host (3307 evita conflito com um MySQL local) |
| `DB_URL` | `jdbc:mysql://localhost:3306/obrigacoes?...` | JDBC URL (execução local) |
| `DB_USERNAME` / `DB_PASSWORD` | `obrigacoes` / `obrigacoes` | Credenciais (execução local) |
| `UPLOAD_DIR` | `./uploads` (`/app/uploads` no Docker) | Diretório dos anexos |
| `MAX_FILE_SIZE` / `MAX_REQUEST_SIZE` | `10MB` / `20MB` | Limites de upload |
| `SERVER_PORT` | `8080` | Porta da aplicação |

## CI/CD (GitHub Actions)

| Workflow | Quando roda | O que faz |
|---|---|---|
| `ci.yml` | a cada push (exceto `main`) e a cada pull request | **build-and-test**: JDK 21, `./mvnw verify` (Checkstyle, compilação, testes com Testcontainers e relatório JaCoCo, publicado como artefato). **docker-build**: constrói a imagem e sobe a stack com `docker compose up --build --wait` a partir de uma pasta limpa, com smoke test em `/actuator/health` e `/api/empresas` |
| `cd.yml` | a cada push na `main` | reaproveita o `ci.yml` e, se estiver verde, publica a imagem em `ghcr.io/ragirfernando/obrigacoes-backend` (tags `latest` e `sha`) |

Execuções antigas da mesma branch são canceladas quando chega um push novo, e o cache do Maven (inclusive do wrapper)
acelera os builds.

## Estrutura do projeto

```
.
├── .github/workflows/        # ci.yml (build/validação/testes) e cd.yml (publicação da imagem)
├── src/main/java/br/com/player/obrigacoes/
│   └── ObrigacoesBackendApplication.java
├── src/main/resources/
│   ├── application.yml       # configuração via variáveis de ambiente
│   └── db/migration/         # migrations Flyway (V1__..., V2__...)
├── src/test/java/            # testes (Testcontainers)
├── checkstyle.xml
├── Dockerfile                # build multi-stage, usuário não-root
├── docker-compose.yml        # mysql + api
└── pom.xml
```

Organização planejada do código: pacotes por funcionalidade (`empresa`, `usuario`, `obrigacao`, `anexo`), cada um com
`controller`, `service`, `repository`, `dto` e `mapper`, mais um pacote `shared` (tratamento global de exceções e
configurações).

## Decisões arquiteturais

- **Maven Wrapper**: o build não depende de Maven instalado na máquina nem no CI.
- **Pacotes por funcionalidade**: mantém cada parte do domínio coesa e facilita evoluir ou extrair módulos.
- **Schema somente via Flyway**: `ddl-auto: validate`; o Hibernate nunca altera o banco, e qualquer divergência entre
  entidade e migration falha na inicialização.
- **Regras de negócio no backend**: o fluxo de status da obrigação (Pendente → Em andamento → Concluída, sem retorno e
  sem alteração após concluída) e a restrição de registros inativos serão garantidos na camada de domínio/serviço, não
  apenas no cliente.
- **Inativação em vez de exclusão**: empresas e usuários são marcados como inativos, preservando o histórico.
- **Erros no padrão RFC 7807** (`ProblemDetail`), habilitado no Spring MVC.
- **Anexos**: arquivos em disco (volume Docker) e metadados no MySQL, atrás de uma abstração de storage para permitir
  trocar por S3/MinIO.
- **Exclusão de anexos** (`DELETE /api/obrigacoes/{obrigacaoId}/anexos/{anexoId}`, responde 204): o registro é
  removido na transação e o arquivo só depois do commit, então uma falha ao apagar o arquivo deixa no máximo um
  arquivo órfão (registrada em log), nunca um registro apontando para um arquivo inexistente. Anexo inexistente ou de
  outra obrigação retorna 404.
- **Histórico de status** (`GET /api/obrigacoes/{id}/historico`, 404 se a obrigação não existir): a tabela
  `obrigacao_status_historico` guarda uma linha na criação (`statusAnterior` nulo) e uma a cada avanço, com data e
  hora, em ordem cronológica. A linha é gravada na mesma transação da mudança de status, então nunca há avanço sem
  registro, e uma transição inválida não deixa linha. É um endpoint separado para não pesar a listagem paginada.
  O enum `StatusObrigacao` continua sendo a regra do fluxo (por isso não há tabela de cadastro de status: são três
  valores fixos e o `CHECK` das colunas já os garante). A migration `V2` preenche o histórico das obrigações já
  existentes: a data da criação é exata e as dos avanços são aproximadas (`atualizado_em`), pois antes disso o
  momento de cada avanço não era guardado.
- **Obrigação concluída é imutável também nos anexos**: tanto o envio (`POST`) quanto a exclusão (`DELETE`) retornam
  422. A regra fica na entidade `Obrigacao` (`exigirAnexosEditaveis`) e vale antes de qualquer gravação em disco.
  Consulta e download continuam disponíveis.
- **Testes com Testcontainers**: rodam contra um MySQL real, validando também as migrations.
- **Listagens paginadas**: `GET /api/empresas`, `/api/usuarios` e `/api/obrigacoes` aceitam `pagina` (padrão `0`) e
  `tamanho` (padrão `20`, máximo `100`), além dos filtros `situacao`/`status`, com ordem fixa por `id` crescente.
  Valores fora do limite retornam 400. Exemplo: `GET /api/usuarios?pagina=0&tamanho=2` →
  `{"conteudo":[...],"pagina":0,"tamanho":2,"totalElementos":37,"totalPaginas":19}`.
- **Filtros combináveis nas listagens** (JPA Specification): todos são opcionais, podem ser enviados juntos, só
  alguns ou nenhum, e só entram na consulta quando informados. Campos de texto buscam por "contém", sem diferenciar
  maiúsculas de minúsculas. Datas usam `yyyy-MM-dd`, são inclusivas e as de cadastro seguem o fuso America/Sao_Paulo.
  Período invertido (data inicial depois da final) retorna 400.
  - `GET /api/usuarios`: `nome`, `email`, `situacao`, `criadoEmDe`, `criadoEmAte`.
  - `GET /api/empresas`: `razaoSocial`, `email`, `cnpj` (com ou sem máscara, inteiro ou parcial), `situacao`,
    `criadoEmDe`, `criadoEmAte`.
  - `GET /api/obrigacoes`: `titulo`, `descricao`, `dataVencimentoDe`, `dataVencimentoAte`, `status`, `empresaId`,
    `responsavelId`, `criadoEmDe`, `criadoEmAte`.

  Exemplo: `GET /api/obrigacoes?titulo=dctf&status=PENDENTE&empresaId=1&dataVencimentoAte=2026-12-31&pagina=0`.
- **CI/CD**: CI valida estilo, compila, testa e confere o build da imagem; na `main`, o CD publica a imagem no GHCR.

## Melhorias futuras

- Autenticação e autorização (JWT com Spring Security).
- Armazenamento de anexos em S3/MinIO.
- Ordenação configurável e filtros adicionais nas listagens.
- Notificações de vencimento de obrigações.
- Auditoria completa (quem alterou o quê): o histórico de status já guarda quando, falta o autor, que depende de
  autenticação.
- Observabilidade (métricas e logs estruturados).
