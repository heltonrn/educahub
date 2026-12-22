-- =========================================================
-- V3 - Usuário único e papéis globais (Fase 1 - Identidade)
-- Papéis por turma (ALUNO, ASSISTENTE, PROFESSOR da turma) entram na Fase 2,
-- na tabela de vínculo com a turma.
-- =========================================================
CREATE TABLE usuario (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome              VARCHAR(150) NOT NULL,
    email             VARCHAR(320) NOT NULL,
    senha_hash        VARCHAR(100) NOT NULL,
    situacao          VARCHAR(20)  NOT NULL,
    ultimo_perfil     VARCHAR(20),
    ultimo_acesso_em  TIMESTAMPTZ,
    criado_por        BIGINT,
    criado_em         TIMESTAMPTZ  NOT NULL,
    alterado_por      BIGINT,
    alterado_em       TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_usuario_email UNIQUE (email),
    -- O e-mail é sempre gravado em minúsculas: a unicidade não depende de maiúsculas.
    CONSTRAINT ck_usuario_email_minusculo CHECK (email = lower(email)),
    CONSTRAINT ck_usuario_situacao CHECK (situacao IN ('ATIVO', 'INATIVO')),
    CONSTRAINT ck_usuario_ultimo_perfil CHECK (ultimo_perfil IN ('ADMIN', 'PROFESSOR', 'ASSISTENTE', 'ALUNO')),
    CONSTRAINT fk_usuario_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT fk_usuario_alterado_por FOREIGN KEY (alterado_por) REFERENCES usuario (id)
);

CREATE TABLE usuario_papel (
    usuario_id  BIGINT      NOT NULL,
    papel       VARCHAR(20) NOT NULL,
    CONSTRAINT pk_usuario_papel PRIMARY KEY (usuario_id, papel),
    CONSTRAINT fk_usuario_papel_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE CASCADE,
    CONSTRAINT ck_usuario_papel_papel CHECK (papel IN ('ADMIN', 'PROFESSOR'))
);

CREATE INDEX ix_usuario_papel_papel ON usuario_papel (papel);
