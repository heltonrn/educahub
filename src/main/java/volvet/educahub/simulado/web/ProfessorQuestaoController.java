package volvet.educahub.simulado.web;

import java.util.ArrayList;
import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.conteudo.SanitizadorHtml;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.simulado.CategoriaService;
import volvet.educahub.simulado.DadosQuestao;
import volvet.educahub.simulado.Dificuldade;
import volvet.educahub.simulado.Questao;
import volvet.educahub.simulado.QuestaoService;

/** Banco de questões do professor: lista com filtros, categorias, criação, edição, arquivamento e exclusão. */
@Controller
@RequestMapping("/professor/questoes")
@RequiredArgsConstructor
public class ProfessorQuestaoController {

	private final QuestaoService questoes;
	private final CategoriaService categorias;
	private final SanitizadorHtml sanitizador;

	/** Formulário da questão como veio da tela (6 linhas de alternativa, "correta" é o índice da linha). */
	public record FormQuestao(Long categoriaId, Dificuldade dificuldade, String enunciado, String justificativa,
			List<String> alternativas, Integer correta) {

		static FormQuestao vazio(Long categoriaId) {
			return new FormQuestao(categoriaId, Dificuldade.MEDIO, null, null, linhas(List.of()), null);
		}

		static FormQuestao de(Questao q) {
			return new FormQuestao(q.getCategoriaId(), q.getDificuldade(), q.getEnunciadoHtml(), q.getJustificativa(),
					linhas(q.getAlternativas().stream().map(a -> a.getTexto()).toList()), q.getIndiceCorreta());
		}

		/** Sempre 6 linhas, para a tela. */
		FormQuestao completo() {
			return new FormQuestao(categoriaId, dificuldade, enunciado, justificativa, linhas(alternativas), correta);
		}

		static List<String> linhas(List<String> textos) {
			List<String> saida = new ArrayList<>(textos == null ? List.of() : textos);
			while (saida.size() < DadosQuestao.MAX_ALTERNATIVAS) {
				saida.add("");
			}
			return saida.subList(0, DadosQuestao.MAX_ALTERNATIVAS);
		}
	}

	@GetMapping
	public String listar(@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam(required = false) Long categoria,
			@RequestParam(required = false) Dificuldade dificuldade, @RequestParam(defaultValue = "false") boolean arquivadas,
			Model model) {
		var filtro = new QuestaoService.Filtro(categoria, dificuldade, arquivadas);
		model.addAttribute("questoes", questoes.doProfessor(eu.getId(), filtro));
		model.addAttribute("filtro", filtro);
		model.addAttribute("arvore", categorias.arvore());
		model.addAttribute("caminhos", categorias.caminhos());
		model.addAttribute("dificuldades", Dificuldade.values());
		return "professor/questoes";
	}

	/** Banco geral, só para consulta: as questões dele podem entrar nos simulados. */
	@GetMapping("/geral")
	public String geral(@RequestParam(required = false) Long categoria, @RequestParam(required = false) Dificuldade dificuldade,
			Model model) {
		var filtro = new QuestaoService.Filtro(categoria, dificuldade, false);
		model.addAttribute("questoes", questoes.doBancoGeral(filtro));
		model.addAttribute("filtro", filtro);
		model.addAttribute("arvore", categorias.arvore());
		model.addAttribute("caminhos", categorias.caminhos());
		model.addAttribute("dificuldades", Dificuldade.values());
		return "professor/questoes-geral";
	}

	@PostMapping("/categorias")
	public String criarCategoria(@RequestParam(defaultValue = "") String nome, @RequestParam(required = false) Long paiId,
			@RequestParam(defaultValue = "") String voltar, RedirectAttributes redirect) {
		try {
			var categoria = categorias.criar(nome, paiId);
			redirect.addFlashAttribute("sucesso", "Categoria \"" + categoria.getNome() + "\" criada.");
			redirect.addFlashAttribute("categoriaCriada", categoria.getId());
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
		}
		return "redirect:" + destinoSeguro(voltar);
	}

