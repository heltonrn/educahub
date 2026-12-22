-- =========================================================
-- V8 - Conteúdo da turma: tópicos, materiais, arquivos e limites de armazenamento (Fase 3)
-- =========================================================

-- Limites ajustáveis pelo ADMIN sem nova publicação (linha única, id = 1).
CREATE TABLE configuracao_armazenamento (
    id                   SMALLINT      PRIMARY KEY,
    max_arquivo_mb       INTEGER       NOT NULL,
    limite_turma_mb      INTEGER       NOT NULL,
    limite_professor_mb  INTEGER       NOT NULL,
    formatos             VARCHAR(200)  NOT NULL,
    criado_por           BIGINT,
    criado_em            TIMESTAMPTZ   NOT NULL,
    alterado_por         BIGINT,
    alterado_em          TIMESTAMPTZ   NOT NULL,
    CONSTRAINT ck_config_arm_unica CHECK (id = 1),
    CONSTRAINT ck_config_arm_valores CHECK (max_arquivo_mb > 0 AND limite_turma_mb >= max_arquivo_mb
        AND limite_professor_mb >= limite_turma_mb),
    CONSTRAINT fk_config_arm_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT fk_config_arm_alterado_por FOREIGN KEY (alterado_por) REFERENCES usuario (id)
);

INSERT INTO configuracao_armazenamento (id, max_arquivo_mb, limite_turma_mb, limite_professor_mb, formatos, criado_em, alterado_em)
VALUES (1, 10, 100, 1024, 'PDF,DOCX,XLSX,PPTX,JPG,PNG,WEBP', now(), now());

CREATE TABLE topico (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    turma_id      BIGINT        NOT NULL,
    titulo        VARCHAR(150)  NOT NULL,
    descricao     VARCHAR(500),
    ordem         INTEGER       NOT NULL,
    publicado     BOOLEAN       NOT NULL DEFAULT FALSE,
    publicado_em  TIMESTAMPTZ,
    criado_por    BIGINT,
    criado_em     TIMESTAMPTZ   NOT NULL,
    alterado_por  BIGINT,
    alterado_em   TIMESTAMPTZ   NOT NULL,
    CONSTRAINT fk_topico_turma FOREIGN KEY (turma_id) REFERENCES turma (id),
    CONSTRAINT fk_topico_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT fk_topico_alterado_por FOREIGN KEY (alterado_por) REFERENCES usuario (id)
);

CREATE INDEX ix_topico_turma ON topico (turma_id, ordem);

-- Arquivo enviado. O conteúdo fica no armazenamento (pasta local hoje, FTP no futuro), pela chave.
-- professor_id é o dono da cota (professor responsável pela turma no momento do envio).
CREATE TABLE arquivo (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    turma_id       BIGINT        NOT NULL,
    professor_id   BIGINT        NOT NULL,
    chave          VARCHAR(200)  NOT NULL,
    nome_original  VARCHAR(255)  NOT NULL,
    formato        VARCHAR(10)   NOT NULL,
    tamanho        BIGINT        NOT NULL,
    criado_por     BIGINT,
    criado_em      TIMESTAMPTZ   NOT NULL,
    alterado_por   BIGINT,
    alterado_em    TIMESTAMPTZ   NOT NULL,
    CONSTRAINT uk_arquivo_chave UNIQUE (chave),
    CONSTRAINT ck_arquivo_tamanho CHECK (tamanho > 0),
    CONSTRAINT fk_arquivo_turma FOREIGN KEY (turma_id) REFERENCES turma (id),
    CONSTRAINT fk_arquivo_professor FOREIGN KEY (professor_id) REFERENCES usuario (id),
    CONSTRAINT fk_arquivo_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT fk_arquivo_alterado_por FOREIGN KEY (alterado_por) REFERENCES usuario (id)
);

CREATE INDEX ix_arquivo_turma ON arquivo (turma_id);
CREATE INDEX ix_arquivo_professor ON arquivo (professor_id);

CREATE TABLE material (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    topico_id      BIGINT         NOT NULL,
    turma_id       BIGINT         NOT NULL,
    tipo           VARCHAR(20)    NOT NULL,
    titulo         VARCHAR(200)   NOT NULL,
    descricao      VARCHAR(500),
    url            VARCHAR(2000),
    video_id       VARCHAR(20),
    conteudo_html  TEXT,
    arquivo_id     BIGINT,
    ordem          INTEGER        NOT NULL,
    publicado      BOOLEAN        NOT NULL DEFAULT FALSE,
    publicado_em   TIMESTAMPTZ,
    criado_por     BIGINT,
    criado_em      TIMESTAMPTZ    NOT NULL,
    alterado_por   BIGINT,
    alterado_em    TIMESTAMPTZ    NOT NULL,
    CONSTRAINT ck_material_tipo CHECK (tipo IN ('ARQUIVO', 'VIDEO', 'LINK', 'TEXTO')),
    CONSTRAINT ck_material_arquivo CHECK ((tipo = 'ARQUIVO') = (arquivo_id IS NOT NULL)),
    CONSTRAINT ck_material_url CHECK (tipo NOT IN ('VIDEO', 'LINK') OR url IS NOT NULL),
    CONSTRAINT ck_material_texto CHECK (tipo <> 'TEXTO' OR conteudo_html IS NOT NULL),
    CONSTRAINT uk_material_arquivo UNIQUE (arquivo_id),
    CONSTRAINT fk_material_topico FOREIGN KEY (topico_id) REFERENCES topico (id),
    CONSTRAINT fk_material_turma FOREIGN KEY (turma_id) REFERENCES turma (id),
    CONSTRAINT fk_material_arquivo FOREIGN KEY (arquivo_id) REFERENCES arquivo (id),
    CONSTRAINT fk_material_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT fk_material_alterado_por FOREIGN KEY (alterado_por) REFERENCES usuario (id)
);

CREATE INDEX ix_material_topico ON material (topico_id, ordem);
CREATE INDEX ix_material_turma ON material (turma_id);
