package volvet.educahub.identidade.email;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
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
import volvet.educahub.identidade.convite.TipoConvite;
import volvet.educahub.identidade.email.EventosIdentidade.ConviteEmitido;
import volvet.educahub.identidade.email.EventosIdentidade.PapelConcedido;
import volvet.educahub.identidade.email.EventosIdentidade.RedefinicaoSolicitada;
import volvet.educahub.identidade.email.EventosIdentidade.SenhaAlterada;
import volvet.educahub.identidade.usuario.Papel;

/**
 * E-mails de identidade, enviados fora da requisição e só depois do commit (padrão Hub/CheckADV).
 *
 * Desenvolvimento: com o envio desligado (educahub.email.habilitado=false) e as ferramentas de dev
 * ligadas (educahub.dev.ferramentas=true, só no perfil dev), o link é escrito no log para dar para
 * testar sem SMTP. Em produção o link nunca vai para o log.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailsIdentidade {

	private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
	private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");

	private final EmailService emailService;
	private final RenderizadorEmail renderizador;
	private final AplicacaoProperties aplicacao;
	private final EducahubProperties props;

	@Async("emailTaskExecutor")
	@TransactionalEventListener
	public void conviteEmitido(ConviteEmitido evento) {
		if (evento.tipo() == TipoConvite.ALUNO) {
			conviteDeAluno(evento);
			return;
		}
		String link = link("/convite/{token}", evento.token());
		String papel = evento.tipo() == TipoConvite.ADMIN_INICIAL ? "administrador" : "professor";
		String validade = formatar(evento.expiraEm());
		String saudacao = saudacao(evento.nome());
		String texto = """
				%s

				Você foi convidado(a) para acessar o EducaHub como %s.
				Para criar sua conta, abra o link abaixo e defina sua senha:

				%s

				O link vale até %s e pode ser usado uma única vez.
				Se você não esperava este convite, ignore este e-mail.
				""".formatted(saudacao, papel, link, validade);
		Map<String, Object> variaveis = new HashMap<>();
		variaveis.put("saudacao", saudacao);
		variaveis.put("papel", papel);
		variaveis.put("link", link);
		variaveis.put("validade", validade);
		enviar(evento.email(), "Seu Convite para o EducaHub", texto, "email/convite", variaveis, link);
	}

	/** Convite para turma: conta nova (cadastro) ou conta existente (entrar e confirmar). */
	private void conviteDeAluno(ConviteEmitido evento) {
		String link = link("/convite/{token}", evento.token());
		String validade = formatar(evento.expiraEm());
		String saudacao = saudacao(evento.nome());
		String acao = evento.contaExistente()
				? "Você já tem conta no EducaHub. Abra o link, entre com seu e-mail e senha e confirme o pedido de matrícula:"
				: "Para criar sua conta e pedir a matrícula, abra o link abaixo e defina sua senha:";
		String texto = """
				%s

				Você recebeu um convite para a turma "%s" no EducaHub.
				%s

				%s

				O link vale até %s e pode ser usado uma única vez. A matrícula ainda passa pela aprovação do professor.
				Se você não esperava este convite, ignore este e-mail.
				""".formatted(saudacao, evento.turma(), acao, link, validade);
		Map<String, Object> variaveis = new HashMap<>();
		variaveis.put("saudacao", saudacao);
		variaveis.put("turma", evento.turma());
		variaveis.put("contaExistente", evento.contaExistente());
		variaveis.put("link", link);
		variaveis.put("validade", validade);
		enviar(evento.email(), "Convite para a Turma " + evento.turma(), texto, "email/convite-turma", variaveis, link);
	}

	private static String saudacao(String nome) {
		return nome == null || nome.isBlank() ? "Olá!" : "Olá, " + nome + "!";
	}

	@Async("emailTaskExecutor")
	@TransactionalEventListener
	public void papelConcedido(PapelConcedido evento) {
		String papel = evento.papel() == Papel.ADMIN ? "administrador" : "professor";
		String link = aplicacao.getUrlPublica().toString();
		String texto = """
				Olá, %s!

				Sua conta no EducaHub agora também tem acesso como %s.
				Entre normalmente com seu e-mail e senha: %s
				""".formatted(evento.nome(), papel, link);
		enviar(evento.email(), "Novo Acesso no EducaHub", texto, "email/papel-concedido",
				Map.of("nome", evento.nome(), "papel", papel, "link", link), null);
	}

	@Async("emailTaskExecutor")
	@TransactionalEventListener
	public void redefinicaoSolicitada(RedefinicaoSolicitada evento) {
		String link = link("/senha/redefinir/{token}", evento.token());
		String validade = formatar(evento.expiraEm());
		String texto = """
				Olá, %s!

				Recebemos um pedido para redefinir a senha da sua conta no EducaHub.
				Para criar uma senha nova, abra o link abaixo:

				%s

				O link vale até %s e pode ser usado uma única vez.
				Se não foi você, ignore este e-mail: sua senha continua a mesma.
				""".formatted(evento.nome(), link, validade);
		enviar(evento.email(), "Redefinição de Senha do EducaHub", texto, "email/redefinicao-senha",
				Map.of("nome", evento.nome(), "link", link, "validade", validade), link);
	}

	@Async("emailTaskExecutor")
	@TransactionalEventListener
	public void senhaAlterada(SenhaAlterada evento) {
		String texto = """
				Olá, %s!

				A senha da sua conta no EducaHub foi alterada agora.
				Se foi você, não precisa fazer nada. Se não foi, use "Esqueci minha senha" na tela de login
				e avise o administrador.
				""".formatted(evento.nome());
		enviar(evento.email(), "Sua Senha do EducaHub Foi Alterada", texto, "email/senha-alterada",
				Map.of("nome", evento.nome(), "link", link("/senha/esqueci", null)), null);
	}

	void enviar(String para, String assunto, String texto, String template, Map<String, Object> variaveis,
			String linkParaDev) {
		try {
			String html = renderizador.html(template, variaveis);
			ResultadoEnvioEmail resultado = emailService.enviar(new MensagemEmail(para, assunto, texto, html));
			if (resultado == ResultadoEnvioEmail.DESABILITADO && linkParaDev != null && ferramentasDev()) {
				log.warn("[DEV] E-mail desligado. Link para {}: {}", MascaraEmail.mascarar(para), linkParaDev);
			}
		} catch (RuntimeException ex) {
			// O registro da falha já foi gravado pelo EmailService; aqui só não deixamos a exceção sumir.
			log.error("Falha ao enviar \"{}\" para {}: {}", assunto, MascaraEmail.mascarar(para), ex.getMessage());
		}
	}

	private boolean ferramentasDev() {
		return props.dev() != null && props.dev().ferramentas();
	}

	String link(String caminho, String token) {
		var builder = UriComponentsBuilder.fromUri(aplicacao.getUrlPublica()).path(caminho);
		return (token == null ? builder.build() : builder.buildAndExpand(token)).toUriString();
	}

	static String formatar(Instant instante) {
		return DATA_HORA.format(instante.atZone(FUSO));
	}
}
