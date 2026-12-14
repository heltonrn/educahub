package volvet.educahub.navegacao;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpSession;

/**
 * Decide qual dashboard mostrar.
 * Fase 0: a última escolha fica na sessão.
 * Fase 1: persistir em usuario.ultimo_dashboard e derivar os perfis dos vínculos com turmas.
 */
@Service
public class PerfilVisualizacaoService {

	static final String ATRIBUTO_SESSAO = "educahub.perfilVisualizacao";

	public List<PerfilVisualizacao> disponiveis(Authentication autenticacao) {
		if (autenticacao == null) {
			return List.of();
		}
		Set<String> autoridades = autenticacao.getAuthorities().stream()
				.map(GrantedAuthority::getAuthority)
				.collect(Collectors.toSet());
		return Arrays.stream(PerfilVisualizacao.values())
				.filter(p -> autoridades.contains(p.autoridade()))
				.toList();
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
		return disponiveis.getFirst();
	}

	/** Registra a escolha. Devolve false se o usuário não tem o perfil pedido. */
	public boolean escolher(PerfilVisualizacao perfil, Authentication autenticacao, HttpSession sessao) {
		if (!disponiveis(autenticacao).contains(perfil)) {
			return false;
		}
		sessao.setAttribute(ATRIBUTO_SESSAO, perfil);
		return true;
	}
}
