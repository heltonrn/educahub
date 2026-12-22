-- =========================================================
-- V9 - Simulados: categorias, banco de questões do professor, simulados e tentativas (Fase 4)
-- =========================================================

-- Árvore única de categorias (profundidade ilimitada). Professor cria; só o ADMIN renomeia, move e exclui.
CREATE TABLE categoria (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome          VARCHAR(100)  NOT NULL,
    pai_id        BIGINT,
    criado_por    BIGINT,
    criado_em     TIMESTAMPTZ   NOT NULL,
    alterado_por  BIGINT,
    alterado_em   TIMESTAMPTZ   NOT NULL,
    CONSTRAINT ck_categoria_nome CHECK (length(trim(nome)) > 0),
    CONSTRAINT ck_categoria_pai CHECK (pai_id IS NULL OR pai_id <> id),
    CONSTRAINT fk_categoria_pai FOREIGN KEY (pai_id) REFERENCES categoria (id),
    CONSTRAINT fk_categoria_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT fk_categoria_alterado_por FOREIGN KEY (alterado_por) REFERENCES usuario (id)
);

-- Nome único entre irmãos (sem diferenciar maiúsculas).
CREATE UNIQUE INDEX uk_categoria_nome ON categoria (COALESCE(pai_id, 0), lower(nome));

-- Questão do banco do professor. Só múltipla escolha com uma correta (alternativas na tabela ao lado).
CREATE TABLE questao (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    professor_id    BIGINT         NOT NULL,
    categoria_id    BIGINT         NOT NULL,
    enunciado_html  TEXT           NOT NULL,
    justificativa   VARCHAR(4000),
    dificuldade     VARCHAR(10)    NOT NULL,
    arquivada       BOOLEAN        NOT NULL DEFAULT FALSE,
    criado_por      BIGINT,
    criado_em       TIMESTAMPTZ    NOT NULL,
    alterado_por    BIGINT,
    alterado_em     TIMESTAMPTZ    NOT NULL,
    CONSTRAINT ck_questao_dificuldade CHECK (dificuldade IN ('FACIL', 'MEDIO', 'DIFICIL')),
    CONSTRAINT fk_questao_professor FOREIGN KEY (professor_id) REFERENCES usuario (id),
    CONSTRAINT fk_questao_categoria FOREIGN KEY (categoria_id) REFERENCES categoria (id),
    CONSTRAINT fk_questao_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT fk_questao_alterado_por FOREIGN KEY (alterado_por) REFERENCES usuario (id)
);

CREATE INDEX ix_questao_professor ON questao (professor_id, categoria_id);

CREATE TABLE questao_alternativa (
    questao_id  BIGINT         NOT NULL,
    ordem       INTEGER        NOT NULL,
    texto       VARCHAR(1000)  NOT NULL,
    correta     BOOLEAN        NOT NULL,
    PRIMARY KEY (questao_id, ordem),
    CONSTRAINT fk_alternativa_questao FOREIGN KEY (questao_id) REFERENCES questao (id) ON DELETE CASCADE
);

-- Simulado da turma. MANUAL: questões escolhidas; REGRA: sorteio por categoria/dificuldade a cada tentativa.
CREATE TABLE simulado (
    id                       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    turma_id                 BIGINT         NOT NULL,
    titulo                   VARCHAR(150)   NOT NULL,
    instrucoes               VARCHAR(2000),
    modo                     VARCHAR(10)    NOT NULL,
    max_tentativas           INTEGER,
    embaralhar_questoes      BOOLEAN        NOT NULL DEFAULT FALSE,
    embaralhar_alternativas  BOOLEAN        NOT NULL DEFAULT FALSE,
    encerra_em               TIMESTAMPTZ,
    publicado                BOOLEAN        NOT NULL DEFAULT FALSE,
    publicado_em             TIMESTAMPTZ,
    criado_por               BIGINT,
    criado_em                TIMESTAMPTZ    NOT NULL,
    alterado_por             BIGINT,
    alterado_em              TIMESTAMPTZ    NOT NULL,
    CONSTRAINT ck_simulado_modo CHECK (modo IN ('MANUAL', 'REGRA')),
    CONSTRAINT ck_simulado_tentativas CHECK (max_tentativas IS NULL OR max_tentativas > 0),
    CONSTRAINT fk_simulado_turma FOREIGN KEY (turma_id) REFERENCES turma (id),
    CONSTRAINT fk_simulado_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT fk_simulado_alterado_por FOREIGN KEY (alterado_por) REFERENCES usuario (id)
);

