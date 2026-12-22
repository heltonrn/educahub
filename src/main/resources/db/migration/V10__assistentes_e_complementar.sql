-- =========================================================
-- V10 - Turma complementar, assistentes e bloqueio (Fase 5)
-- =========================================================
ALTER TABLE turma DROP CONSTRAINT ck_turma_tipo;
ALTER TABLE turma ADD CONSTRAINT ck_turma_tipo CHECK (tipo IN ('REGULAR', 'COMPLEMENTAR'));

-- Assistentes da turma. Cada vínculo é uma linha: início e fim (com autor) formam o histórico de papéis.
CREATE TABLE turma_assistente (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    turma_id      BIGINT        NOT NULL,
    usuario_id    BIGINT        NOT NULL,
    inicio_em     TIMESTAMPTZ   NOT NULL,
    inicio_por    BIGINT        NOT NULL,
    fim_em        TIMESTAMPTZ,
    fim_por       BIGINT,
    CONSTRAINT fk_assistente_turma FOREIGN KEY (turma_id) REFERENCES turma (id),
    CONSTRAINT fk_assistente_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT fk_assistente_inicio_por FOREIGN KEY (inicio_por) REFERENCES usuario (id),
    CONSTRAINT fk_assistente_fim_por FOREIGN KEY (fim_por) REFERENCES usuario (id)
);

-- No máximo um vínculo ativo por pessoa e turma.
CREATE UNIQUE INDEX uk_assistente_ativo ON turma_assistente (turma_id, usuario_id) WHERE fim_em IS NULL;
CREATE INDEX ix_assistente_usuario ON turma_assistente (usuario_id) WHERE fim_em IS NULL;

-- Bloqueio de ingresso em turma complementar. Retirar o bloqueio preenche removido_em (histórico).
CREATE TABLE bloqueio_turma (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    turma_id      BIGINT        NOT NULL,
    usuario_id    BIGINT        NOT NULL,
    motivo        VARCHAR(500),
    criado_em     TIMESTAMPTZ   NOT NULL,
    criado_por    BIGINT        NOT NULL,
    removido_em   TIMESTAMPTZ,
    removido_por  BIGINT,
    CONSTRAINT fk_bloqueio_turma FOREIGN KEY (turma_id) REFERENCES turma (id),
    CONSTRAINT fk_bloqueio_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT fk_bloqueio_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT fk_bloqueio_removido_por FOREIGN KEY (removido_por) REFERENCES usuario (id)
);

CREATE UNIQUE INDEX uk_bloqueio_ativo ON bloqueio_turma (turma_id, usuario_id) WHERE removido_em IS NULL;

-- Matrícula: novo motivo de saída quando o aluno é bloqueado na turma complementar.
ALTER TABLE matricula DROP CONSTRAINT ck_matricula_motivo_saida;
ALTER TABLE matricula ADD CONSTRAINT ck_matricula_motivo_saida CHECK (motivo_saida IN ('SAIDA_VOLUNTARIA',
    'TRANCAMENTO_DESISTENCIA', 'MATRICULA_POR_ENGANO', 'DECISAO_PROFESSOR', 'TURMA_ENCERRADA', 'BLOQUEIO'));
