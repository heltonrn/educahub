-- =========================================================
-- V14 - Perfil do usuário (dados pessoais, profissional, acadêmico) e catálogo de tecnologias
-- Tudo é opcional. Qualquer usuário logado vê o perfil de qualquer outro (decisão de 15/12).
-- =========================================================

-- Catálogo de tecnologias mantido pelo ADMIN. Sugestões dos usuários entram como SUGERIDA.
CREATE TABLE tecnologia (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome          VARCHAR(60)  NOT NULL,
    grupo         VARCHAR(30)  NOT NULL,
    situacao      VARCHAR(15)  NOT NULL,
    sugerida_por  BIGINT,
    criado_por    BIGINT,
    criado_em     TIMESTAMPTZ  NOT NULL,
    alterado_por  BIGINT,
    alterado_em   TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ck_tecnologia_grupo CHECK (grupo IN ('LINGUAGENS', 'FRONT_END', 'BACK_END', 'BANCO_DE_DADOS',
        'TESTES', 'DEVOPS_CLOUD', 'MOBILE', 'ANALISE_GESTAO', 'OUTROS')),
    CONSTRAINT ck_tecnologia_situacao CHECK (situacao IN ('ATIVA', 'SUGERIDA', 'INATIVA')),
    CONSTRAINT fk_tecnologia_sugerida_por FOREIGN KEY (sugerida_por) REFERENCES usuario (id),
    CONSTRAINT fk_tecnologia_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT fk_tecnologia_alterado_por FOREIGN KEY (alterado_por) REFERENCES usuario (id)
);
-- Nome único sem diferenciar maiúsculas: evita "Java" e "java".
CREATE UNIQUE INDEX uk_tecnologia_nome ON tecnologia (lower(nome));

-- Perfil 1:1 com o usuário. Nasce na primeira gravação (ou no aceite do convite, com a apresentação pendente).
CREATE TABLE perfil (
    usuario_id              BIGINT       PRIMARY KEY,
    apelido                 VARCHAR(40),
    sobre                   VARCHAR(500),
    cidade                  VARCHAR(80),
    telefone                VARCHAR(20),
    linkedin                VARCHAR(300),
    github                  VARCHAR(300),
    portfolio               VARCHAR(300),
    situacao_profissional   VARCHAR(20),
    tempo_experiencia       VARCHAR(20),
    cargo                   VARCHAR(80),
    empresa                 VARCHAR(100),
    area                    VARCHAR(30),
    nivel                   VARCHAR(20),
    faz_hoje                VARCHAR(500),
    apresentacao_pendente   BOOLEAN      NOT NULL DEFAULT FALSE,
    criado_por              BIGINT,
    criado_em               TIMESTAMPTZ  NOT NULL,
    alterado_por            BIGINT,
    alterado_em             TIMESTAMPTZ  NOT NULL,
    CONSTRAINT fk_perfil_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT ck_perfil_situacao CHECK (situacao_profissional IN ('ESTUDANTE', 'ESTAGIO_TI', 'TRABALHO_TI',
        'OUTRA_AREA', 'TRANSICAO', 'BUSCANDO')),
    CONSTRAINT ck_perfil_tempo CHECK (tempo_experiencia IN ('NENHUMA', 'MENOS_1', 'DE_1_A_3', 'DE_3_A_5',
        'DE_5_A_10', 'MAIS_10')),
    CONSTRAINT ck_perfil_area CHECK (area IN ('BACK_END', 'FRONT_END', 'FULL_STACK', 'MOBILE', 'QA', 'ANALISE',
        'DADOS', 'INFRA', 'SEGURANCA', 'SUPORTE', 'UX', 'GESTAO', 'OUTRA')),
    CONSTRAINT ck_perfil_nivel CHECK (nivel IN ('ESTAGIO', 'JUNIOR', 'PLENO', 'SENIOR', 'ESPECIALISTA')),
    CONSTRAINT fk_perfil_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT fk_perfil_alterado_por FOREIGN KEY (alterado_por) REFERENCES usuario (id)
);

