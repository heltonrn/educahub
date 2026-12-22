-- AVISO: todos os nomes, e-mails e demais dados deste arquivo são fictícios. Qualquer semelhança com pessoas reais é coincidência.
-- Massa de dados fictícios da Fase 7 (só no perfil dev): fórum da primeira turma ativa da Prof.ª Marina,
-- com um comunicado fixado, discussões, comentários em árvore, uma denúncia aberta e notificações.
-- Repetível: só insere se a massa principal existir e o fórum ainda estiver vazio.
DO $forum$
DECLARE
    prof     BIGINT;
    t        BIGINT;
    a        BIGINT[];
    p1       BIGINT;
    p2       BIGINT;
    p3       BIGINT;
    c1       BIGINT;
    c2       BIGINT;
    oc       BIGINT;
BEGIN
    SELECT id INTO prof FROM usuario WHERE email = 'prof.marina.costa@educahub.local';
    IF prof IS NULL OR EXISTS (SELECT 1 FROM publicacao) THEN
        RETURN;
    END IF;
    SELECT id INTO t FROM turma WHERE professor_id = prof AND encerrada_em IS NULL AND tipo = 'REGULAR' ORDER BY id LIMIT 1;
    SELECT array_agg(usuario_id ORDER BY id) INTO a
      FROM (SELECT usuario_id, id FROM matricula WHERE turma_id = t AND situacao = 'APROVADA' ORDER BY id LIMIT 5) x;
    IF t IS NULL OR a IS NULL OR array_length(a, 1) < 5 THEN
        RETURN;
    END IF;

    -- Comunicado fixado da professora.
    INSERT INTO publicacao (turma_id, tipo, titulo, texto, autor_id, fixada, criado_por, criado_em, alterado_por, alterado_em)
    VALUES (t, 'COMUNICADO', 'Prova da Unidade 1 Adiada',
            E'Pessoal, a prova da Unidade 1 foi adiada para a próxima semana.\nO conteúdo continua o mesmo: tópicos 1 a 3.',
            prof, TRUE, prof, now() - interval '3 days', prof, now() - interval '3 days')
    RETURNING id INTO p1;

    -- Discussão de aluno com comentários e respostas.
    INSERT INTO publicacao (turma_id, tipo, titulo, texto, autor_id, criado_por, criado_em, alterado_por, alterado_em)
    VALUES (t, 'DISCUSSAO', 'Dúvida sobre o ciclo de vida da Activity',
            'Alguém entendeu quando o onPause é chamado e quando é o onStop? Fiquei confuso no exemplo da aula.',
            a[1], a[1], now() - interval '2 days', a[1], now() - interval '2 days')
    RETURNING id INTO p2;
    INSERT INTO comentario (publicacao_id, texto, autor_id, criado_por, criado_em, alterado_por, alterado_em)
    VALUES (p2, 'O onPause vem quando outra tela fica por cima, mas a sua ainda aparece. O onStop, quando ela some de vez.',
            a[2], a[2], now() - interval '2 days' + interval '1 hour', a[2], now() - interval '2 days' + interval '1 hour')
    RETURNING id INTO c1;
    INSERT INTO comentario (publicacao_id, pai_id, texto, autor_id, criado_por, criado_em, alterado_por, alterado_em)
    VALUES (p2, c1, 'Exato. Vale testar com um diálogo aberto por cima e olhar o Logcat.',
            prof, prof, now() - interval '2 days' + interval '3 hours', prof, now() - interval '2 days' + interval '3 hours');
    INSERT INTO comentario (publicacao_id, texto, autor_id, criado_por, criado_em, alterado_por, alterado_em)
    VALUES (p2, 'Obrigado, agora ficou claro!', a[1], a[1], now() - interval '1 day', a[1], now() - interval '1 day');

    -- Discussão com um comentário denunciado (ocorrência aberta).
    INSERT INTO publicacao (turma_id, tipo, titulo, texto, autor_id, criado_por, criado_em, alterado_por, alterado_em)
    VALUES (t, 'DISCUSSAO', 'Grupo de Estudo para a Prova',
            'Quem topa estudar na biblioteca na quinta à tarde?',
            a[3], a[3], now() - interval '20 hours', a[3], now() - interval '20 hours')
    RETURNING id INTO p3;
    INSERT INTO comentario (publicacao_id, texto, autor_id, criado_por, criado_em, alterado_por, alterado_em)
    VALUES (p3, 'Compre seguidores baratos no meu perfil!!! Link na bio.',
            a[4], a[4], now() - interval '18 hours', a[4], now() - interval '18 hours')
    RETURNING id INTO c2;
    INSERT INTO ocorrencia (turma_id, alvo_tipo, alvo_id, autor_conteudo_id, situacao, aberta_em)
    VALUES (t, 'COMENTARIO', c2, a[4], 'ABERTA', now() - interval '17 hours')
    RETURNING id INTO oc;
    INSERT INTO denuncia (ocorrencia_id, denunciante_id, motivo, descricao, criada_em)
    VALUES (oc, a[3], 'SPAM', 'Propaganda sem relação com a turma.', now() - interval '17 hours'),
           (oc, a[5], 'FORA_DO_TEMA', NULL, now() - interval '16 hours');

    -- Notificações coerentes com o que aconteceu acima.
    INSERT INTO notificacao (usuario_id, tipo, turma_id, titulo, texto, link, criada_em, lida_em)
    SELECT m.usuario_id, 'NOVO_COMUNICADO', t, 'Novo Comunicado: Prova da Unidade 1 Adiada', NULL,
           '/turmas/' || t || '/forum/' || p1, now() - interval '3 days',
           CASE WHEN m.usuario_id = a[1] THEN now() - interval '2 days' END
      FROM matricula m WHERE m.turma_id = t AND m.situacao = 'APROVADA';
    INSERT INTO notificacao (usuario_id, tipo, turma_id, titulo, texto, link, criada_em) VALUES
      (prof, 'NOVA_PUBLICACAO', t, 'Nova Discussão: Dúvida sobre o ciclo de vida da Activity', NULL,
       '/turmas/' || t || '/forum/' || p2, now() - interval '2 days'),
      (a[1], 'NOVO_COMENTARIO', t, 'Novo Comentário em Dúvida sobre o ciclo de vida da Activity', NULL,
       '/turmas/' || t || '/forum/' || p2, now() - interval '2 days' + interval '1 hour'),
      (a[2], 'NOVO_COMENTARIO', t, 'Nova Resposta em Dúvida sobre o ciclo de vida da Activity', NULL,
       '/turmas/' || t || '/forum/' || p2, now() - interval '2 days' + interval '3 hours'),
      (prof, 'NOVA_PUBLICACAO', t, 'Nova Discussão: Grupo de Estudo para a Prova', NULL,
       '/turmas/' || t || '/forum/' || p3, now() - interval '20 hours'),
      (prof, 'DENUNCIA', t, 'Nova Denúncia no Fórum', 'Um comentário foi denunciado e aguarda análise.',
       '/turmas/' || t || '/forum/moderacao', now() - interval '17 hours');
END
$forum$;
