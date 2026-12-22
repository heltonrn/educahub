package volvet.educahub.identidade.convite;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import volvet.educahub.compartilhado.email.MascaraEmail;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.Email;
import volvet.educahub.identidade.PoliticaSenha;
import volvet.educahub.identidade.TokenSeguro;
import volvet.educahub.identidade.email.EventosIdentidade.ConviteEmitido;
import volvet.educahub.identidade.email.EventosIdentidade.PapelConcedido;
import volvet.educahub.identidade.usuario.ContaService;
import volvet.educahub.identidade.usuario.MotivoDesativacao;
import volvet.educahub.identidade.usuario.Usuario;
import volvet.educahub.identidade.usuario.UsuarioRepository;
import volvet.educahub.identidade.usuario.UsuarioService;

/**
 * Convites: nenhuma conta nasce sem convite (decisão de 14/12).
 *
 * Regras:
 * - validade de 7 dias e uso único;
 * - no máximo um convite em aberto por e-mail e tipo;
 * - reenviar revoga o anterior e gera um link novo;
 * - se o e-mail já tem conta, o papel é acrescentado a ela e a pessoa recebe um aviso, sem convite.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConviteService {

	public static final Duration VALIDADE = Duration.ofDays(7);
	static final Duration INTERVALO_MINIMO_REENVIO = Duration.ofMinutes(10);
	private static final int TAMANHO_MAXIMO_NOME = 150;

	private final ConviteRepository convites;
	private final UsuarioRepository usuarios;
	private final UsuarioService usuarioService;
	private final ContaService contas;
	private final ApplicationEventPublisher eventos;
	private final Clock clock;

	/** Resultado de um pedido de convite: convite enviado ou papel concedido a uma conta existente. */
	public enum Resultado {
		CONVITE_ENVIADO, PAPEL_CONCEDIDO
	}

	@Transactional
	public Resultado convidarProfessor(String nome, String email) {
		String normalizado = Email.normalizar(email);
		if (!Email.valido(normalizado)) {
			throw new RegraNegocioException("Informe um e-mail válido.");
		}
		String nomeLimpo = nome == null ? "" : nome.strip();
		if (nomeLimpo.isEmpty() || nomeLimpo.length() > TAMANHO_MAXIMO_NOME) {
			throw new RegraNegocioException("Informe o nome do professor (até 150 caracteres).");
		}
		return convidar(TipoConvite.PROFESSOR, normalizado, nomeLimpo, true);
	}

	/**
	 * Primeiro ADMIN. Idempotente: não faz nada se já existe ADMIN ou se já há convite em aberto
	 * dentro do prazo. Um convite vencido é revogado e substituído.
	 */
	@Transactional
	public void garantirConviteAdminInicial(String email) {
		String normalizado = Email.normalizar(email);
		if (normalizado.isEmpty() || usuarios.existeComPapel(TipoConvite.ADMIN_INICIAL.getPapel())) {
			return;
		}
		if (!Email.valido(normalizado)) {
			log.warn("educahub.admin.email inválido: convite do primeiro ADMIN não foi criado.");
			return;
		}
		Optional<Convite> aberto = convites.buscarEmAberto(normalizado, TipoConvite.ADMIN_INICIAL);
		if (aberto.isPresent() && aberto.get().situacao(clock.instant()) == SituacaoConvite.PENDENTE) {
			log.info("Convite do primeiro ADMIN já pendente para {}.", MascaraEmail.mascarar(normalizado));
			return;
		}
		convidar(TipoConvite.ADMIN_INICIAL, normalizado, null, false);
		log.info("Convite do primeiro ADMIN criado para {}.", MascaraEmail.mascarar(normalizado));
	}

	private Resultado convidar(TipoConvite tipo, String email, String nome, boolean recusarSeAberto) {
		Optional<Usuario> existente = usuarios.findByEmail(email);
		if (existente.isPresent()) {
			Usuario usuario = existente.get();
			if (usuario.temPapel(tipo.getPapel())) {
				throw new RegraNegocioException("Este e-mail já tem acesso como " + tipo.getDescricao() + ".");
			}
			usuario.concederPapel(tipo.getPapel());
			usuarios.save(usuario);
			eventos.publishEvent(new PapelConcedido(usuario.getEmail(), usuario.getNome(), tipo.getPapel()));
			return Resultado.PAPEL_CONCEDIDO;
		}
		Optional<Convite> aberto = convites.buscarEmAberto(email, tipo);
		if (aberto.isPresent()) {
			Convite anterior = aberto.get();
			if (recusarSeAberto && anterior.situacao(clock.instant()) == SituacaoConvite.PENDENTE) {
				throw new RegraNegocioException("Já existe um convite pendente para este e-mail. Use \"Reenviar\".");
			}
			anterior.revogar(clock.instant());
			convites.saveAndFlush(anterior);
		}
		emitir(tipo, email, nome);
		return Resultado.CONVITE_ENVIADO;
	}

	private void emitir(TipoConvite tipo, String email, String nome) {
		String token = TokenSeguro.gerar();
		Instant expiraEm = clock.instant().plus(VALIDADE);
		convites.save(Convite.novo(tipo, email, nome, token, expiraEm));
		eventos.publishEvent(new ConviteEmitido(email, nome, tipo, token, expiraEm));
	}

	/**
	 * Convite de aluno para turma regular. Usado pelo professor (convite individual ou cadastro
	 * direto) e pela confirmação de e-mail de quem chegou pelo link da turma. As regras da turma
	 * (turma ativa, aluno já matriculado) são verificadas antes, no módulo de turmas.
	 *
	 * Um convite em aberto para o mesmo e-mail e turma é substituído. Pelo link, se o anterior tem
	 * menos de 10 minutos, nada é enviado (evita usar o formulário para disparar e-mails em série).
	 */
	@Transactional
	public void convidarAluno(Long turmaId, String nomeTurma, String nome, String email, OrigemIngresso origem) {
		String normalizado = Email.normalizar(email);
		if (!Email.valido(normalizado)) {
			throw new RegraNegocioException("Informe um e-mail válido.");
		}
		String nomeLimpo = nome == null ? "" : nome.strip();
		if (nomeLimpo.length() > TAMANHO_MAXIMO_NOME) {
			throw new RegraNegocioException("O nome pode ter até 150 caracteres.");
		}
		Optional<Convite> aberto = convites.buscarAbertoDeAluno(normalizado, turmaId);
		if (aberto.isPresent()) {
			Convite anterior = aberto.get();
			if (origem == OrigemIngresso.LINK
					&& anterior.getCriadoEm().plus(INTERVALO_MINIMO_REENVIO).isAfter(clock.instant())) {
				return;
			}
			anterior.revogar(clock.instant());
			convites.saveAndFlush(anterior);
		}
		String token = TokenSeguro.gerar();
		Instant expiraEm = clock.instant().plus(VALIDADE);
		convites.save(Convite.deAluno(turmaId, origem, normalizado, nomeLimpo, token, expiraEm));
		eventos.publishEvent(new ConviteEmitido(normalizado, nomeLimpo.isEmpty() ? null : nomeLimpo, TipoConvite.ALUNO,
				token, expiraEm, nomeTurma, usuarios.existsByEmail(normalizado)));
	}

	/** Convites de aluno da turma, do mais novo para o mais antigo. */
	@Transactional(readOnly = true)
	public List<Convite> listarDaTurma(Long turmaId) {
		return convites.listarDaTurma(turmaId);
	}

	/** Usado no encerramento da turma: nenhum convite dela continua valendo. */
	@Transactional
	public void revogarConvitesDaTurma(Long turmaId) {
		convites.revogarAbertosDaTurma(turmaId, clock.instant());
	}

	@Transactional(readOnly = true)
	public String nomeDaTurma(Convite convite) {
		return convite.getTurmaId() == null ? null : convites.nomeDaTurma(convite.getTurmaId()).orElse(null);
	}

	/** O e-mail do convite já tem conta? (a tela de aceite muda: login em vez de cadastro) */
	@Transactional(readOnly = true)
	public boolean contaExiste(Convite convite) {
		return usuarios.existsByEmail(convite.getEmail());
	}

	/**
	 * Convite de aluno para quem já tem conta: a pessoa entra com a própria conta e confirma. O
	 * e-mail logado precisa ser o do convite.
	 */
	@Transactional
	public void confirmarComConta(String token, Long usuarioId) {
		Convite convite = buscarPendente(token).orElseThrow(LinkInvalidoException::new);
		Usuario usuario = usuarios.findById(usuarioId).orElseThrow(LinkInvalidoException::new);
		if (convite.getTipo() != TipoConvite.ALUNO || !convite.getEmail().equals(usuario.getEmail())) {
			throw new RegraNegocioException("Este convite foi enviado para outro e-mail.");
		}
		convite.marcarUsado(usuario.getId(), clock.instant());
		convites.save(convite);
		eventos.publishEvent(new ConviteAlunoAceito(convite.getTurmaId(), usuario.getId(), convite.getOrigem()));
	}

	/**
	 * Conta desativada pela própria pessoa volta pelo convite de um professor (especificação 4.4):
	 * confirma a identidade com a senha, reativa a mesma conta e segue o ingresso normal na turma.
	 */
	@Transactional
	public void reativarEConfirmar(String token, String senha) {
		Convite convite = buscarPendente(token).orElseThrow(LinkInvalidoException::new);
		if (convite.getTipo() != TipoConvite.ALUNO) {
			throw new LinkInvalidoException();
		}
		Usuario usuario = contas.reativarPorConvite(convite.getEmail(), senha);
		convite.marcarUsado(usuario.getId(), clock.instant());
		convites.save(convite);
		eventos.publishEvent(new ConviteAlunoAceito(convite.getTurmaId(), usuario.getId(), convite.getOrigem()));
	}

	/** A conta do convite existe e foi desativada pela própria pessoa? (a tela pede a senha para reativar) */
	@Transactional(readOnly = true)
	public boolean contaParaReativar(Convite convite) {
		return usuarios.findByEmail(convite.getEmail())
				.filter(u -> !u.isAtivo() && u.getMotivoDesativacao() == MotivoDesativacao.VOLUNTARIA).isPresent();
	}

	/** Revoga o convite em aberto e manda um link novo, com nova validade. */
	@Transactional
	public void reenviar(Long id) {
		Convite convite = buscar(id);
		if (!convite.emAberto()) {
			throw new RegraNegocioException("Só é possível reenviar convites que ainda não foram aceitos nem revogados.");
		}
		if (convite.getTipo() == TipoConvite.ALUNO) {
			throw new RegraNegocioException("Convites de aluno são reenviados pela própria turma.");
		}
		convite.revogar(clock.instant());
		convites.saveAndFlush(convite);
		emitir(convite.getTipo(), convite.getEmail(), convite.getNomeSugerido());
	}

	/** Revoga um convite de aluno, conferindo que ele é da turma informada. */
	@Transactional
	public void revogarDeAluno(Long id, Long turmaId) {
		Convite convite = buscar(id);
		if (!turmaId.equals(convite.getTurmaId())) {
			throw new RegraNegocioException("Convite não encontrado.");
		}
		revogar(id);
	}

	@Transactional
	public void revogar(Long id) {
		Convite convite = buscar(id);
		if (!convite.emAberto()) {
			throw new RegraNegocioException("Este convite já foi aceito ou revogado.");
		}
		convite.revogar(clock.instant());
		convites.save(convite);
	}

	@Transactional(readOnly = true)
	public List<Convite> listar() {
		return convites.listarDaPlataforma();
	}

	/** Convite pendente para o token, ou vazio se o link não vale (sem dizer o motivo). */
	@Transactional(readOnly = true)
	public Optional<Convite> buscarPendente(String token) {
		if (!TokenSeguro.formatoValido(token)) {
			return Optional.empty();
		}
		return convites.findByTokenHash(TokenSeguro.hash(token))
				.filter(c -> c.situacao(clock.instant()) == SituacaoConvite.PENDENTE);
	}

	/** Cria a conta com o papel do convite e marca o convite como usado, na mesma transação. */
	@Transactional
	public Usuario aceitar(String token, String nome, String senha, String confirmacao) {
		Convite convite = buscarPendente(token)
				.orElseThrow(() -> new LinkInvalidoException());
		String nomeLimpo = nome == null ? "" : nome.strip();
		if (nomeLimpo.isEmpty() || nomeLimpo.length() > TAMANHO_MAXIMO_NOME) {
			throw new RegraNegocioException("Informe seu nome (até 150 caracteres).");
		}
		PoliticaSenha.validar(senha, confirmacao);
		if (usuarios.existsByEmail(convite.getEmail())) {
			throw new LinkInvalidoException();
		}
		Usuario usuario = usuarios.save(Usuario.novo(nomeLimpo, convite.getEmail(),
				usuarioService.codificarSenha(senha), convite.getTipo().getPapel()));
		convite.marcarUsado(usuario.getId(), clock.instant());
		convites.save(convite);
		if (convite.getTipo() == TipoConvite.ALUNO) {
			eventos.publishEvent(new ConviteAlunoAceito(convite.getTurmaId(), usuario.getId(), convite.getOrigem()));
		}
		return usuario;
	}

	private Convite buscar(Long id) {
		return convites.findById(id).orElseThrow(() -> new RegraNegocioException("Convite não encontrado."));
	}

	/** Link de convite que não vale mais. A tela mostra uma mensagem única, sem detalhar o motivo. */
	public static class LinkInvalidoException extends RuntimeException {
		public LinkInvalidoException() {
			super("Link de convite inválido ou vencido.");
		}
	}
}
