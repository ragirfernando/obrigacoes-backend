CREATE TABLE empresa (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    razao_social  VARCHAR(150) NOT NULL,
    cnpj          VARCHAR(14)  NOT NULL,
    email         VARCHAR(150) NULL,
    situacao      VARCHAR(10)  NOT NULL DEFAULT 'ATIVO',
    criado_em     DATETIME(6)  NOT NULL,
    atualizado_em DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_empresa_cnpj UNIQUE (cnpj),
    CONSTRAINT ck_empresa_situacao CHECK (situacao IN ('ATIVO', 'INATIVO'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE usuario (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    nome          VARCHAR(120) NOT NULL,
    email         VARCHAR(150) NOT NULL,
    situacao      VARCHAR(10)  NOT NULL DEFAULT 'ATIVO',
    criado_em     DATETIME(6)  NOT NULL,
    atualizado_em DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_usuario_email UNIQUE (email),
    CONSTRAINT ck_usuario_situacao CHECK (situacao IN ('ATIVO', 'INATIVO'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE obrigacao (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    titulo          VARCHAR(150) NOT NULL,
    descricao       TEXT         NULL,
    data_vencimento DATE         NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'PENDENTE',
    empresa_id      BIGINT       NOT NULL,
    responsavel_id  BIGINT       NOT NULL,
    criado_em       DATETIME(6)  NOT NULL,
    atualizado_em   DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_obrigacao_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id),
    CONSTRAINT fk_obrigacao_responsavel FOREIGN KEY (responsavel_id) REFERENCES usuario (id),
    CONSTRAINT ck_obrigacao_status CHECK (status IN ('PENDENTE', 'EM_ANDAMENTO', 'CONCLUIDA'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE anexo (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    obrigacao_id    BIGINT       NOT NULL,
    nome_original   VARCHAR(255) NOT NULL,
    nome_armazenado VARCHAR(255) NOT NULL,
    content_type    VARCHAR(150) NOT NULL,
    tamanho_bytes   BIGINT       NOT NULL,
    criado_em       DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_anexo_nome_armazenado UNIQUE (nome_armazenado),
    CONSTRAINT fk_anexo_obrigacao FOREIGN KEY (obrigacao_id) REFERENCES obrigacao (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
