-- =========================================================
-- V5 - Redefinição de senha e "Lembrar de mim"
-- =========================================================
CREATE TABLE token_redefinicao_senha (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id  BIGINT      NOT NULL,
    token_hash  VARCHAR(64) NOT NULL,
    expira_em   TIMESTAMPTZ NOT NULL,
    usado_em    TIMESTAMPTZ,
    criado_em   TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_token_redefinicao_senha_hash UNIQUE (token_hash),
    CONSTRAINT fk_token_redefinicao_senha_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE CASCADE
);

CREATE INDEX ix_token_redefinicao_senha_usuario ON token_redefinicao_senha (usuario_id);

-- Esquema esperado pelo JdbcTokenRepositoryImpl do Spring Security (nomes fixos).
-- username guarda o e-mail do usuário.
CREATE TABLE persistent_logins (
    series     VARCHAR(64)  PRIMARY KEY,
    username   VARCHAR(320) NOT NULL,
    token      VARCHAR(64)  NOT NULL,
    last_used  TIMESTAMP    NOT NULL
);

CREATE INDEX ix_persistent_logins_username ON persistent_logins (username);
