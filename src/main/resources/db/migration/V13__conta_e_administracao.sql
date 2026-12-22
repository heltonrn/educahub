-- =========================================================
-- V13 - Desativação e reativação de contas (especificação 4.3, 4.4 e 12) - Fase 8
-- =========================================================

-- Motivo da desativação vigente: VOLUNTARIA (a própria pessoa; só volta por convite de professor)
-- ou ADMINISTRATIVA (decisão do ADMIN; só o ADMIN reativa).
ALTER TABLE usuario ADD COLUMN desativada_em TIMESTAMPTZ;
ALTER TABLE usuario ADD COLUMN motivo_desativacao VARCHAR(20);
ALTER TABLE usuario ADD CONSTRAINT ck_usuario_motivo_desativacao
    CHECK (motivo_desativacao IS NULL OR motivo_desativacao IN ('VOLUNTARIA', 'ADMINISTRATIVA'));

-- Histórico de desativações e reativações (não é sobrescrito).
CREATE TABLE historico_conta (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id    BIGINT        NOT NULL,
    acao          VARCHAR(15)   NOT NULL,
    motivo        VARCHAR(20)   NOT NULL,
    justificativa VARCHAR(500),
    feita_por     BIGINT        NOT NULL,
    feita_em      TIMESTAMPTZ   NOT NULL,
    CONSTRAINT ck_historico_conta_acao CHECK (acao IN ('DESATIVADA', 'REATIVADA')),
    CONSTRAINT ck_historico_conta_motivo CHECK (motivo IN ('VOLUNTARIA', 'ADMINISTRATIVA', 'CONVITE')),
    CONSTRAINT fk_historico_conta_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT fk_historico_conta_por FOREIGN KEY (feita_por) REFERENCES usuario (id)
);
CREATE INDEX ix_historico_conta_usuario ON historico_conta (usuario_id, feita_em DESC);