CREATE INDEX ix_simulado_turma ON simulado (turma_id);

CREATE TABLE simulado_questao (
    simulado_id  BIGINT   NOT NULL,
    ordem        INTEGER  NOT NULL,
    questao_id   BIGINT   NOT NULL,
    PRIMARY KEY (simulado_id, ordem),
    CONSTRAINT fk_simq_simulado FOREIGN KEY (simulado_id) REFERENCES simulado (id) ON DELETE CASCADE,
    CONSTRAINT fk_simq_questao FOREIGN KEY (questao_id) REFERENCES questao (id)
);

CREATE INDEX ix_simq_questao ON simulado_questao (questao_id);

CREATE TABLE simulado_regra (
    simulado_id   BIGINT       NOT NULL,
    ordem         INTEGER      NOT NULL,
    categoria_id  BIGINT       NOT NULL,
    dificuldade   VARCHAR(10),
    quantidade    INTEGER      NOT NULL,
    PRIMARY KEY (simulado_id, ordem),
    CONSTRAINT ck_simr_quantidade CHECK (quantidade > 0),
    CONSTRAINT ck_simr_dificuldade CHECK (dificuldade IS NULL OR dificuldade IN ('FACIL', 'MEDIO', 'DIFICIL')),
    CONSTRAINT fk_simr_simulado FOREIGN KEY (simulado_id) REFERENCES simulado (id) ON DELETE CASCADE,
    CONSTRAINT fk_simr_categoria FOREIGN KEY (categoria_id) REFERENCES categoria (id)
);

-- Tentativa do aluno. Guarda a nota final e, em tentativa_questao, a cópia do que foi apresentado.
CREATE TABLE tentativa (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    simulado_id    BIGINT        NOT NULL,
    aluno_id       BIGINT        NOT NULL,
    numero         INTEGER       NOT NULL,
    iniciada_em    TIMESTAMPTZ   NOT NULL,
    finalizada_em  TIMESTAMPTZ,
    total          INTEGER       NOT NULL,
    acertos        INTEGER,
    nota           NUMERIC(3,1),
    criado_por     BIGINT,
    criado_em      TIMESTAMPTZ   NOT NULL,
    alterado_por   BIGINT,
    alterado_em    TIMESTAMPTZ   NOT NULL,
    CONSTRAINT uk_tentativa_numero UNIQUE (simulado_id, aluno_id, numero),
    CONSTRAINT ck_tentativa_nota CHECK (nota IS NULL OR (nota >= 0 AND nota <= 10)),
    CONSTRAINT fk_tentativa_simulado FOREIGN KEY (simulado_id) REFERENCES simulado (id),
    CONSTRAINT fk_tentativa_aluno FOREIGN KEY (aluno_id) REFERENCES usuario (id),
    CONSTRAINT fk_tentativa_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT fk_tentativa_alterado_por FOREIGN KEY (alterado_por) REFERENCES usuario (id)
);

-- No máximo uma tentativa em andamento por aluno e simulado.
CREATE UNIQUE INDEX uk_tentativa_aberta ON tentativa (simulado_id, aluno_id) WHERE finalizada_em IS NULL;

CREATE TABLE tentativa_questao (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tentativa_id    BIGINT         NOT NULL,
    ordem           INTEGER        NOT NULL,
    questao_id      BIGINT,
    categoria       VARCHAR(500)   NOT NULL,
    dificuldade     VARCHAR(10)    NOT NULL,
    enunciado_html  TEXT           NOT NULL,
    justificativa   VARCHAR(4000),
    correta         INTEGER        NOT NULL,
    resposta        INTEGER,
    CONSTRAINT uk_tentq_ordem UNIQUE (tentativa_id, ordem),
    CONSTRAINT fk_tentq_tentativa FOREIGN KEY (tentativa_id) REFERENCES tentativa (id) ON DELETE CASCADE,
    CONSTRAINT fk_tentq_questao FOREIGN KEY (questao_id) REFERENCES questao (id)
);

CREATE INDEX ix_tentq_questao ON tentativa_questao (questao_id);

CREATE TABLE tentativa_alternativa (
    tentativa_questao_id  BIGINT         NOT NULL,
    ordem                 INTEGER        NOT NULL,
    texto                 VARCHAR(1000)  NOT NULL,
    PRIMARY KEY (tentativa_questao_id, ordem),
    CONSTRAINT fk_tenta_questao FOREIGN KEY (tentativa_questao_id) REFERENCES tentativa_questao (id) ON DELETE CASCADE
);
