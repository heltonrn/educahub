-- Massa de dados fictícios da Fase 6 (só no perfil dev). Roda depois de R__massa_simulados_dev (ordem alfabética da descrição).
-- 4 questões da Prof.ª Marina promovidas ao banco geral (cópias com origem registrada) e 1 descartada. Repetível: só roda se ainda não houver questão no banco geral.
DO $fase6$
DECLARE
    admin_id  BIGINT;
    prof      BIGINT;
    original  RECORD;
    copia     BIGINT;
    n         INTEGER := 0;
BEGIN
    SELECT id INTO prof FROM usuario WHERE email = 'prof.marina.costa@educahub.local';
    IF prof IS NULL OR NOT EXISTS (SELECT 1 FROM questao WHERE professor_id = prof) OR EXISTS (SELECT 1 FROM questao WHERE geral) THEN
        RETURN;
    END IF;
    -- Autor da curadoria: o ADMIN, se já existir; senão, fica sem autor.
    SELECT u.id INTO admin_id FROM usuario u JOIN usuario_papel p ON p.usuario_id = u.id AND p.papel = 'ADMIN' ORDER BY u.id LIMIT 1;

    FOR original IN SELECT * FROM questao WHERE professor_id = prof AND NOT arquivada ORDER BY id LIMIT 5 LOOP
        n := n + 1;
        IF n <= 4 THEN
            INSERT INTO questao (professor_id, categoria_id, enunciado_html, justificativa, dificuldade, arquivada, geral,
                                 origem_questao_id, origem_professor_id, criado_por, criado_em, alterado_por, alterado_em)
            VALUES (NULL, original.categoria_id, original.enunciado_html, original.justificativa, original.dificuldade, FALSE, TRUE,
                    original.id, prof, admin_id, now() - interval '1 day', admin_id, now() - interval '1 day')
            RETURNING id INTO copia;
            INSERT INTO questao_alternativa (questao_id, ordem, texto, correta)
            SELECT copia, ordem, texto, correta FROM questao_alternativa WHERE questao_id = original.id;
            UPDATE questao SET curadoria = 'PROMOVIDA', curadoria_em = now() - interval '1 day', curadoria_por = admin_id
            WHERE id = original.id;
        ELSE
            UPDATE questao SET curadoria = 'DESCARTADA', curadoria_em = now() - interval '1 day', curadoria_por = admin_id
            WHERE id = original.id;
        END IF;
    END LOOP;
END
$fase6$;
