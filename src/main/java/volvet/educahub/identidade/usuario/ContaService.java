package volvet.educahub.identidade.usuario;

import java.time.Clock;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.Email;

/**
 * Situação da conta (especificação 4.3, 4.4 e 12): desativação voluntária, desativação e
 * reativação pelo ADMIN e reativação por convite de professor. Desativar nunca apaga dados.
 */
@Service
@RequiredArgsConstructor
public class ContaService {

	public static final String CONFIRMACAO_DESATIVAR = "DESATIVAR";
	public static final int TAMANHO_PAGINA = 30;
	private static final int JUSTIFICATIVA_MINIMA = 10;

	private final UsuarioRepository usuarios;
	private final HistoricoContaRepository historico;
	private final PasswordEncoder passwordEncoder;
	private final PersistentTokenRepository lembrarDeMim;
	private final TentativasLogin tentativas;
	private final Clock clock;

	/** Filtro da lista de usuários do ADMIN. */
	public enum Grupo {
		TODOS, ADMIN, PROFESSOR, ALUNO
	}

	/** Usado a cada requisição: quem foi desativado perde o acesso na hora. */
	@Transactional(readOnly = true)
	public boolean ativa(Long usuarioId) {
		return usuarios.situacao(usuarioId).map(s -> s == SituacaoUsuario.ATIVO).orElse(false);
	}

	/** A própria pessoa desativa a conta. Professor e ADMIN dependem da administração. */
	@Transactional
	public void desativarPropria(Long usuarioId, String senha, String confirmacao) {
		Usuario usuario = buscar(usuarioId);
		if (usuario.temPapel(Papel.ADMIN) || usuario.temPapel(Papel.PROFESSOR)) {
			throw new RegraNegocioException("Contas de professor e de administrador são desativadas pela administração da plataforma.");
		}
		if (senha == null || !passwordEncoder.matches(senha, usuario.senhaHash())) {
			throw new RegraNegocioException("A senha não confere.");
		}
		if (confirmacao == null || !CONFIRMACAO_DESATIVAR.equals(confirmacao.strip().toUpperCase())) {
			throw new RegraNegocioException("Para confirmar, digite DESATIVAR.");
		}
		desativar(usuario, MotivoDesativacao.VOLUNTARIA, null, usuarioId);
	}

	@Transactional
	public void desativarPeloAdmin(Long alvoId, Long adminId, String justificativa) {
		Usuario alvo = buscar(alvoId);
		if (alvoId.equals(adminId)) {
			throw new RegraNegocioException("Você não pode desativar a sua própria conta por aqui.");
		}
		if (alvo.temPapel(Papel.ADMIN)) {
			throw new RegraNegocioException("Contas de administrador não são desativadas por esta tela.");
		}
		if (!alvo.isAtivo()) {
			throw new RegraNegocioException("Esta conta já está desativada.");
		}
		String texto = justificativa == null ? "" : justificativa.strip();
		if (texto.length() < JUSTIFICATIVA_MINIMA || texto.length() > 500) {
			throw new RegraNegocioException("Explique o motivo da desativação (de 10 a 500 caracteres).");
		}
		desativar(alvo, MotivoDesativacao.ADMINISTRATIVA, texto, adminId);
	}

	/** O ADMIN só reativa o que a administração desativou (a voluntária volta por convite). */
	@Transactional
	public void reativarPeloAdmin(Long alvoId, Long adminId) {
		Usuario alvo = buscar(alvoId);
		if (alvo.isAtivo()) {
			throw new RegraNegocioException("Esta conta já está ativa.");
		}
		if (alvo.getMotivoDesativacao() == MotivoDesativacao.VOLUNTARIA) {
			throw new RegraNegocioException("A própria pessoa desativou esta conta. Ela volta quando aceitar o convite de um professor para uma turma.");
		}
		alvo.reativar();
		usuarios.save(alvo);
		historico.save(HistoricoConta.de(alvoId, HistoricoConta.REATIVADA, MotivoDesativacao.ADMINISTRATIVA.name(), null,
				adminId, clock.instant()));
	}

