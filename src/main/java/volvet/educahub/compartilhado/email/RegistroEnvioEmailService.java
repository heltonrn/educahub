package volvet.educahub.compartilhado.email;

import java.time.Clock;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Implementação principal de EmailService: envia pelo SMTP e registra cada tentativa em
 * registro_envio_email (especificação, seção 11.1). O registro é gravado numa transação própria,
 * para sobreviver mesmo se a transação de quem chamou for desfeita.
 *
 * O corpo do e-mail NÃO é gravado: ele pode conter links de convite e de redefinição de senha.
 */
@Primary
@Service
public class RegistroEnvioEmailService implements EmailService {

	private static final int TAMANHO_MAXIMO_ERRO = 2000;

	private final SmtpEmailService smtp;
	private final RegistroEnvioEmailRepository registros;
	private final TransactionTemplate novaTransacao;
	private final Clock clock;

	public RegistroEnvioEmailService(SmtpEmailService smtp, RegistroEnvioEmailRepository registros,
			PlatformTransactionManager transactionManager, Clock clock) {
		this.smtp = smtp;
		this.registros = registros;
		this.novaTransacao = new TransactionTemplate(transactionManager);
		this.novaTransacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		this.clock = clock;
	}

	@Override
	public ResultadoEnvioEmail enviar(MensagemEmail mensagem) {
		try {
			ResultadoEnvioEmail resultado = smtp.enviar(mensagem);
			registrar(resultado == ResultadoEnvioEmail.ENVIADO
					? RegistroEnvioEmail.enviado(mensagem.destinatario(), mensagem.assunto(), clock.instant())
					: RegistroEnvioEmail.desabilitado(mensagem.destinatario(), mensagem.assunto()));
			return resultado;
		} catch (EmailEnvioException ex) {
			registrar(RegistroEnvioEmail.falha(mensagem.destinatario(), mensagem.assunto(), resumir(ex.getMessage())));
			throw ex;
		}
	}

	private void registrar(RegistroEnvioEmail registro) {
		novaTransacao.executeWithoutResult(status -> registros.save(registro));
	}

	private static String resumir(String mensagem) {
		if (mensagem == null) {
			return null;
		}
		return mensagem.length() > TAMANHO_MAXIMO_ERRO ? mensagem.substring(0, TAMANHO_MAXIMO_ERRO) : mensagem;
	}
}
