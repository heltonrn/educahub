-- =========================================================
-- V2 - Registro de envio no padrão do Hub/CheckADV
-- - Remove o corpo do e-mail: ele pode conter links de convite e de redefinição de senha.
-- - Remove o template (a mensagem chega pronta ao EmailService).
-- - Situações: ENVIADO, DESABILITADO (envio desligado na configuração) e FALHA.
-- =========================================================
ALTER TABLE registro_envio_email DROP COLUMN corpo_html;
ALTER TABLE registro_envio_email DROP COLUMN template;

ALTER TABLE registro_envio_email DROP CONSTRAINT ck_registro_envio_email_situacao;
UPDATE registro_envio_email SET situacao = 'FALHA', erro = 'Registro anterior à V2 sem envio concluído'
 WHERE situacao = 'PENDENTE';
ALTER TABLE registro_envio_email ADD CONSTRAINT ck_registro_envio_email_situacao
    CHECK (situacao IN ('ENVIADO', 'DESABILITADO', 'FALHA'));
