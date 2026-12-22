package volvet.educahub.turma;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.Email;
import volvet.educahub.identidade.convite.ConviteService;
import volvet.educahub.identidade.convite.OrigemIngresso;
import volvet.educahub.identidade.usuario.MotivoDesativacao;
import volvet.educahub.identidade.usuario.UsuarioRepository;
import volvet.educahub.turma.EventosTurma.LinkUsadoPorQuemTemConta;
import volvet.educahub.turma.LinkTurmaService.LinkValido;

/**
 * Formas de ingresso em turma regular (especificação 7.2). Todas terminam em solicitação pendente.
 *
 * 1. Convite individual do professor (também usado como "cadastro direto").
 * 2. Link da turma: quem está logado solicita na hora; quem não está informa nome e e-mail e recebe
 *    um link de confirmação (sem conta: cria a conta; com conta: é orientado a entrar).
 */
@Service
@RequiredArgsConstructor
public class IngressoService {

	private final TurmaService turmas;
	private final LinkTurmaService links;
	private final MatriculaService matriculas;
	private final ConviteService convites;
	private final UsuarioRepository usuarios;
	private final ApplicationEventPublisher eventos;
	private final Clock clock;

	/** Último aviso "você já tem conta" por e-mail e turma, para não virar disparador de e-mails. */
	private final Map<String, Instant> ultimosAvisos = new ConcurrentHashMap<>();
	private static final Duration INTERVALO_AVISO = Duration.ofMinutes(10);

	@Transactional
	public void convidar(Long turmaId, Long professorId, String nome, String email) {
		Turma turma = turmas.ativaDaEquipe(turmaId, professorId);
		if (nome == null || nome.isBlank()) {
			throw new RegraNegocioException("Informe o nome do aluno.");
		}
		String normalizado = Email.normalizar(email);
		usuarios.findByEmail(normalizado).ifPresent(usuario -> {
			if (usuario.getId().equals(turma.getProfessorId())) {
				throw new RegraNegocioException("Este é o seu próprio e-mail.");
			}
			if (!usuario.isAtivo() && usuario.getMotivoDesativacao() == MotivoDesativacao.ADMINISTRATIVA) {
				throw new RegraNegocioException("Esta conta foi desativada pela administração da plataforma e não pode receber convites.");
			}
			if (turma.isComplementar() && matriculas.bloqueado(turmaId, usuario.getId())) {
				throw new RegraNegocioException("Esta pessoa está bloqueada nesta turma. Retire o bloqueio antes de convidar.");
			}
			if (matriculas.temMatriculaEmAndamento(turmaId, usuario.getId())) {
				throw new RegraNegocioException("Este aluno já participa da turma ou tem solicitação pendente.");
			}
		});
		convites.convidarAluno(turmaId, turma.getNome(), nome, normalizado, OrigemIngresso.CONVITE);
	}

	/** Link usado por quem já está logado: vira solicitação pendente na hora. */
	@Transactional
	public Matricula solicitarPeloLink(String token, Long usuarioId) {
		LinkValido valido = links.resolver(token).orElseThrow(LinkInvalidoException::new);
		return matriculas.solicitar(valido.turma().getId(), usuarioId, OrigemIngresso.LINK);
	}

	/**
	 * Link usado sem login. A resposta na tela é sempre a mesma, exista conta ou não; o e-mail é
	 * que muda (confirmação de cadastro ou orientação para entrar).
	 */
	@Transactional
	public void pedirPeloLinkSemLogin(String token, String nome, String email) {
		LinkValido valido = links.resolver(token).orElseThrow(LinkInvalidoException::new);
		String normalizado = Email.normalizar(email);
		if (!Email.valido(normalizado)) {
			throw new RegraNegocioException("Informe um e-mail válido.");
		}
		if (nome == null || nome.isBlank()) {
			throw new RegraNegocioException("Informe seu nome.");
		}
		var existente = usuarios.findByEmail(normalizado);
		if (existente.isPresent()) {
			if (!podeAvisar(normalizado + "|" + valido.turma().getId())) {
				return;
			}
			eventos.publishEvent(new LinkUsadoPorQuemTemConta(normalizado, existente.get().getNome(),
					valido.turma().getNome(), token));
			return;
		}
		convites.convidarAluno(valido.turma().getId(), valido.turma().getNome(), nome, normalizado, OrigemIngresso.LINK);
	}

	private boolean podeAvisar(String chave) {
		Instant agora = clock.instant();
		if (ultimosAvisos.size() > 10_000) {
			ultimosAvisos.values().removeIf(quando -> quando.plus(INTERVALO_AVISO).isBefore(agora));
		}
		Instant anterior = ultimosAvisos.get(chave);
		if (anterior != null && anterior.plus(INTERVALO_AVISO).isAfter(agora)) {
			return false;
		}
		ultimosAvisos.put(chave, agora);
		return true;
	}

	public static class LinkInvalidoException extends RuntimeException {
		public LinkInvalidoException() {
			super("Link da turma inválido, vencido ou esgotado.");
		}
	}
}
