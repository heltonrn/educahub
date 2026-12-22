-- =========================================================
-- V4 - Convites (primeiro ADMIN e professores)
-- Só o hash SHA-256 do token é gravado; o token puro existe apenas no e-mail.
-- =========================================================
CREATE TABLE convite (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tipo           VARCHAR(20)  NOT NULL,
    email          VARCHAR(320) NOT NULL,
    nome_sugerido  VARCHAR(150),
    token_hash     VARCHAR(64)  NOT NULL,
    expira_em      TIMESTAMPTZ  NOT NULL,
    usado_em       TIMESTAMPTZ,
    revogado_em    TIMESTAMPTZ,
    usuario_id     BIGINT,
    criado_por     BIGINT,
    criado_em      TIMESTAMPTZ  NOT NULL,
    alterado_por   BIGINT,
    alterado_em    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_convite_token_hash UNIQUE (token_hash),
    CONSTRAINT ck_convite_tipo CHECK (tipo IN ('ADMIN_INICIAL', 'PROFESSOR')),
    CONSTRAINT ck_convite_email_minusculo CHECK (email = lower(email)),
    CONSTRAINT fk_convite_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT fk_convite_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT fk_convite_alterado_por FOREIGN KEY (alterado_por) REFERENCES usuario (id)
);

-- No máximo um convite em aberto (não usado e não revogado) por e-mail e tipo.
CREATE UNIQUE INDEX uk_convite_aberto ON convite (email, tipo) WHERE usado_em IS NULL AND revogado_em IS NULL;
CREATE INDEX ix_convite_criado_em ON convite (criado_em);
