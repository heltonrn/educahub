-- =========================================================
-- V12 - Fórum, comunicados, denúncias e notificações (Fase 7)
-- =========================================================

-- Publicação da linha do tempo da turma: discussão (todos) ou comunicado (só a equipe; sem comentários).
-- Exclusão é lógica (excluida_em): some do fórum, mas fica para auditoria.
CREATE TABLE publicacao (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    turma_id      BIGINT         NOT NULL,
    tipo          VARCHAR(15)    NOT NULL,
    titulo        VARCHAR(150)   NOT NULL,
    texto         VARCHAR(10000) NOT NULL,
    autor_id      BIGINT         NOT NULL,
    fixada        BOOLEAN        NOT NULL DEFAULT FALSE,
    editada_em    TIMESTAMPTZ,
    editada_por   BIGINT,
    excluida_em   TIMESTAMPTZ,
    excluida_por  BIGINT,
    criado_por    BIGINT,
    criado_em     TIMESTAMPTZ    NOT NULL,
    alterado_por  BIGINT,
    alterado_em   TIMESTAMPTZ    NOT NULL,
    CONSTRAINT ck_publicacao_tipo CHECK (tipo IN ('DISCUSSAO', 'COMUNICADO')),
    CONSTRAINT fk_publicacao_turma FOREIGN KEY (turma_id) REFERENCES turma (id),
    CONSTRAINT fk_publicacao_autor FOREIGN KEY (autor_id) REFERENCES usuario (id),
    CONSTRAINT fk_publicacao_editada_por FOREIGN KEY (editada_por) REFERENCES usuario (id),
    CONSTRAINT fk_publicacao_excluida_por FOREIGN KEY (excluida_por) REFERENCES usuario (id)
);
CREATE INDEX ix_publicacao_turma ON publicacao (turma_id, criado_em DESC) WHERE excluida_em IS NULL;

-- Comentários e respostas (árvore por pai_id; pai nulo = comentário direto na publicação).
CREATE TABLE comentario (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    publicacao_id  BIGINT         NOT NULL,
    pai_id         BIGINT,
    texto          VARCHAR(4000)  NOT NULL,
    autor_id       BIGINT         NOT NULL,
    editada_em     TIMESTAMPTZ,
    editada_por    BIGINT,
    excluida_em    TIMESTAMPTZ,
    excluida_por   BIGINT,
    criado_por     BIGINT,
    criado_em      TIMESTAMPTZ    NOT NULL,
    alterado_por   BIGINT,
    alterado_em    TIMESTAMPTZ    NOT NULL,
    CONSTRAINT fk_comentario_publicacao FOREIGN KEY (publicacao_id) REFERENCES publicacao (id),
    CONSTRAINT fk_comentario_pai FOREIGN KEY (pai_id) REFERENCES comentario (id),
    CONSTRAINT fk_comentario_autor FOREIGN KEY (autor_id) REFERENCES usuario (id),
    CONSTRAINT fk_comentario_editada_por FOREIGN KEY (editada_por) REFERENCES usuario (id),
    CONSTRAINT fk_comentario_excluida_por FOREIGN KEY (excluida_por) REFERENCES usuario (id)
);
CREATE INDEX ix_comentario_publicacao ON comentario (publicacao_id, criado_em);

-- Versões anteriores de publicações e comentários editados (auditoria; não aparece aos participantes).
CREATE TABLE versao_conteudo (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    alvo_tipo     VARCHAR(15)    NOT NULL,
    alvo_id       BIGINT         NOT NULL,
    titulo        VARCHAR(150),
    texto         VARCHAR(10000) NOT NULL,
    substituida_em TIMESTAMPTZ   NOT NULL,
    substituida_por BIGINT       NOT NULL,
    CONSTRAINT ck_versao_alvo CHECK (alvo_tipo IN ('PUBLICACAO', 'COMENTARIO')),
    CONSTRAINT fk_versao_por FOREIGN KEY (substituida_por) REFERENCES usuario (id)
);
CREATE INDEX ix_versao_alvo ON versao_conteudo (alvo_tipo, alvo_id);

