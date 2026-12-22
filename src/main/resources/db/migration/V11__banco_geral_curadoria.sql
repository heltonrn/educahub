-- =========================================================
-- V11 - Banco geral de questões e curadoria do ADMIN (Fase 6)
-- =========================================================

-- Questão do banco geral: não tem professor dono (geral = TRUE). Quando vem de uma promoção,
-- guarda a questão e o professor de origem; original e cópia seguem independentes.
ALTER TABLE questao ALTER COLUMN professor_id DROP NOT NULL;
ALTER TABLE questao ADD COLUMN geral BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE questao ADD COLUMN origem_questao_id BIGINT;
ALTER TABLE questao ADD COLUMN origem_professor_id BIGINT;
ALTER TABLE questao ADD CONSTRAINT fk_questao_origem FOREIGN KEY (origem_questao_id) REFERENCES questao (id) ON DELETE SET NULL;
ALTER TABLE questao ADD CONSTRAINT fk_questao_origem_professor FOREIGN KEY (origem_professor_id) REFERENCES usuario (id);
ALTER TABLE questao ADD CONSTRAINT ck_questao_dono CHECK (geral = (professor_id IS NULL));

-- Curadoria das questões dos professores (não se aplica às do banco geral).
ALTER TABLE questao ADD COLUMN curadoria VARCHAR(15) NOT NULL DEFAULT 'NAO_REVISADA';
ALTER TABLE questao ADD COLUMN curadoria_em TIMESTAMPTZ;
ALTER TABLE questao ADD COLUMN curadoria_por BIGINT;
ALTER TABLE questao ADD CONSTRAINT ck_questao_curadoria CHECK (curadoria IN ('NAO_REVISADA', 'PROMOVIDA', 'DESCARTADA'));
ALTER TABLE questao ADD CONSTRAINT fk_questao_curadoria_por FOREIGN KEY (curadoria_por) REFERENCES usuario (id);

CREATE INDEX ix_questao_geral ON questao (categoria_id) WHERE geral;
CREATE INDEX ix_questao_curadoria ON questao (curadoria) WHERE NOT geral;

-- Simulado por regra pode sortear também do banco geral (escolha do professor).
ALTER TABLE simulado ADD COLUMN usar_banco_geral BOOLEAN NOT NULL DEFAULT FALSE;
