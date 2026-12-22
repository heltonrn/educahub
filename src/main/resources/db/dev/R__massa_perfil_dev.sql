-- AVISO: todos os nomes, e-mails e demais dados deste arquivo são fictícios. Qualquer semelhança com pessoas reais é coincidência.
-- Massa de dados fictícios do perfil (só no perfil dev): a Prof.ª Marina e os 5 primeiros alunos
-- da primeira turma regular dela ganham perfil, tecnologias, interesses, trajetória e objetivos.
-- Repetível: só insere se a massa principal existir e nenhum perfil tiver sido criado ainda.
DO $perfil$
DECLARE
    prof  BIGINT;
    t     BIGINT;
    a     BIGINT[];
BEGIN
    SELECT id INTO prof FROM usuario WHERE email = 'prof.marina.costa@educahub.local';
    IF prof IS NULL OR EXISTS (SELECT 1 FROM perfil) THEN
        RETURN;
    END IF;
    SELECT id INTO t FROM turma WHERE professor_id = prof AND encerrada_em IS NULL AND tipo = 'REGULAR' ORDER BY id LIMIT 1;
    SELECT array_agg(usuario_id ORDER BY id) INTO a
      FROM (SELECT usuario_id, id FROM matricula WHERE turma_id = t AND situacao = 'APROVADA' ORDER BY id LIMIT 5) x;
    IF t IS NULL OR a IS NULL OR array_length(a, 1) < 5 THEN
        RETURN;
    END IF;

    INSERT INTO perfil (usuario_id, sobre, cidade, linkedin, github, situacao_profissional, tempo_experiencia,
                        cargo, empresa, area, nivel, criado_em, alterado_em) VALUES
    (prof, 'Professora de programação e banco de dados. Gosto de ajudar quem está começando.', 'Tubarão - SC',
        'https://www.linkedin.com/in/exemplo-marina', NULL, 'TRABALHO_TI', 'MAIS_10', 'Professora', 'EducaHub',
        'BACK_END', 'ESPECIALISTA', now(), now()),
    (a[1], 'Curto back-end e banco de dados. Posso ajudar com SQL.', 'Tubarão - SC',
        'https://www.linkedin.com/in/exemplo-aluno1', 'https://github.com/exemplo-aluno1', 'ESTAGIO_TI', 'MENOS_1',
        'Estagiário de Desenvolvimento', 'Empresa Fictícia', 'BACK_END', 'ESTAGIO', now(), now()),
    (a[2], 'Trabalho no comércio e estou migrando para TI.', 'Laguna - SC', NULL, NULL, 'TRANSICAO', NULL,
        NULL, NULL, NULL, NULL, now(), now()),
    (a[3], 'Primeiro semestre, quero aprender tudo de front-end.', 'Capivari de Baixo - SC', NULL, NULL,
        'ESTUDANTE', NULL, NULL, NULL, NULL, NULL, now(), now()),
    (a[4], 'Analista de testes, gosto de automação.', 'Tubarão - SC',
        'https://www.linkedin.com/in/exemplo-aluno4', NULL, 'TRABALHO_TI', 'DE_1_A_3', 'Analista de Testes',
        'Software Fictício Ltda', 'QA', 'JUNIOR', now(), now());
    -- a[5] fica sem perfil, para mostrar o aluno que ainda não preencheu.

    INSERT INTO perfil_tecnologia (usuario_id, tecnologia_id, nivel, pode_ajudar)
    SELECT v.u, tc.id, v.nivel, v.ajuda
      FROM (VALUES
        (prof, 'Java', 'AVANCADO', TRUE), (prof, 'Spring Boot', 'AVANCADO', TRUE), (prof, 'PostgreSQL', 'AVANCADO', TRUE),
        (prof, 'SQL', 'AVANCADO', TRUE), (prof, 'Git', 'INTERMEDIARIO', FALSE),
        (a[1], 'Java', 'INTERMEDIARIO', FALSE), (a[1], 'SQL', 'AVANCADO', TRUE), (a[1], 'PostgreSQL', 'INTERMEDIARIO', TRUE),
        (a[1], 'Git', 'INTERMEDIARIO', FALSE),
        (a[2], 'HTML e CSS', 'BASICO', FALSE), (a[2], 'Power BI', 'INTERMEDIARIO', TRUE),
        (a[3], 'HTML e CSS', 'BASICO', FALSE),
        (a[4], 'Testes Manuais', 'AVANCADO', TRUE), (a[4], 'Selenium', 'INTERMEDIARIO', TRUE), (a[4], 'Postman', 'AVANCADO', TRUE),
        (a[4], 'Java', 'BASICO', FALSE)
      ) AS v(u, nome, nivel, ajuda)
      JOIN tecnologia tc ON tc.nome = v.nome;

    INSERT INTO perfil_interesse (usuario_id, tecnologia_id)
    SELECT v.u, tc.id
      FROM (VALUES (a[1], 'Docker'), (a[1], 'React'), (a[2], 'Python'), (a[2], 'SQL'), (a[3], 'JavaScript'),
                   (a[3], 'React'), (a[4], 'Cypress'), (a[4], 'Docker')) AS v(u, nome)
      JOIN tecnologia tc ON tc.nome = v.nome;

    INSERT INTO perfil_objetivo (usuario_id, objetivo) VALUES
    (a[1], 'PRIMEIRO_EMPREGO'), (a[1], 'CERTIFICACAO'), (a[2], 'MIGRAR_PARA_TI'), (a[3], 'PRIMEIRO_EMPREGO'),
    (a[4], 'CRESCER_CARGO');

    INSERT INTO experiencia_profissional (usuario_id, cargo, empresa, inicio, fim, descricao, criado_em, alterado_em) VALUES
    (a[1], 'Estagiário de Desenvolvimento', 'Empresa Fictícia', DATE '2026-03-01', NULL, 'APIs em Spring Boot e consultas SQL.', now(), now()),
    (a[2], 'Vendedor', 'Loja Fictícia', DATE '2021-01-01', NULL, NULL, now(), now()),
    (a[4], 'Analista de Testes', 'Software Fictício Ltda', DATE '2024-06-01', NULL, 'Testes de API e automação web.', now(), now()),
    (a[4], 'Suporte Técnico', 'Provedor Fictício', DATE '2022-02-01', DATE '2024-05-01', NULL, now(), now());

    INSERT INTO formacao_academica (usuario_id, nivel, curso, instituicao, situacao, ano_inicio, ano_conclusao,
                                    semestre_atual, criado_em, alterado_em) VALUES
    (prof, 'MESTRADO', 'Ciência da Computação', 'Universidade Fictícia', 'CONCLUIDO', 2012, 2014, NULL, now(), now()),
    (a[1], 'GRADUACAO', 'Ciência da Computação', 'Universidade Fictícia', 'EM_ANDAMENTO', 2024, NULL, 5, now(), now()),
    (a[2], 'TECNOLOGO', 'Análise e Desenvolvimento de Sistemas', 'Universidade Fictícia', 'EM_ANDAMENTO', 2026, NULL, 1, now(), now()),
    (a[3], 'GRADUACAO', 'Sistemas de Informação', 'Universidade Fictícia', 'EM_ANDAMENTO', 2026, NULL, 1, now(), now()),
    (a[4], 'TECNICO', 'Técnico em Informática', NULL, 'CONCLUIDO', 2019, 2021, NULL, now(), now());

    INSERT INTO curso_livre (usuario_id, tipo, nome, instituicao, ano, carga_horaria, criado_em, alterado_em) VALUES
    (a[1], 'CURSO', 'Spring Boot do Zero', 'Udemy', 2025, 40, now(), now()),
    (a[4], 'CERTIFICACAO', 'CTFL - Foundation Level', 'BSTQB', 2025, NULL, now(), now());
END
$perfil$;
