-- =========================================================
-- V1 - Registro de envio de e-mails (especificação, seção 11.1)
-- Convenções: nomes em snake_case no singular; chaves BIGINT identity;
-- datas em TIMESTAMPTZ; colunas de auditoria leve em toda tabela de negócio.
-- As FKs de criado_por/alterado_por para usuario entram na Fase 1.
-- =========================================================
CREATE TABLE registro_envio_email (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    destinatario  VARCHAR(320)  NOT NULL,
    assunto       VARCHAR(255)  NOT NULL,
    template      VARCHAR(100)  NOT NULL,
    corpo_html    TEXT          NOT NULL,
    situacao      VARCHAR(20)   NOT NULL,
    tentativas    INTEGER       NOT NULL DEFAULT 0,
    erro          TEXT,
    enviado_em    TIMESTAMPTZ,
    criado_por    BIGINT,
    criado_em     TIMESTAMPTZ   NOT NULL,
    alterado_por  BIGINT,
    alterado_em   TIMESTAMPTZ   NOT NULL,
    CONSTRAINT ck_registro_envio_email_situacao
        CHECK (situacao IN ('PENDENTE', 'ENVIADO', 'FALHA'))
);

CREATE INDEX ix_registro_envio_email_situacao ON registro_envio_email (situacao);
CREATE INDEX ix_registro_envio_email_criado_em ON registro_envio_email (criado_em);
