-- =========================================================
-- V6 - FKs de auditoria pendentes desde a Fase 0
-- =========================================================
ALTER TABLE registro_envio_email
    ADD CONSTRAINT fk_registro_envio_email_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id);
ALTER TABLE registro_envio_email
    ADD CONSTRAINT fk_registro_envio_email_alterado_por FOREIGN KEY (alterado_por) REFERENCES usuario (id);
