-- Histórico de status da obrigação: uma linha na criação (status_anterior nulo) e uma a cada avanço no fluxo.
CREATE TABLE obrigacao_status_historico (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    obrigacao_id    BIGINT      NOT NULL,
    status_anterior VARCHAR(20) NULL,
    status_novo     VARCHAR(20) NOT NULL,
    alterado_em     DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_historico_obrigacao FOREIGN KEY (obrigacao_id) REFERENCES obrigacao (id),
    CONSTRAINT ck_historico_status_anterior
        CHECK (status_anterior IN ('PENDENTE', 'EM_ANDAMENTO', 'CONCLUIDA')),
    CONSTRAINT ck_historico_status_novo
        CHECK (status_novo IN ('PENDENTE', 'EM_ANDAMENTO', 'CONCLUIDA')),
    INDEX idx_historico_obrigacao (obrigacao_id, alterado_em)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Obrigações que já existiam: reconstrói o caminho até o status atual. A data da criação é exata; as dos avanços
-- são aproximadas (usam atualizado_em), pois antes desta tabela o momento de cada avanço não era guardado.
INSERT INTO obrigacao_status_historico (obrigacao_id, status_anterior, status_novo, alterado_em)
SELECT id, NULL, 'PENDENTE', criado_em FROM obrigacao;

INSERT INTO obrigacao_status_historico (obrigacao_id, status_anterior, status_novo, alterado_em)
SELECT id, 'PENDENTE', 'EM_ANDAMENTO', atualizado_em FROM obrigacao WHERE status IN ('EM_ANDAMENTO', 'CONCLUIDA');

INSERT INTO obrigacao_status_historico (obrigacao_id, status_anterior, status_novo, alterado_em)
SELECT id, 'EM_ANDAMENTO', 'CONCLUIDA', atualizado_em FROM obrigacao WHERE status = 'CONCLUIDA';
