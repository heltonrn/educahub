-- AVISO: todos os nomes, e-mails e demais dados deste arquivo são fictícios. Qualquer semelhança com pessoas reais é coincidência.
-- Massa de dados fictícios da Fase 5 (só no perfil dev): uma turma complementar da Prof.ª Marina,
-- assistentes e um bloqueio. Repetível: só insere se a massa principal existir e ainda não houver turma complementar.
DO $fase5$
DECLARE
    prof      BIGINT;
    ricardo   BIGINT;
    mariana   BIGINT;
    regular   BIGINT;
    comp      BIGINT;
    aluno     RECORD;
    n         INTEGER := 0;
BEGIN
    SELECT id INTO prof FROM usuario WHERE email = 'prof.marina.costa@educahub.local';
    SELECT id INTO ricardo FROM usuario WHERE email = 'prof.ricardo.almeida@educahub.local';
    SELECT id INTO mariana FROM usuario WHERE email = 'mariana.pereira13@educahub.local';
    IF prof IS NULL OR EXISTS (SELECT 1 FROM turma WHERE tipo = 'COMPLEMENTAR') THEN
        RETURN;
    END IF;
    SELECT id INTO regular FROM turma WHERE professor_id = prof AND encerrada_em IS NULL ORDER BY id LIMIT 1;

    INSERT INTO turma (tipo, nome, disciplina, codigo, descricao, cor, professor_id, situacao, criado_por, criado_em, alterado_por, alterado_em)
    VALUES ('COMPLEMENTAR', 'Oficina de SQL', 'Consultas na Prática', NULL,
            'Turma aberta para quem quer reforçar SQL. O ingresso pelo link é imediato.', 'PETROLEO', prof, 'ATIVA',
            prof, now() - interval '10 days', prof, now() - interval '10 days')
    RETURNING id INTO comp;

    -- Dez alunos já matriculados (ingresso imediato pelo link); o décimo primeiro foi bloqueado.
    FOR aluno IN
        SELECT u.id FROM usuario u
        WHERE NOT EXISTS (SELECT 1 FROM usuario_papel p WHERE p.usuario_id = u.id)
          AND u.id <> COALESCE(mariana, 0)
        ORDER BY u.id LIMIT 11
    LOOP
        n := n + 1;
        IF n <= 10 THEN
            INSERT INTO matricula (turma_id, usuario_id, situacao, origem, solicitada_em, decidida_em, decidida_por,
                                   criado_por, criado_em, alterado_por, alterado_em)
            VALUES (comp, aluno.id, 'APROVADA', 'LINK', now() - interval '9 days', now() - interval '9 days', aluno.id,
                    aluno.id, now() - interval '9 days', aluno.id, now() - interval '9 days');
        ELSE
            INSERT INTO matricula (turma_id, usuario_id, situacao, origem, solicitada_em, decidida_em, decidida_por,
                                   finalizada_em, finalizada_por, motivo_saida, comentario,
                                   criado_por, criado_em, alterado_por, alterado_em)
            VALUES (comp, aluno.id, 'DESLIGADA', 'LINK', now() - interval '9 days', now() - interval '9 days', aluno.id,
                    now() - interval '2 days', prof, 'BLOQUEIO', 'Mensagens fora do tema.',
                    aluno.id, now() - interval '9 days', prof, now() - interval '2 days');
            INSERT INTO bloqueio_turma (turma_id, usuario_id, motivo, criado_em, criado_por)
            VALUES (comp, aluno.id, 'Mensagens fora do tema.', now() - interval '2 days', prof);
        END IF;
    END LOOP;

    -- Prof. Ricardo ajuda na Oficina; a aluna Mariana foi promovida a assistente na primeira turma regular.
    IF ricardo IS NOT NULL THEN
        INSERT INTO turma_assistente (turma_id, usuario_id, inicio_em, inicio_por)
        VALUES (comp, ricardo, now() - interval '8 days', prof);
    END IF;
    IF mariana IS NOT NULL AND regular IS NOT NULL THEN
        INSERT INTO turma_assistente (turma_id, usuario_id, inicio_em, inicio_por)
        VALUES (regular, mariana, now() - interval '5 days', prof);
    END IF;
END
$fase5$;
