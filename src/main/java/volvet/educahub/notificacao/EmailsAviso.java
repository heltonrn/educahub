package volvet.educahub.notificacao;

import java.util.HashMap;
import java.util.Map;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.UriComponentsBuilder;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import volvet.educahub.compartilhado.config.AplicacaoProperties;
import volvet.educahub.compartilhado.email.EmailService;
import volvet.educahub.compartilhado.email.MascaraEmail;
import volvet.educahub.compartilhado.email.MensagemEmail;
import volvet.educahub.compartilhado.email.RenderizadorEmail;
import volvet.educahub.notificacao.AvisosTurma.Destinatario;
import volvet.educahub.notificacao.AvisosTurma.EmailAviso;

/** E-mails de aviso (material, simulado, fórum...): um por destinatário, fora da requisição e depois do commit. */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailsAviso {

	private final EmailService emailService;
	private final RenderizadorEmail renderizador;
	private final AplicacaoProperties aplicacao;

	@Async("emailTaskExecutor")
	@TransactionalEventListener
	public void enviar(EmailAviso aviso) {
		String link = aviso.link() == null ? null
				: UriComponentsBuilder.fromUri(aplicacao.getUrlPublica()).path(aviso.link()).build().toUriString();
		for (Destinatario d : aviso.destinatarios()) {
			try {
				Map<String, Object> variaveis = new HashMap<>();
				variaveis.put("titulo", aviso.assunto());
				variaveis.put("nome", d.nome());
				variaveis.put("texto", aviso.texto());
				variaveis.put("link", link);
				String texto = "Olá, " + d.nome() + "!\n\n" + (aviso.texto() == null ? "" : aviso.texto() + "\n\n")
						+ (link == null ? "" : "Abra no EducaHub: " + link + "\n");
				emailService.enviar(new MensagemEmail(d.email(), aviso.assunto(), texto,
						renderizador.html("email/aviso", variaveis)));
			} catch (RuntimeException ex) {
				log.error("Falha ao enviar \"{}\" para {}: {}", aviso.assunto(), MascaraEmail.mascarar(d.email()), ex.getMessage());
			}
		}
	}
}
