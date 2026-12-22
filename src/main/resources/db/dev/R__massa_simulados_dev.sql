-- AVISO: todos os nomes, e-mails e demais dados deste arquivo são fictícios. Qualquer semelhança com pessoas reais é coincidência.
-- Massa de dados fictícios da Fase 4 (só no perfil dev): categorias, questões da Prof.ª Marina e dois simulados.
-- Repetível: só insere se ainda não houver categorias e se a massa principal (prof.marina.costa) existir.
DO $simulados$
DECLARE
    prof      BIGINT;
    turma_id  BIGINT;
    c_bd BIGINT; c_mod BIGINT; c_sql BIGINT; c_cons BIGINT; c_norm BIGINT;
    c_prog BIGINT; c_java BIGINT; c_poo BIGINT; c_es BIGINT; c_req BIGINT;
    q         BIGINT;
    sim       BIGINT;
    ids       BIGINT[] := '{}';
    item      RECORD;
    i         INTEGER;
BEGIN
    SELECT id INTO prof FROM usuario WHERE email = 'prof.marina.costa@educahub.local';
    IF prof IS NULL OR EXISTS (SELECT 1 FROM categoria) THEN
        RETURN;
    END IF;
    SELECT id INTO turma_id FROM turma WHERE professor_id = prof AND encerrada_em IS NULL ORDER BY id LIMIT 1;

    INSERT INTO categoria (nome, pai_id, criado_por, criado_em, alterado_por, alterado_em) VALUES ('Banco de Dados', NULL, prof, now(), prof, now()) RETURNING id INTO c_bd;
    INSERT INTO categoria (nome, pai_id, criado_por, criado_em, alterado_por, alterado_em) VALUES ('Modelagem', c_bd, prof, now(), prof, now()) RETURNING id INTO c_mod;
    INSERT INTO categoria (nome, pai_id, criado_por, criado_em, alterado_por, alterado_em) VALUES ('SQL', c_bd, prof, now(), prof, now()) RETURNING id INTO c_sql;
    INSERT INTO categoria (nome, pai_id, criado_por, criado_em, alterado_por, alterado_em) VALUES ('Consultas', c_sql, prof, now(), prof, now()) RETURNING id INTO c_cons;
    INSERT INTO categoria (nome, pai_id, criado_por, criado_em, alterado_por, alterado_em) VALUES ('Normalização', c_bd, prof, now(), prof, now()) RETURNING id INTO c_norm;
    INSERT INTO categoria (nome, pai_id, criado_por, criado_em, alterado_por, alterado_em) VALUES ('Programação', NULL, prof, now(), prof, now()) RETURNING id INTO c_prog;
    INSERT INTO categoria (nome, pai_id, criado_por, criado_em, alterado_por, alterado_em) VALUES ('Java', c_prog, prof, now(), prof, now()) RETURNING id INTO c_java;
    INSERT INTO categoria (nome, pai_id, criado_por, criado_em, alterado_por, alterado_em) VALUES ('Orientação a Objetos', c_java, prof, now(), prof, now()) RETURNING id INTO c_poo;
    INSERT INTO categoria (nome, pai_id, criado_por, criado_em, alterado_por, alterado_em) VALUES ('Engenharia de Software', NULL, prof, now(), prof, now()) RETURNING id INTO c_es;
    INSERT INTO categoria (nome, pai_id, criado_por, criado_em, alterado_por, alterado_em) VALUES ('Requisitos', c_es, prof, now(), prof, now()) RETURNING id INTO c_req;

    -- Cada questão: categoria, dificuldade, enunciado, justificativa, alternativas (a primeira da lista é a correta,
    -- e a posição dela é girada para não ficar sempre na letra A).
    FOR item IN SELECT * FROM (VALUES
        (c_cons, 'FACIL',   '<p>Qual comando SQL é usado para <b>consultar</b> dados de uma tabela?</p>', 'SELECT lê dados; os outros alteram.', ARRAY['SELECT', 'INSERT', 'UPDATE', 'DELETE']),
        (c_cons, 'FACIL',   '<p>Qual cláusula filtra as linhas de uma consulta?</p>', 'WHERE filtra linhas antes do agrupamento.', ARRAY['WHERE', 'ORDER BY', 'GROUP BY', 'FROM']),
        (c_cons, 'MEDIO',   '<p>Qual cláusula filtra o resultado <i>depois</i> do agrupamento?</p>', 'HAVING atua sobre os grupos formados pelo GROUP BY.', ARRAY['HAVING', 'WHERE', 'LIMIT', 'DISTINCT']),
        (c_cons, 'MEDIO',   '<p>Qual junção devolve todas as linhas da tabela da esquerda, mesmo sem correspondência na direita?</p>', 'LEFT JOIN mantém todas as linhas da esquerda.', ARRAY['LEFT JOIN', 'INNER JOIN', 'CROSS JOIN', 'RIGHT JOIN']),
        (c_cons, 'DIFICIL', '<p>Em <code>SELECT count(coluna)</code>, o que acontece com os valores nulos?</p>', 'count(coluna) ignora nulos; count(*) conta todas as linhas.', ARRAY['São ignorados na contagem', 'Contam como zero', 'Geram erro', 'Contam como um']),
        (c_mod,  'FACIL',   '<p>No modelo entidade-relacionamento, o que representa um <b>atributo</b>?</p>', 'Atributo é uma característica da entidade.', ARRAY['Uma característica de uma entidade', 'Uma tabela inteira', 'Uma ligação entre entidades', 'Um índice']),
        (c_mod,  'MEDIO',   '<p>Um relacionamento N:N no modelo lógico relacional normalmente vira:</p>', 'Cria-se uma tabela associativa com as chaves das duas pontas.', ARRAY['Uma tabela associativa', 'Uma chave estrangeira em cada tabela', 'Um atributo multivalorado', 'Uma visão']),
        (c_norm, 'MEDIO',   '<p>Uma tabela está na 1FN quando:</p>', 'A 1FN exige valores atômicos, sem grupos repetidos.', ARRAY['Todos os atributos são atômicos', 'Não há dependência transitiva', 'Toda chave é numérica', 'Não há chave estrangeira']),
        (c_norm, 'DIFICIL', '<p>A 3FN elimina principalmente qual tipo de dependência?</p>', 'Na 3FN, atributo não chave não depende de outro não chave.', ARRAY['Dependência transitiva', 'Dependência parcial', 'Dependência multivalorada', 'Dependência de junção']),
        (c_poo,  'FACIL',   '<p>Em Java, qual palavra-chave indica herança de classe?</p>', 'extends para classes; implements para interfaces.', ARRAY['extends', 'implements', 'inherits', 'super']),
        (c_poo,  'MEDIO',   '<p>O que caracteriza o <b>encapsulamento</b>?</p>', 'Esconder o estado e expor só operações controladas.', ARRAY['Esconder o estado interno e expor métodos', 'Herdar de várias classes', 'Sobrescrever métodos', 'Criar classes abstratas']),
        (c_req,  'FACIL',   '<p>"O sistema deve responder em até 2 segundos" é um requisito:</p>', 'Desempenho é requisito não funcional.', ARRAY['Não funcional', 'Funcional', 'De domínio', 'De usuário'])
    ) AS v(cat, dif, enunciado, justificativa, alts)
    LOOP
        INSERT INTO questao (professor_id, categoria_id, enunciado_html, justificativa, dificuldade, criado_por, criado_em, alterado_por, alterado_em)
        VALUES (prof, item.cat, item.enunciado, item.justificativa, item.dif, prof, now(), prof, now()) RETURNING id INTO q;
        FOR i IN 0 .. array_length(item.alts, 1) - 1 LOOP
            INSERT INTO questao_alternativa (questao_id, ordem, texto, correta)
            VALUES (q, i, item.alts[((i + q::int) % array_length(item.alts, 1)) + 1], ((i + q::int) % array_length(item.alts, 1)) = 0);
        END LOOP;
        ids := ids || q;
    END LOOP;

    IF turma_id IS NULL THEN
        RETURN;
    END IF;

    -- Simulado publicado com questões escolhidas (SQL), 2 tentativas, prazo em 7 dias.
    INSERT INTO simulado (turma_id, titulo, instrucoes, modo, max_tentativas, embaralhar_questoes, embaralhar_alternativas,
                          encerra_em, publicado, publicado_em, criado_por, criado_em, alterado_por, alterado_em)
    VALUES (turma_id, 'Simulado 1: Consultas SQL', 'Leia com atenção. Cada resposta é salva ao clicar.', 'MANUAL', 2, FALSE, TRUE,
            now() + interval '7 days', TRUE, now(), prof, now(), prof, now()) RETURNING id INTO sim;
    FOR i IN 1 .. 5 LOOP
        INSERT INTO simulado_questao (simulado_id, ordem, questao_id) VALUES (sim, i - 1, ids[i]);
    END LOOP;

    -- Simulado por sorteio, em rascunho.
    INSERT INTO simulado (turma_id, titulo, modo, max_tentativas, embaralhar_questoes, embaralhar_alternativas,
                          publicado, criado_por, criado_em, alterado_por, alterado_em)
    VALUES (turma_id, 'Simulado 2: Revisão Geral', 'REGRA', NULL, TRUE, TRUE, FALSE, prof, now(), prof, now()) RETURNING id INTO sim;
    INSERT INTO simulado_regra (simulado_id, ordem, categoria_id, dificuldade, quantidade) VALUES (sim, 0, c_bd, NULL, 4);
    INSERT INTO simulado_regra (simulado_id, ordem, categoria_id, dificuldade, quantidade) VALUES (sim, 1, c_norm, 'DIFICIL', 1);
END
$simulados$;