-- Tecnologias que a pessoa conhece, com o nível e se topa ajudar colegas.
CREATE TABLE perfil_tecnologia (
    usuario_id     BIGINT      NOT NULL,
    tecnologia_id  BIGINT      NOT NULL,
    nivel          VARCHAR(15) NOT NULL,
    pode_ajudar    BOOLEAN     NOT NULL DEFAULT FALSE,
    CONSTRAINT pk_perfil_tecnologia PRIMARY KEY (usuario_id, tecnologia_id),
    CONSTRAINT fk_perfil_tecnologia_perfil FOREIGN KEY (usuario_id) REFERENCES perfil (usuario_id) ON DELETE CASCADE,
    CONSTRAINT fk_perfil_tecnologia_tecnologia FOREIGN KEY (tecnologia_id) REFERENCES tecnologia (id),
    CONSTRAINT ck_perfil_tecnologia_nivel CHECK (nivel IN ('BASICO', 'INTERMEDIARIO', 'AVANCADO'))
);
CREATE INDEX ix_perfil_tecnologia_tecnologia ON perfil_tecnologia (tecnologia_id);

-- O que a pessoa quer aprender (mesmo catálogo).
CREATE TABLE perfil_interesse (
    usuario_id     BIGINT NOT NULL,
    tecnologia_id  BIGINT NOT NULL,
    CONSTRAINT pk_perfil_interesse PRIMARY KEY (usuario_id, tecnologia_id),
    CONSTRAINT fk_perfil_interesse_perfil FOREIGN KEY (usuario_id) REFERENCES perfil (usuario_id) ON DELETE CASCADE,
    CONSTRAINT fk_perfil_interesse_tecnologia FOREIGN KEY (tecnologia_id) REFERENCES tecnologia (id)
);

CREATE TABLE perfil_objetivo (
    usuario_id  BIGINT      NOT NULL,
    objetivo    VARCHAR(30) NOT NULL,
    CONSTRAINT pk_perfil_objetivo PRIMARY KEY (usuario_id, objetivo),
    CONSTRAINT fk_perfil_objetivo_perfil FOREIGN KEY (usuario_id) REFERENCES perfil (usuario_id) ON DELETE CASCADE,
    CONSTRAINT ck_perfil_objetivo CHECK (objetivo IN ('PRIMEIRO_EMPREGO', 'CRESCER_CARGO', 'MUDAR_AREA_TI',
        'MIGRAR_PARA_TI', 'CERTIFICACAO', 'CONCURSO', 'EMPREENDER', 'INTERESSE_PESSOAL'))
);

CREATE TABLE experiencia_profissional (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id    BIGINT       NOT NULL,
    cargo         VARCHAR(80)  NOT NULL,
    empresa       VARCHAR(100) NOT NULL,
    inicio        DATE         NOT NULL,
    fim           DATE,
    descricao     VARCHAR(500),
    criado_por    BIGINT,
    criado_em     TIMESTAMPTZ  NOT NULL,
    alterado_por  BIGINT,
    alterado_em   TIMESTAMPTZ  NOT NULL,
    CONSTRAINT fk_experiencia_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT ck_experiencia_periodo CHECK (fim IS NULL OR fim >= inicio)
);
CREATE INDEX ix_experiencia_usuario ON experiencia_profissional (usuario_id);

CREATE TABLE formacao_academica (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id      BIGINT       NOT NULL,
    nivel           VARCHAR(20)  NOT NULL,
    curso           VARCHAR(120) NOT NULL,
    instituicao     VARCHAR(120),
    situacao        VARCHAR(15)  NOT NULL,
    ano_inicio      SMALLINT,
    ano_conclusao   SMALLINT,
    semestre_atual  SMALLINT,
    criado_por      BIGINT,
    criado_em       TIMESTAMPTZ  NOT NULL,
    alterado_por    BIGINT,
    alterado_em     TIMESTAMPTZ  NOT NULL,
    CONSTRAINT fk_formacao_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT ck_formacao_nivel CHECK (nivel IN ('MEDIO_TECNICO', 'TECNICO', 'TECNOLOGO', 'GRADUACAO',
        'POS_GRADUACAO', 'MESTRADO', 'DOUTORADO')),
    CONSTRAINT ck_formacao_situacao CHECK (situacao IN ('EM_ANDAMENTO', 'CONCLUIDO', 'TRANCADO')),
    CONSTRAINT ck_formacao_semestre CHECK (semestre_atual IS NULL OR semestre_atual BETWEEN 1 AND 20)
);
CREATE INDEX ix_formacao_usuario ON formacao_academica (usuario_id);

