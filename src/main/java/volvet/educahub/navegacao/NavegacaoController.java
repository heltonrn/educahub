package volvet.educahub.navegacao;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
public class NavegacaoController {

	private final PerfilVisualizacaoService perfis;
	private final LayoutAdvice layout;

	@GetMapping("/login")
	public String login() {
		return "auth/login";
	}

	/** Página inicial: abre o dashboard do perfil atual. */
	@GetMapping("/")
	public String inicio(Authentication autenticacao, HttpSession sessao) {
		PerfilVisualizacao atual = perfis.atual(autenticacao, sessao);
		if (atual == null) {
			return "navegacao/sem-perfil";
		}
		return "redirect:" + atual.url();
	}

	/** O acesso a cada dashboard já é restrito pelo papel em SegurancaConfig. */
	@GetMapping("/dashboard/{caminho}")
	public String dashboard(@PathVariable String caminho, Authentication autenticacao,
			HttpSession sessao, Model model) {
		PerfilVisualizacao perfil = PerfilVisualizacao.porCaminho(caminho).orElse(null);
		if (perfil == null || !perfis.escolher(perfil, autenticacao, sessao)) {
			return "redirect:/";
		}
		model.addAttribute("perfilPagina", perfil);
		model.addAttribute("layout", layout.montar(autenticacao, sessao));
		return "dashboard/" + perfil.getCaminho();
	}

	/** Seletor "Visualizando como". */
	@PostMapping("/visualizacao")
	public String trocar(@RequestParam("perfil") PerfilVisualizacao perfil, Authentication autenticacao,
			HttpSession sessao) {
		if (!perfis.escolher(perfil, autenticacao, sessao)) {
			return "redirect:/";
		}
		return "redirect:" + perfil.url();
	}
}
