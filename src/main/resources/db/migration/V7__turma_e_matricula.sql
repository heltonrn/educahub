-- =========================================================
-- V7 - Turmas regulares, link da turma, matrículas (Fase 2)
-- Turma complementar e assistentes entram na Fase 5.
-- =========================================================
CREATE TABLE turma (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tipo           VARCHAR(20)   NOT NULL,
    nome           VARCHAR(150)  NOT NULL,
    disciplina     VARCHAR(150)  NOT NULL,
    codigo         VARCHAR(30),
    descricao      VARCHAR(2000),
    cor            VARCHAR(20)   NOT NULL,
    professor_id   BIGINT        NOT NULL,
    situacao       VARCHAR(20)   NOT NULL,
    encerrada_em   TIMESTAMPTZ,
    encerrada_por  BIGINT,
    criado_por     BIGINT,
    criado_em      TIMESTAMPTZ   NOT NULL,
    alterado_por   BIGINT,
    alterado_em    TIMESTAMPTZ   NOT NULL,
    CONSTRAINT ck_turma_tipo CHECK (tipo IN ('REGULAR')),
    CONSTRAINT ck_turma_situacao CHECK (situacao IN ('ATIVA', 'ENCERRADA')),
    CONSTRAINT ck_turma_cor CHECK (cor IN ('VERDE', 'PETROLEO', 'MOSTARDA', 'AMEIXA')),
    CONSTRAINT fk_turma_professor FOREIGN KEY (professor_id) REFERENCES usuario (id),
    CONSTRAINT fk_turma_encerrada_por FOREIGN KEY (encerrada_por) REFERENCES usuario (id),
    CONSTRAINT fk_turma_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT fk_turma_alterado_por FOREIGN KEY (alterado_por) REFERENCES usuario (id)
);

CREATE INDEX ix_turma_professor ON turma (professor_id);

-- Link compartilhado da turma. O token fica legível (não só o hash) porque o professor precisa
-- copiá-lo de novo a qualquer momento; o risco é baixo: o link só gera solicitação pendente,
-- vence, pode ter limite de usos e pode ser revogado.
CREATE TABLE link_turma (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    turma_id      BIGINT       NOT NULL,
    token         VARCHAR(64)  NOT NULL,
    expira_em     TIMESTAMPTZ  NOT NULL,
    limite_usos   INTEGER,
    usos          INTEGER      NOT NULL DEFAULT 0,
    revogado_em   TIMESTAMPTZ,
    criado_por    BIGINT,
    criado_em     TIMESTAMPTZ  NOT NULL,
    alterado_por  BIGINT,
    alterado_em   TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_link_turma_token UNIQUE (token),
    CONSTRAINT ck_link_turma_limite CHECK (limite_usos IS NULL OR limite_usos > 0),
    CONSTRAINT fk_link_turma_turma FOREIGN KEY (turma_id) REFERENCES turma (id),
    CONSTRAINT fk_link_turma_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT fk_link_turma_alterado_por FOREIGN KEY (alterado_por) REFERENCES usuario (id)
);

-- Um link vigente (não revogado) por turma.
CREATE UNIQUE INDEX uk_link_turma_vigente ON link_turma (turma_id) WHERE revogado_em IS NULL;

-- Matrícula: cada solicitação gera um registro; o histórico nunca é sobrescrito.
-- PENDENTE -> APROVADA | RECUSADA | CANCELADA
-- APROVADA -> CANCELADA (saída voluntária) | DESLIGADA | ENCERRADA (turma encerrada)
CREATE TABLE matricula (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    turma_id        BIGINT        NOT NULL,
    usuario_id      BIGINT        NOT NULL,
    situacao        VARCHAR(20)   NOT NULL,
    origem          VARCHAR(20)   NOT NULL,
    solicitada_em   TIMESTAMPTZ   NOT NULL,
    decidida_em     TIMESTAMPTZ,
    decidida_por    BIGINT,
    motivo_recusa   VARCHAR(500),
    finalizada_em   TIMESTAMPTZ,
    finalizada_por  BIGINT,
    motivo_saida    VARCHAR(30),
    comentario      VARCHAR(1000),
    criado_por      BIGINT,
    criado_em       TIMESTAMPTZ   NOT NULL,
    alterado_por    BIGINT,
    alterado_em     TIMESTAMPTZ   NOT NULL,
    CONSTRAINT ck_matricula_situacao CHECK (situacao IN ('PENDENTE', 'APROVADA', 'RECUSADA', 'CANCELADA', 'DESLIGADA', 'ENCERRADA')),
    CONSTRAINT ck_matricula_origem CHECK (origem IN ('CONVITE', 'LINK')),
    CONSTRAINT ck_matricula_motivo_saida CHECK (motivo_saida IN ('SAIDA_VOLUNTARIA', 'TRANCAMENTO_DESISTENCIA', 'MATRICULA_POR_ENGANO', 'DECISAO_PROFESSOR', 'TURMA_ENCERRADA')),
    CONSTRAINT fk_matricula_turma FOREIGN KEY (turma_id) REFERENCES turma (id),
    CONSTRAINT fk_matricula_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT fk_matricula_decidida_por FOREIGN KEY (decidida_por) REFERENCES usuario (id),
    CONSTRAINT fk_matricula_finalizada_por FOREIGN KEY (finalizada_por) REFERENCES usuario (id),
    CONSTRAINT fk_matricula_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT fk_matricula_alterado_por FOREIGN KEY (alterado_por) REFERENCES usuario (id)
);

-- No máximo uma matrícula em andamento (pendente ou aprovada) por aluno e turma.
CREATE UNIQUE INDEX uk_matricula_em_andamento ON matricula (turma_id, usuario_id)
    WHERE situacao IN ('PENDENTE', 'APROVADA');
CREATE INDEX ix_matricula_usuario ON matricula (usuario_id);
CREATE INDEX ix_matricula_turma_situacao ON matricula (turma_id, situacao);

-- Convites de aluno para turma (convite individual do professor e confirmação de e-mail do link).
ALTER TABLE convite ADD COLUMN turma_id BIGINT;
ALTER TABLE convite ADD COLUMN origem VARCHAR(20);
ALTER TABLE convite ADD CONSTRAINT fk_convite_turma FOREIGN KEY (turma_id) REFERENCES turma (id);
ALTER TABLE convite DROP CONSTRAINT ck_convite_tipo;
ALTER TABLE convite ADD CONSTRAINT ck_convite_tipo CHECK (tipo IN ('ADMIN_INICIAL', 'PROFESSOR', 'ALUNO'));
ALTER TABLE convite ADD CONSTRAINT ck_convite_aluno_turma CHECK ((tipo = 'ALUNO') = (turma_id IS NOT NULL));
ALTER TABLE convite ADD CONSTRAINT ck_convite_origem CHECK (origem IS NULL OR origem IN ('CONVITE', 'LINK'));

DROP INDEX uk_convite_aberto;
CREATE UNIQUE INDEX uk_convite_aberto ON convite (email, tipo, COALESCE(turma_id, 0))
    WHERE usado_em IS NULL AND revogado_em IS NULL;