CREATE TABLE curso_livre (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id        BIGINT       NOT NULL,
    tipo              VARCHAR(15)  NOT NULL,
    nome              VARCHAR(150) NOT NULL,
    instituicao       VARCHAR(120) NOT NULL,
    ano               SMALLINT,
    carga_horaria     SMALLINT,
    link_credencial   VARCHAR(300),
    criado_por        BIGINT,
    criado_em         TIMESTAMPTZ  NOT NULL,
    alterado_por      BIGINT,
    alterado_em       TIMESTAMPTZ  NOT NULL,
    CONSTRAINT fk_curso_livre_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT ck_curso_livre_tipo CHECK (tipo IN ('CURSO', 'CERTIFICACAO'))
);
CREATE INDEX ix_curso_livre_usuario ON curso_livre (usuario_id);

-- Carga inicial do catálogo (o ADMIN ajusta em Administração > Tecnologias).
INSERT INTO tecnologia (nome, grupo, situacao, criado_em, alterado_em)
SELECT t.nome, t.grupo, 'ATIVA', now(), now() FROM (VALUES
    ('Java', 'LINGUAGENS'), ('Python', 'LINGUAGENS'), ('JavaScript', 'LINGUAGENS'), ('TypeScript', 'LINGUAGENS'),
    ('C#', 'LINGUAGENS'), ('PHP', 'LINGUAGENS'), ('Kotlin', 'LINGUAGENS'), ('C', 'LINGUAGENS'), ('C++', 'LINGUAGENS'), ('Go', 'LINGUAGENS'),
    ('HTML e CSS', 'FRONT_END'), ('React', 'FRONT_END'), ('Angular', 'FRONT_END'), ('Vue.js', 'FRONT_END'), ('Bootstrap', 'FRONT_END'), ('Tailwind CSS', 'FRONT_END'),
    ('Spring Boot', 'BACK_END'), ('Node.js', 'BACK_END'), ('.NET', 'BACK_END'), ('Django', 'BACK_END'), ('Laravel', 'BACK_END'),
    ('APIs REST', 'BACK_END'), ('Microsserviços', 'BACK_END'),
    ('SQL', 'BANCO_DE_DADOS'), ('PostgreSQL', 'BANCO_DE_DADOS'), ('MySQL', 'BANCO_DE_DADOS'), ('Oracle', 'BANCO_DE_DADOS'),
    ('SQL Server', 'BANCO_DE_DADOS'), ('MongoDB', 'BANCO_DE_DADOS'), ('Redis', 'BANCO_DE_DADOS'),
    ('Testes Manuais', 'TESTES'), ('Testes Automatizados', 'TESTES'), ('JUnit', 'TESTES'), ('Selenium', 'TESTES'),
    ('Cypress', 'TESTES'), ('Postman', 'TESTES'),
    ('Git', 'DEVOPS_CLOUD'), ('Docker', 'DEVOPS_CLOUD'), ('Kubernetes', 'DEVOPS_CLOUD'), ('Linux', 'DEVOPS_CLOUD'),
    ('AWS', 'DEVOPS_CLOUD'), ('Azure', 'DEVOPS_CLOUD'), ('CI/CD', 'DEVOPS_CLOUD'),
    ('Android', 'MOBILE'), ('Flutter', 'MOBILE'), ('React Native', 'MOBILE'), ('iOS', 'MOBILE'),
    ('UML', 'ANALISE_GESTAO'), ('Requisitos', 'ANALISE_GESTAO'), ('Scrum', 'ANALISE_GESTAO'), ('Kanban', 'ANALISE_GESTAO'),
    ('Figma', 'ANALISE_GESTAO'), ('Power BI', 'ANALISE_GESTAO')
) AS t (nome, grupo);
