# obrigacoes-backend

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

Pré-requisito: Docker com Compose.

```bash
docker compose up -d --build
```

- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health

A API só inicia depois que o MySQL estiver saudável, e o Flyway aplica as migrations no startup.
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

Copie `.env.example` para `.env` se quiser alterar algum valor (todos têm default).

| Variável | Default | Descrição |
|---|---|---|
| `MYSQL_DATABASE` | `obrigacoes` | Nome do banco (container MySQL) |
| `MYSQL_USER` / `MYSQL_PASSWORD` | `obrigacoes` / `obrigacoes` | Credenciais da aplicação |
| `MYSQL_ROOT_PASSWORD` | `root` | Senha root do container |
| `MYSQL_PORT` / `API_PORT` | `3307` / `8080` | Portas expostas no host (3307 evita conflito com um MySQL local) |
| `DB_URL` | `jdbc:mysql://localhost:3306/obrigacoes?...` | JDBC URL (execução local) |
| `DB_USERNAME` / `DB_PASSWORD` | `obrigacoes` / `obrigacoes` | Credenciais (execução local) |
| `UPLOAD_DIR` | `./uploads` (`/app/uploads` no Docker) | Diretório dos anexos |
| `MAX_FILE_SIZE` / `MAX_REQUEST_SIZE` | `10MB` / `20MB` | Limites de upload |
| `SERVER_PORT` | `8080` | Porta da aplicação |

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
- **Testes com Testcontainers**: rodam contra um MySQL real, validando também as migrations.
- **CI/CD**: CI valida estilo, compila, testa e confere o build da imagem; na `main`, o CD publica a imagem no GHCR.

## Melhorias futuras

- Autenticação e autorização (JWT com Spring Security).
- Armazenamento de anexos em S3/MinIO.
- Paginação, filtros e ordenação nas listagens.
- Notificações de vencimento de obrigações.
- Auditoria (quem alterou o quê e quando) e histórico de status.
- Observabilidade (métricas e logs estruturados).
