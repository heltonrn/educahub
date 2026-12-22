package volvet.educahub.navegacao;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.identidade.usuario.UsuarioService;
import volvet.educahub.turma.MatriculaService;
import volvet.educahub.turma.TurmaService;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * Decide qual dashboard mostrar. ADMIN e PROFESSOR vêm dos papéis globais; ALUNO vem das matrículas;
 * ASSISTENTE vem dos vínculos de assistente ativos.
 *
 * A escolha fica na sessão e também em usuario.ultimo_perfil, para valer no próximo login.
 */
@Service
@RequiredArgsConstructor
public class PerfilVisualizacaoService {

	private static final String CACHE_ALUNO = "educahub.acessoDeAluno";
	private static final String CACHE_ASSISTENTE = "educahub.acessoDeAssistente";

	private final UsuarioService usuarios;
	private final MatriculaService matriculas;
	private final TurmaService turmas;

	static final String ATRIBUTO_SESSAO = "educahub.perfilVisualizacao";

	public List<PerfilVisualizacao> disponiveis(Authentication autenticacao) {
		if (autenticacao == null) {
			return List.of();
		}
		Set<String> autoridades = autenticacao.getAuthorities().stream()
				.map(GrantedAuthority::getAuthority)
				.collect(Collectors.toSet());
		boolean aluno = autoridades.contains(PerfilVisualizacao.ALUNO.autoridade()) || acessoDeAluno(autenticacao);
		boolean assistente = autoridades.contains(PerfilVisualizacao.ASSISTENTE.autoridade()) || acessoDeAssistente(autenticacao);
		return Arrays.stream(PerfilVisualizacao.values())
				.filter(p -> autoridades.contains(p.autoridade()) || (p == PerfilVisualizacao.ALUNO && aluno)
						|| (p == PerfilVisualizacao.ASSISTENTE && assistente))
				.toList();
	}

	/**
	 * Perfil Aluno: vem das matrículas (aprovada ou de turma encerrada), não de um papel global.
	 * Consultado no banco a cada requisição (com cache na própria requisição), para valer assim que
	 * o professor aprova, sem precisar sair e entrar de novo.
	 */
	private boolean acessoDeAluno(Authentication autenticacao) {
		if (!(autenticacao.getPrincipal() instanceof UsuarioAutenticado usuario)) {
			return false;
		}
		RequestAttributes requisicao = RequestContextHolder.getRequestAttributes();
		if (requisicao != null && requisicao.getAttribute(CACHE_ALUNO, RequestAttributes.SCOPE_REQUEST) instanceof Boolean valor) {
			return valor;
		}
		boolean valor = matriculas.temAcessoDeAluno(usuario.getId());
		if (requisicao != null) {
			requisicao.setAttribute(CACHE_ALUNO, valor, RequestAttributes.SCOPE_REQUEST);
		}
		return valor;
	}

	/** Perfil Assistente: vem dos vínculos ativos, consultado a cada requisição (como o de aluno). */
	private boolean acessoDeAssistente(Authentication autenticacao) {
		if (!(autenticacao.getPrincipal() instanceof UsuarioAutenticado usuario)) {
			return false;
		}
		RequestAttributes requisicao = RequestContextHolder.getRequestAttributes();
		if (requisicao != null && requisicao.getAttribute(CACHE_ASSISTENTE, RequestAttributes.SCOPE_REQUEST) instanceof Boolean valor) {
			return valor;
		}
		boolean valor = turmas.temAcessoDeAssistente(usuario.getId());
		if (requisicao != null) {
			requisicao.setAttribute(CACHE_ASSISTENTE, valor, RequestAttributes.SCOPE_REQUEST);
		}
		return valor;
	}

	/** Última escolha, se ainda permitida; senão, o perfil de maior prioridade. */
	public PerfilVisualizacao atual(Authentication autenticacao, HttpSession sessao) {
		List<PerfilVisualizacao> disponiveis = disponiveis(autenticacao);
		if (disponiveis.isEmpty()) {
			return null;
		}
		Object escolhido = sessao.getAttribute(ATRIBUTO_SESSAO);
		if (escolhido instanceof PerfilVisualizacao perfil && disponiveis.contains(perfil)) {
			return perfil;
		}
		if (autenticacao.getPrincipal() instanceof UsuarioAutenticado usuario
				&& disponiveis.contains(usuario.getUltimoPerfil())) {
			return usuario.getUltimoPerfil();
		}
		return disponiveis.getFirst();
	}

	/** Registra a escolha. Devolve false se o usuário não tem o perfil pedido. */
	public boolean escolher(PerfilVisualizacao perfil, Authentication autenticacao, HttpSession sessao) {
		if (!disponiveis(autenticacao).contains(perfil)) {
			return false;
		}
		Object anterior = sessao.getAttribute(ATRIBUTO_SESSAO);
		sessao.setAttribute(ATRIBUTO_SESSAO, perfil);
		if (perfil != anterior && autenticacao.getPrincipal() instanceof UsuarioAutenticado usuario) {
			usuarios.lembrarPerfil(usuario.getId(), perfil);
		}
		return true;
	}
}
