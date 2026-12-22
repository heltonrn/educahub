package volvet.educahub.simulado.web;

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
import volvet.educahub.simulado.CategoriaService;

/** Árvore de categorias de questões: o ADMIN cria, renomeia, move e exclui. */
@Controller
@RequestMapping("/admin/categorias")
@RequiredArgsConstructor
public class AdminCategoriaController {

	private final CategoriaService categorias;

	@GetMapping
	public String listar(Model model) {
		model.addAttribute("arvore", categorias.arvore());
		model.addAttribute("usos", categorias.questoesPorCategoria());
		return "admin/categorias";
	}

	@PostMapping
	public String criar(@RequestParam(defaultValue = "") String nome, @RequestParam(required = false) Long paiId,
			RedirectAttributes redirect) {
		return executar(redirect, "Categoria criada.", () -> categorias.criar(nome, paiId));
	}

	@PostMapping("/{id}/renomear")
	public String renomear(@PathVariable Long id, @RequestParam(defaultValue = "") String nome, RedirectAttributes redirect) {
		return executar(redirect, "Categoria renomeada.", () -> categorias.renomear(id, nome));
	}

	@PostMapping("/{id}/mover")
	public String mover(@PathVariable Long id, @RequestParam(required = false) Long paiId, RedirectAttributes redirect) {
		return executar(redirect, "Categoria movida.", () -> categorias.mover(id, paiId));
	}

	@PostMapping("/{id}/excluir")
	public String excluir(@PathVariable Long id, RedirectAttributes redirect) {
		return executar(redirect, "Categoria excluída.", () -> categorias.excluir(id));
	}

	private static String executar(RedirectAttributes redirect, String sucesso, Runnable acao) {
		try {
			acao.run();
			redirect.addFlashAttribute("sucesso", sucesso);
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
		}
		return "redirect:/admin/categorias";
	}
}