-- Ocorrência de moderação: agrupa as denúncias de um mesmo conteúdo. Nova denúncia reabre a ocorrência.
CREATE TABLE ocorrencia (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    turma_id        BIGINT       NOT NULL,
    alvo_tipo       VARCHAR(15)  NOT NULL,
    alvo_id         BIGINT       NOT NULL,
    autor_conteudo_id BIGINT     NOT NULL,
    situacao        VARCHAR(15)  NOT NULL,
    aberta_em       TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ck_ocorrencia_alvo CHECK (alvo_tipo IN ('PUBLICACAO', 'COMENTARIO')),
    CONSTRAINT ck_ocorrencia_situacao CHECK (situacao IN ('ABERTA', 'ANALISADA')),
    CONSTRAINT uk_ocorrencia_alvo UNIQUE (alvo_tipo, alvo_id),
    CONSTRAINT fk_ocorrencia_turma FOREIGN KEY (turma_id) REFERENCES turma (id),
    CONSTRAINT fk_ocorrencia_autor FOREIGN KEY (autor_conteudo_id) REFERENCES usuario (id)
);
CREATE INDEX ix_ocorrencia_turma ON ocorrencia (turma_id, situacao);

CREATE TABLE denuncia (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ocorrencia_id   BIGINT        NOT NULL,
    denunciante_id  BIGINT        NOT NULL,
    motivo          VARCHAR(20)   NOT NULL,
    descricao       VARCHAR(1000),
    criada_em       TIMESTAMPTZ   NOT NULL,
    CONSTRAINT ck_denuncia_motivo CHECK (motivo IN ('OFENSIVO', 'SPAM', 'FORA_DO_TEMA', 'FRAUDE', 'OUTRO')),
    CONSTRAINT fk_denuncia_ocorrencia FOREIGN KEY (ocorrencia_id) REFERENCES ocorrencia (id),
    CONSTRAINT fk_denuncia_denunciante FOREIGN KEY (denunciante_id) REFERENCES usuario (id)
);
CREATE INDEX ix_denuncia_ocorrencia ON denuncia (ocorrencia_id);

-- Cada análise fica registrada (histórico de providências).
CREATE TABLE analise_ocorrencia (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ocorrencia_id    BIGINT        NOT NULL,
    removeu_conteudo BOOLEAN       NOT NULL,
    acao_autor       VARCHAR(15)   NOT NULL,
    comentario       VARCHAR(1000),
    analisada_em     TIMESTAMPTZ   NOT NULL,
    analisada_por    BIGINT        NOT NULL,
    CONSTRAINT ck_analise_acao CHECK (acao_autor IN ('NENHUMA', 'DESLIGAR', 'BLOQUEAR')),
    CONSTRAINT fk_analise_ocorrencia FOREIGN KEY (ocorrencia_id) REFERENCES ocorrencia (id),
    CONSTRAINT fk_analise_por FOREIGN KEY (analisada_por) REFERENCES usuario (id)
);

-- Caixa de notificações (sino).
CREATE TABLE notificacao (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id  BIGINT        NOT NULL,
    tipo        VARCHAR(30)   NOT NULL,
    turma_id    BIGINT,
    titulo      VARCHAR(200)  NOT NULL,
    texto       VARCHAR(500),
    link        VARCHAR(300),
    criada_em   TIMESTAMPTZ   NOT NULL,
    lida_em     TIMESTAMPTZ,
    CONSTRAINT fk_notificacao_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT fk_notificacao_turma FOREIGN KEY (turma_id) REFERENCES turma (id)
);
CREATE INDEX ix_notificacao_usuario ON notificacao (usuario_id, criada_em DESC);
CREATE INDEX ix_notificacao_nao_lida ON notificacao (usuario_id) WHERE lida_em IS NULL;

-- Preferências de e-mail aos alunos, por turma (especificação 11.3). Fórum desligado por padrão para evitar excesso.
ALTER TABLE turma ADD COLUMN email_novo_material      BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE turma ADD COLUMN email_material_alterado  BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE turma ADD COLUMN email_novo_simulado      BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE turma ADD COLUMN email_novo_comunicado    BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE turma ADD COLUMN email_nova_publicacao    BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE turma ADD COLUMN email_novo_comentario    BOOLEAN NOT NULL DEFAULT FALSE;
