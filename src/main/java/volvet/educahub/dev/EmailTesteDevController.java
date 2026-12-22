package volvet.educahub.dev;

import java.time.Clock;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import volvet.educahub.compartilhado.email.EmailEnvioException;
import volvet.educahub.compartilhado.email.EmailProperties;
import volvet.educahub.compartilhado.email.EmailService;
import volvet.educahub.compartilhado.email.MensagemEmail;
import volvet.educahub.compartilhado.email.RenderizadorEmail;
import volvet.educahub.compartilhado.email.ResultadoEnvioEmail;

/**
 * Ferramenta de desenvolvimento (mesmo desenho do CheckADV): manda um e-mail de teste para o
 * PRÓPRIO usuário logado e mostra o resultado (enviado, desabilitado ou a causa da falha).
 *
 * Só existe com educahub.dev.ferramentas=true; em produção a propriedade fica ausente e a rota
 * responde 404. O destinatário é sempre quem está logado (sem campo livre).
 *
 * O envio aqui é síncrono de propósito: o objetivo é ver o resultado na hora. Os fluxos reais
 * enviam fora da requisição (ver AsyncConfig).
 */
@Controller
@ConditionalOnProperty(name = "educahub.dev.ferramentas", havingValue = "true")
public class EmailTesteDevController {

	private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
	private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm:ss");

	private final EmailService emailService;
	private final RenderizadorEmail renderizador;
	private final EmailProperties emailProperties;
	private final JavaMailSender mailSender;
	private final Clock clock;

	public EmailTesteDevController(EmailService emailService, RenderizadorEmail renderizador,
			EmailProperties emailProperties, JavaMailSender mailSender, Clock clock) {
		this.emailService = emailService;
		this.renderizador = renderizador;
		this.emailProperties = emailProperties;
		this.mailSender = mailSender;
		this.clock = clock;
	}

	@GetMapping("/dev/email-teste")
	public String exibir(Authentication autenticacao, Model model) {
		model.addAttribute("destinatario", autenticacao.getName());
		model.addAttribute("habilitado", emailProperties.isHabilitado());
		model.addAttribute("remetente", emailProperties.getNomeRemetente() + " <" + emailProperties.getRemetente() + ">");
		if (mailSender instanceof JavaMailSenderImpl smtp) {
			model.addAttribute("servidor", smtp.getHost() + ":" + smtp.getPort());
		}
		return "dev/email-teste";
	}

	@PostMapping("/dev/email-teste")
	public String enviar(Authentication autenticacao, RedirectAttributes redirect) {
		String destinatario = autenticacao.getName();
		String enviadoEm = DATA_HORA.format(clock.instant().atZone(FUSO));

		String html = renderizador.html("email/teste", Map.of("nome", destinatario, "enviadoEm", enviadoEm));
		String texto = """
				Olá, %s

				Este é um e-mail de teste do EducaHub. Se ele chegou, o envio de e-mail está funcionando.
				Enviado em %s.
				""".formatted(destinatario, enviadoEm);

		try {
			ResultadoEnvioEmail resultado = emailService
					.enviar(new MensagemEmail(destinatario, "Teste de Envio — EducaHub", texto, html));
			redirect.addFlashAttribute("resultado", resultado.name());
		} catch (EmailEnvioException ex) {
			redirect.addFlashAttribute("resultado", "FALHOU");
			redirect.addFlashAttribute("causa", ex.getMessage());
		}
		return "redirect:/dev/email-teste";
	}
}
