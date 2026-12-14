package volvet.educahub.compartilhado.email;

/**
 * Envio de e-mail do EducaHub (mesmo contrato do Hub e do CheckADV). Toda funcionalidade que
 * precisar mandar e-mail usa esta interface, nunca o JavaMailSender direto.
 *
 * Convenção para envio fora da requisição: publicar um evento e tratá-lo com
 * {@code @Async("emailTaskExecutor")} + {@code @TransactionalEventListener} (padrão AFTER_COMMIT),
 * para que nada seja enviado se a gravação for desfeita. Ver
 * {@link volvet.educahub.compartilhado.config.AsyncConfig}.
 *
 * A implementação principal registra cada tentativa em registro_envio_email (especificação, 11.1).
 */
public interface EmailService {

	/**
	 * Envia a mensagem.
	 *
	 * @return ENVIADO, ou DESABILITADO quando o envio está desligado na configuração
	 *         (educahub.email.habilitado=false)
	 * @throws EmailEnvioException quando o servidor de e-mail recusa ou não responde
	 */
	ResultadoEnvioEmail enviar(MensagemEmail mensagem);
}
