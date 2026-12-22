package volvet.educahub.perfil.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.perfil.GrupoTecnologia;
import volvet.educahub.perfil.SituacaoTecnologia;
import volvet.educahub.perfil.TecnologiaService;

/** Catálogo de tecnologias do perfil: o ADMIN inclui, corrige, aprova sugestões, desativa e exclui. */
@Controller
@RequestMapping("/admin/tecnologias")
@RequiredArgsConstructor
public class AdminTecnologiaController {

	private final TecnologiaService tecnologias;

	@GetMapping
	public String listar(@RequestParam(required = false) Long editar, Model model) {
		var todas = tecnologias.todas();
		model.addAttribute("sugestoes", todas.stream().filter(i -> i.tecnologia().getSituacao() == SituacaoTecnologia.SUGERIDA).toList());
		model.addAttribute("itens", todas.stream().filter(i -> i.tecnologia().getSituacao() != SituacaoTecnologia.SUGERIDA).toList());
		model.addAttribute("grupos", GrupoTecnologia.values());
		model.addAttribute("editar", editar);
		return "admin/tecnologias";
	}

	@PostMapping
	public String criar(@RequestParam(defaultValue = "") String nome, @RequestParam(required = false) GrupoTecnologia grupo,
			RedirectAttributes redirect) {
		return executar(redirect, "Tecnologia incluída no catálogo.", () -> tecnologias.criar(nome, grupo));
	}

	@PostMapping("/{id}")
	public String alterar(@PathVariable Long id, @RequestParam(defaultValue = "") String nome,
			@RequestParam(required = false) GrupoTecnologia grupo, RedirectAttributes redirect) {
		return executar(redirect, "Tecnologia alterada.", () -> tecnologias.alterar(id, nome, grupo));
	}

	@PostMapping("/{id}/aprovar")
	public String aprovar(@PathVariable Long id, RedirectAttributes redirect) {
		return executar(redirect, "Sugestão aprovada: já aparece no catálogo.", () -> tecnologias.aprovar(id));
	}

	@PostMapping("/{id}/desativar")
	public String desativar(@PathVariable Long id, RedirectAttributes redirect) {
		return executar(redirect, "Tecnologia desativada.", () -> tecnologias.desativar(id));
	}

	@PostMapping("/{id}/reativar")
	public String reativar(@PathVariable Long id, RedirectAttributes redirect) {
		return executar(redirect, "Tecnologia reativada.", () -> tecnologias.reativar(id));
	}

	@PostMapping("/{id}/excluir")
	public String excluir(@PathVariable Long id, RedirectAttributes redirect) {
		return executar(redirect, "Item excluído.", () -> tecnologias.excluir(id));
	}

	private static String executar(RedirectAttributes redirect, String sucesso, Runnable acao) {
		try {
			acao.run();
			redirect.addFlashAttribute("sucesso", sucesso);
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
		}
		return "redirect:/admin/tecnologias";
	}
}
