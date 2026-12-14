package volvet.educahub.compartilhado.email;

import java.io.UnsupportedEncodingException;
import java.util.Properties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * Envio por SMTP (servidor configurado em spring.mail.*), no mesmo desenho do Hub e do CheckADV.
 *
 * Cada tentativa deixa no log o destinatário MASCARADO (dado pessoal - LGPD), o assunto e o
 * resultado; na falha, a causa raiz (ex.: autenticação recusada, porta bloqueada, tempo esgotado).
 *
 * Não é usado diretamente: RegistroEnvioEmailService (a implementação principal) chama este
 * serviço e registra o resultado.
 */
@Service
public class SmtpEmailService implements EmailService {

	private static final Logger LOGGER = LoggerFactory.getLogger(SmtpEmailService.class);

	private final JavaMailSender mailSender;
	private final EmailProperties properties;

	public SmtpEmailService(JavaMailSender mailSender, EmailProperties properties) {
		this.mailSender = mailSender;
		this.properties = properties;
	}

	@Override
	public ResultadoEnvioEmail enviar(MensagemEmail mensagem) {
		String para = MascaraEmail.mascarar(mensagem.destinatario());

		if (!properties.isHabilitado()) {
			LOGGER.warn("E-mail NÃO enviado: envio desabilitado (educahub.email.habilitado=false). para={}, assunto={}",
					para, mensagem.assunto());
			return ResultadoEnvioEmail.DESABILITADO;
		}

		long inicio = System.currentTimeMillis();
		LOGGER.info("Tentativa de envio de e-mail: para={}, assunto={}", para, mensagem.assunto());
		try {
			registrarConfiguracaoEfetiva();
			MimeMessage mimeMessage = mailSender.createMimeMessage();
			MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
			helper.setFrom(properties.getRemetente(), properties.getNomeRemetente());
			helper.setTo(mensagem.destinatario());
			if (mensagem.responderPara() != null && !mensagem.responderPara().isBlank()) {
				helper.setReplyTo(mensagem.responderPara());
			}
			helper.setSubject(mensagem.assunto());
			helper.setText(mensagem.conteudoTexto(), mensagem.conteudoHtml());
			mailSender.send(mimeMessage);
			LOGGER.info("E-mail enviado: para={}, assunto={}, {} ms", para, mensagem.assunto(),
					System.currentTimeMillis() - inicio);
			return ResultadoEnvioEmail.ENVIADO;
		} catch (MessagingException | MailException | UnsupportedEncodingException ex) {
			String causa = causaRaiz(ex);
			LOGGER.error("Falha no envio de e-mail: para={}, assunto={}, {} ms, causa={}", para, mensagem.assunto(),
					System.currentTimeMillis() - inicio, causa, ex);
			throw new EmailEnvioException("Não foi possível enviar o e-mail para " + para + ": " + causa, ex);
		}
	}

	/** A última exceção da cadeia costuma dizer o motivo real (ex.: "535 Authentication failed"). */
	static String causaRaiz(Throwable ex) {
		Throwable atual = ex;
		while (atual.getCause() != null && atual.getCause() != atual) {
			atual = atual.getCause();
		}
		return atual.getClass().getSimpleName() + (atual.getMessage() == null ? "" : ": " + atual.getMessage().strip());
	}

	private void registrarConfiguracaoEfetiva() {
		if (!(mailSender instanceof JavaMailSenderImpl smtp)) {
			LOGGER.info("Iniciando envio por implementação SMTP personalizada.");
			return;
		}
		Properties propriedades = smtp.getJavaMailProperties();
		LOGGER.info("Iniciando envio SMTP host={}, porta={}, ssl={}, starttls={}", smtp.getHost(), smtp.getPort(),
				propriedades.getProperty("mail.smtp.ssl.enable", "false"),
				propriedades.getProperty("mail.smtp.starttls.enable", "false"));
	}
}
