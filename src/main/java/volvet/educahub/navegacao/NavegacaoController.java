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
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.forum.ForumService;
import volvet.educahub.forum.ModeracaoService;
import volvet.educahub.notificacao.NotificacaoService;
import volvet.educahub.perfil.PerfilService;
import volvet.educahub.simulado.CuradoriaService;
import volvet.educahub.simulado.SimuladoService;
import volvet.educahub.turma.PainelTurmas;

@Controller
@RequiredArgsConstructor
public class NavegacaoController {

	private final PerfilVisualizacaoService perfis;
	private final LayoutAdvice layout;
	private final PainelTurmas painel;
	private final SimuladoService simulados;
	private final CuradoriaService curadoria;
	private final ForumService forum;
	private final ModeracaoService moderacao;
	private final NotificacaoService notificacoes;
	private final PerfilService perfilUsuario;

	@GetMapping("/login")
	public String login() {
		return "auth/login";
	}

	/** Página inicial: abre o dashboard do perfil atual. */
	@GetMapping("/")
	public String inicio(Authentication autenticacao, HttpSession sessao) {
		if (autenticacao.getPrincipal() instanceof UsuarioAutenticado eu && perfilUsuario.apresentacaoPendente(eu.getId())) {
			return "redirect:/bem-vindo";
		}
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
		if (autenticacao.getPrincipal() instanceof UsuarioAutenticado usuario) {
			if (perfil == PerfilVisualizacao.ADMIN) {
				model.addAttribute("curadoria", curadoria.resumo());
			} else if (perfil == PerfilVisualizacao.PROFESSOR) {
				var resumo = painel.professor(usuario.getId());
				model.addAttribute("resumo", resumo);
				var ids = resumo.turmas().stream().map(r -> r.turma().getId()).toList();
				model.addAttribute("forumRecentes", forum.recentes(ids, java.time.Duration.ofDays(7)));
				model.addAttribute("denunciasAbertas", ids.stream().mapToLong(moderacao::abertas).sum());
				model.addAttribute("atividades", notificacoes.recentes(usuario.getId()).stream().limit(4).toList());
				model.addAttribute("fuso", java.time.ZoneId.of("America/Sao_Paulo"));
				model.addAttribute("simulados", simulados.contagem(usuario.getId()));
			} else if (perfil == PerfilVisualizacao.ASSISTENTE) {
				model.addAttribute("turmasAssistente", painel.assistente(usuario.getId()));
			} else if (perfil == PerfilVisualizacao.ALUNO) {
				model.addAttribute("minhasTurmas", painel.doAluno(usuario.getId()));
			}
		}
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
