package volvet.educahub.navegacao;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.notificacao.NotificacaoService;

/**
 * Dados comuns do layout (topo e menu lateral), disponíveis em todos os templates como ${layout}.
 */
@ControllerAdvice
@RequiredArgsConstructor
public class LayoutAdvice {

	private final PerfilVisualizacaoService perfis;
	private final NotificacaoService notificacoes;

	/** usuarioId: usado, por exemplo, para guardar no navegador a escolha de cada usuário (quadros recolhidos). */
	public record DadosLayout(Long usuarioId, String nome, String iniciais, PerfilVisualizacao perfilAtual,
			List<PerfilVisualizacao> perfisDisponiveis, long naoLidas) {
	}

	@ModelAttribute("layout")
	public DadosLayout layout(Authentication autenticacao, HttpSession sessao) {
		return montar(autenticacao, sessao);
	}

	/**
	 * Monta os dados do layout. Controllers que trocam o perfil na própria requisição
	 * chamam de novo depois da troca, porque o @ModelAttribute roda antes do handler.
	 */
	public DadosLayout montar(Authentication autenticacao, HttpSession sessao) {
		if (autenticacao == null || autenticacao instanceof AnonymousAuthenticationToken) {
			return null;
		}
		UsuarioAutenticado usuario = autenticacao.getPrincipal() instanceof UsuarioAutenticado u ? u : null;
		String nome = usuario != null ? usuario.getNome() : autenticacao.getName();
		return new DadosLayout(usuario != null ? usuario.getId() : null, nome, iniciais(nome), perfis.atual(autenticacao, sessao),
				perfis.disponiveis(autenticacao), usuario != null ? notificacoes.naoLidas(usuario.getId()) : 0);
	}

	public static String iniciais(String nome) {
		List<String> partes = Arrays.stream(nome.split("[\\s@._-]+")).filter(p -> !p.isBlank()).toList();
		if (partes.isEmpty()) {
			return "?";
		}
		String primeira = partes.getFirst().substring(0, 1);
		String ultima = partes.size() > 1 ? partes.getLast().substring(0, 1) : "";
		return (primeira + ultima).toUpperCase(Locale.ROOT);
	}

}
