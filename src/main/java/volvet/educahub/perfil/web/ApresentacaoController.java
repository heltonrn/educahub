package volvet.educahub.perfil.web;

import java.util.List;
import java.util.Set;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.perfil.Perfil;
import volvet.educahub.perfil.PerfilService;
import volvet.educahub.perfil.PerfilService.DadosApresentacao;
import volvet.educahub.perfil.SituacaoProfissional;
import volvet.educahub.perfil.TecnologiaPerfil;
import volvet.educahub.perfil.TecnologiaService;

/**
 * Apresentação rápida (etapa 2 do cadastro, opcional): aparece no primeiro acesso de quem criou a conta
 * pelo convite. O restante do perfil fica em Meu Perfil.
 */
@Controller
@RequiredArgsConstructor
public class ApresentacaoController {

	private final PerfilService perfis;
	private final TecnologiaService tecnologias;

	@GetMapping("/bem-vindo")
	public String exibir(@AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		Perfil perfil = perfis.buscar(eu.getId()).orElse(null);
		model.addAttribute("perfil", perfil);
		model.addAttribute("situacoes", SituacaoProfissional.values());
		model.addAttribute("catalogo", tecnologias.catalogo());
		model.addAttribute("marcadas", perfil == null ? Set.of()
				: perfil.getTecnologias().stream().map(TecnologiaPerfil::getTecnologiaId).toList());
		model.addAttribute("nome", eu.getNome());
		return "perfil/bem-vindo";
	}

	@PostMapping("/bem-vindo")
	public String salvar(@AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(required = false) SituacaoProfissional situacao, @RequestParam(defaultValue = "") String cargo,
			@RequestParam(defaultValue = "") String curso, @RequestParam(defaultValue = "") String sobre,
			@RequestParam(name = "tecnologia", required = false) List<Long> marcadas, RedirectAttributes redirect) {
		try {
			perfis.concluirApresentacao(eu.getId(), new DadosApresentacao(situacao, cargo, curso, sobre, marcadas));
			redirect.addFlashAttribute("sucesso", "Pronto! Seu cartão foi criado. Complete o restante quando quiser em Meu Perfil.");
			return "redirect:/";
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			return "redirect:/bem-vindo";
		}
	}

	@PostMapping("/bem-vindo/pular")
	public String pular(@AuthenticationPrincipal UsuarioAutenticado eu) {
		perfis.pularApresentacao(eu.getId());
		return "redirect:/";
	}
}
