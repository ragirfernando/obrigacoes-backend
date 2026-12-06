-- O e-mail da empresa é opcional, mas quando informado não pode se repetir. No MySQL, UNIQUE aceita vários NULL,
-- então empresas sem e-mail continuam permitidas. O service já verifica antes de salvar; a constraint protege contra
-- duas requisições simultâneas.
ALTER TABLE empresa ADD CONSTRAINT uk_empresa_email UNIQUE (email);