	@GetMapping("/nova")
	public String nova(@RequestParam(required = false) Long categoria, Model model) {
		if (!model.containsAttribute("form")) {
			Long inicial = categoria != null ? categoria : (Long) model.getAttribute("categoriaCriada");
			model.addAttribute("form", FormQuestao.vazio(inicial));
		}
		prepararFormulario(model);
		return "professor/questao-form";
	}

	@PostMapping
	public String criar(@AuthenticationPrincipal UsuarioAutenticado eu, FormQuestao form,
			@RequestParam(defaultValue = "salvar") String acao, RedirectAttributes redirect) {
		try {
			Questao questao = questoes.criar(eu.getId(), validar(form));
			if ("outra".equals(acao)) {
				redirect.addFlashAttribute("sucesso", "Questão salva. Escreva a próxima.");
				return "redirect:/professor/questoes/nova?categoria=" + questao.getCategoriaId();
			}
			redirect.addFlashAttribute("sucesso", "Questão salva no seu banco.");
			return "redirect:/professor/questoes#questao-" + questao.getId();
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			redirect.addFlashAttribute("form", form.completo());
			return "redirect:/professor/questoes/nova";
		}
	}

	@GetMapping("/{questaoId}/editar")
	public String editar(@PathVariable Long questaoId, @AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		Questao questao = questoes.doProfessor(questaoId, eu.getId());
		model.addAttribute("questao", questao);
		model.addAttribute("usada", questoes.foiUsada(questaoId));
		if (!model.containsAttribute("form")) {
			model.addAttribute("form", FormQuestao.de(questao));
		}
		prepararFormulario(model);
		return "professor/questao-form";
	}

	@PostMapping("/{questaoId}/editar")
	public String salvar(@PathVariable Long questaoId, @AuthenticationPrincipal UsuarioAutenticado eu, FormQuestao form,
			RedirectAttributes redirect) {
		try {
			questoes.editar(questaoId, eu.getId(), validar(form));
			redirect.addFlashAttribute("sucesso", "Questão atualizada. Tentativas já feitas continuam com a versão anterior.");
			return "redirect:/professor/questoes#questao-" + questaoId;
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			redirect.addFlashAttribute("form", form.completo());
			return "redirect:/professor/questoes/" + questaoId + "/editar";
		}
	}

	@PostMapping("/{questaoId}/arquivar")
	public String arquivar(@PathVariable Long questaoId, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam boolean arquivar, RedirectAttributes redirect) {
		questoes.arquivar(questaoId, eu.getId(), arquivar);
		redirect.addFlashAttribute("sucesso", arquivar
				? "Questão arquivada. Ela some da lista e não entra em novos simulados; tentativas já feitas não mudam."
				: "Questão reativada.");
		return "redirect:/professor/questoes" + (arquivar ? "" : "?arquivadas=true");
	}

	@PostMapping("/{questaoId}/excluir")
	public String excluir(@PathVariable Long questaoId, @AuthenticationPrincipal UsuarioAutenticado eu,
			RedirectAttributes redirect) {
		boolean apagou = questoes.excluir(questaoId, eu.getId());
		redirect.addFlashAttribute("sucesso", apagou ? "Questão excluída."
				: "A questão já foi usada em simulado, então foi arquivada em vez de excluída (as tentativas dependem dela).");
		return "redirect:/professor/questoes";
	}

	private DadosQuestao validar(FormQuestao form) {
		return DadosQuestao.validar(form.categoriaId(), form.dificuldade(), sanitizador.limpar(form.enunciado()),
				form.justificativa(), form.alternativas(), form.correta());
	}

	private void prepararFormulario(Model model) {
		model.addAttribute("arvore", categorias.arvore());
		model.addAttribute("dificuldades", Dificuldade.values());
	}

	/** Só volta para telas do próprio banco de questões ou de simulados (evita redirecionamento aberto). */
	static String destinoSeguro(String voltar) {
		if (voltar != null && voltar.startsWith("/professor/") && !voltar.startsWith("//") && !voltar.contains("\\")
				&& !voltar.contains("\r") && !voltar.contains("\n")) {
			return UriComponentsBuilder.fromUriString(voltar).build().toUriString();
		}
		return "/professor/questoes";
	}
}