	/**
	 * Reativação pelo convite de um professor (especificação 4.4): a pessoa confirma a identidade
	 * com a senha. Erros de senha contam nas tentativas de login.
	 */
	@Transactional
	public Usuario reativarPorConvite(String email, String senha) {
		String normalizado = Email.normalizar(email);
		Usuario usuario = usuarios.findByEmail(normalizado)
				.orElseThrow(() -> new RegraNegocioException("Conta não encontrada."));
		if (usuario.isAtivo() || usuario.getMotivoDesativacao() != MotivoDesativacao.VOLUNTARIA) {
			throw new RegraNegocioException("Esta conta não pode ser reativada por convite. Fale com a administração da plataforma.");
		}
		if (tentativas.bloqueado(normalizado)) {
			throw new RegraNegocioException("Muitas tentativas. Aguarde alguns minutos e tente de novo.");
		}
		if (senha == null || !passwordEncoder.matches(senha, usuario.senhaHash())) {
			tentativas.registrarFalha(normalizado);
			throw new RegraNegocioException("A senha não confere. Se você não lembra, use \"Esqueci minha senha\" depois de reativar com o professor.");
		}
		tentativas.registrarSucesso(normalizado);
		usuario.reativar();
		usuarios.save(usuario);
		historico.save(HistoricoConta.de(usuario.getId(), HistoricoConta.REATIVADA, HistoricoConta.CONVITE, null,
				usuario.getId(), clock.instant()));
		return usuario;
	}

	@Transactional(readOnly = true)
	public Page<Usuario> listar(String busca, Grupo grupo, SituacaoUsuario situacao, int pagina) {
		String termo = busca == null || busca.isBlank() ? null : "%" + busca.strip().toLowerCase() + "%";
		Grupo g = grupo == null ? Grupo.TODOS : grupo;
		var paginacao = PageRequest.of(Math.max(pagina, 0), TAMANHO_PAGINA, Sort.by("nome", "id"));
		return switch (g) {
			case TODOS -> usuarios.buscarTodos(termo, situacao, paginacao);
			case ADMIN -> usuarios.buscarComPapel(termo, situacao, Papel.ADMIN, paginacao);
			case PROFESSOR -> usuarios.buscarComPapel(termo, situacao, Papel.PROFESSOR, paginacao);
			case ALUNO -> usuarios.buscarSemPapel(termo, situacao, paginacao);
		};
	}

	@Transactional(readOnly = true)
	public List<HistoricoConta> historico(Long usuarioId) {
		return historico.findByUsuarioIdOrderByFeitaEmDescIdDesc(usuarioId);
	}

	/** Nome de quem fez cada ação do histórico. */
	@Transactional(readOnly = true)
	public java.util.Map<Long, String> nomesDoHistorico(Long usuarioId) {
		var ids = historico(usuarioId).stream().map(HistoricoConta::getFeitaPor).collect(java.util.stream.Collectors.toSet());
		var nomes = new java.util.HashMap<Long, String>();
		usuarios.findAllById(ids).forEach(u -> nomes.put(u.getId(), u.getNome()));
		return nomes;
	}

	@Transactional(readOnly = true)
	public Usuario buscar(Long id) {
		return usuarios.findById(id).orElseThrow(() -> new RegraNegocioException("Usuário não encontrado."));
	}

	private void desativar(Usuario usuario, MotivoDesativacao motivo, String justificativa, Long por) {
		usuario.desativar(motivo, clock.instant());
		usuarios.save(usuario);
		lembrarDeMim.removeUserTokens(usuario.getEmail());
		historico.save(HistoricoConta.de(usuario.getId(), HistoricoConta.DESATIVADA, motivo.name(), justificativa, por,
				clock.instant()));
	}
}
