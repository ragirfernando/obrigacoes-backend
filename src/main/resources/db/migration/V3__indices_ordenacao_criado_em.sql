-- As listagens são ordenadas por data de criação decrescente, com o id como desempate.
-- Estes índices permitem ao MySQL ler a página direto na ordem certa, sem ordenar a tabela inteira,
-- e também atendem os filtros por período de cadastro (criadoEmDe / criadoEmAte).
CREATE INDEX idx_empresa_criado_em ON empresa (criado_em, id);
CREATE INDEX idx_usuario_criado_em ON usuario (criado_em, id);
CREATE INDEX idx_obrigacao_criado_em ON obrigacao (criado_em, id);
