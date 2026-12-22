package volvet.educahub.turma;

import java.util.HashMap;
import java.util.Map;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.UriComponentsBuilder;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import volvet.educahub.compartilhado.config.AplicacaoProperties;
import volvet.educahub.compartilhado.config.EducahubProperties;
import volvet.educahub.compartilhado.email.EmailService;
import volvet.educahub.compartilhado.email.MascaraEmail;
import volvet.educahub.compartilhado.email.MensagemEmail;
import volvet.educahub.compartilhado.email.RenderizadorEmail;
import volvet.educahub.compartilhado.email.ResultadoEnvioEmail;
import volvet.educahub.turma.EventosTurma.LinkUsadoPorQuemTemConta;
import volvet.educahub.turma.EventosTurma.MatriculaDecidida;
import volvet.educahub.turma.EventosTurma.SaidaVoluntaria;

/**
 * E-mails de turma (Fase 2: só e-mail; a caixa de notificações chega depois). Enviados fora da
 * requisição e só depois do commit, como os de identidade.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailsTurma {

	private final EmailService emailService;
	private final RenderizadorEmail renderizador;
	private final AplicacaoProperties aplicacao;
	private final EducahubProperties props;

	@Async("emailTaskExecutor")
	@TransactionalEventListener
	public void matriculaDecidida(MatriculaDecidida evento) {
		String link = link("/");
		String resultado = evento.aprovada() ? "aprovada" : "recusada";
		String detalhe = evento.aprovada()
				? "Você já pode acessar a turma no EducaHub: " + link
				: (evento.motivo() == null ? "O professor não informou um motivo." : "Motivo informado: " + evento.motivo());
		String texto = """
				Olá, %s!

				Sua solicitação de matrícula na turma "%s" foi %s.
				%s
				""".formatted(evento.nome(), evento.turma(), resultado, detalhe);
		Map<String, Object> variaveis = new HashMap<>();
		variaveis.put("nome", evento.nome());
		variaveis.put("turma", evento.turma());
		variaveis.put("aprovada", evento.aprovada());
		variaveis.put("motivo", evento.motivo());
		variaveis.put("link", link);
		enviar(evento.email(), (evento.aprovada() ? "Matrícula Aprovada: " : "Matrícula Recusada: ") + evento.turma(), texto, "email/matricula-decidida",
				variaveis, null);
	}

	@Async("emailTaskExecutor")
	@TransactionalEventListener
	public void saidaVoluntaria(SaidaVoluntaria evento) {
		String texto = """
				Olá, %s!

				%s saiu da turma "%s".
				Justificativa: %s
				""".formatted(evento.nomeProfessor(), evento.nomeAluno(), evento.turma(), evento.justificativa());
		enviar(evento.emailProfessor(), "Saída da Turma " + evento.turma(), texto, "email/saida-voluntaria",
				Map.of("nome", evento.nomeProfessor(), "aluno", evento.nomeAluno(), "turma", evento.turma(),
						"justificativa", evento.justificativa()), null);
	}

	@Async("emailTaskExecutor")
	@TransactionalEventListener
	public void linkUsadoPorQuemTemConta(LinkUsadoPorQuemTemConta evento) {
		String link = UriComponentsBuilder.fromUri(aplicacao.getUrlPublica()).path("/t/{token}")
				.buildAndExpand(evento.token()).toUriString();
		String texto = """
				Olá, %s!

				Recebemos um pedido para entrar na turma "%s" com este e-mail, que já tem conta no EducaHub.
				Para pedir a matrícula, abra o link da turma, entre com seu e-mail e senha e confirme:

				%s

				Se não foi você, ignore este e-mail.
				""".formatted(evento.nome(), evento.turma(), link);
		enviar(evento.email(), "Entrar na Turma " + evento.turma(), texto, "email/link-conta-existente",
				Map.of("nome", evento.nome(), "turma", evento.turma(), "link", link), link);
	}

	private void enviar(String para, String assunto, String texto, String template, Map<String, Object> variaveis,
			String linkParaDev) {
		try {
			String html = renderizador.html(template, variaveis);
			ResultadoEnvioEmail resultado = emailService.enviar(new MensagemEmail(para, assunto, texto, html));
			if (resultado == ResultadoEnvioEmail.DESABILITADO && linkParaDev != null && props.dev() != null
					&& props.dev().ferramentas()) {
				log.warn("[DEV] E-mail desligado. Link para {}: {}", MascaraEmail.mascarar(para), linkParaDev);
			}
		} catch (RuntimeException ex) {
			log.error("Falha ao enviar \"{}\" para {}: {}", assunto, MascaraEmail.mascarar(para), ex.getMessage());
		}
	}

	private String link(String caminho) {
		return UriComponentsBuilder.fromUri(aplicacao.getUrlPublica()).path(caminho).build().toUriString();
	}
}
