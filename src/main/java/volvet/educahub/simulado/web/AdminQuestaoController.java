package volvet.educahub.simulado.web;

import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.conteudo.SanitizadorHtml;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.simulado.CategoriaService;
import volvet.educahub.simulado.Curadoria;
import volvet.educahub.simulado.CuradoriaService;
import volvet.educahub.simulado.DadosQuestao;
import volvet.educahub.simulado.Dificuldade;
import volvet.educahub.simulado.Questao;
import volvet.educahub.simulado.QuestaoService;
import volvet.educahub.simulado.web.ProfessorQuestaoController.FormQuestao;

/** Fase 6: banco geral (ADMIN cria, edita, arquiva e exclui) e curadoria das questões dos professores. */
@Controller
@RequiredArgsConstructor
public class AdminQuestaoController {

	private static final String BASE = "/admin/questoes";

	private final QuestaoService questoes;
	private final CuradoriaService curadoria;
	private final CategoriaService categorias;
	private final SanitizadorHtml sanitizador;

	// ---------- Banco geral ----------

	@GetMapping(BASE)
	public String listar(@RequestParam(required = false) Long categoria, @RequestParam(required = false) Dificuldade dificuldade,
			@RequestParam(defaultValue = "false") boolean arquivadas, Model model) {
		var filtro = new QuestaoService.Filtro(categoria, dificuldade, arquivadas);
		var lista = questoes.doBancoGeral(filtro);
		Set<Long> autores = lista.stream().map(Questao::getOrigemProfessorId).filter(java.util.Objects::nonNull)
				.collect(Collectors.toSet());
		model.addAttribute("questoes", lista);
		model.addAttribute("autores", curadoria.nomes(autores));
		model.addAttribute("filtro", filtro);
		model.addAttribute("resumo", curadoria.resumo());
		prepararListas(model);
		return "admin/questoes";
	}

	@GetMapping(BASE + "/nova")
	public String nova(@RequestParam(required = false) Long categoria, Model model) {
		if (!model.containsAttribute("form")) {
			model.addAttribute("form", FormQuestao.vazio(categoria));
		}
		prepararFormulario(model);
		return "professor/questao-form";
	}

	@PostMapping(BASE)
	public String criar(FormQuestao form, @RequestParam(defaultValue = "salvar") String acao, RedirectAttributes redirect) {
		try {
			Questao questao = questoes.criarNoBancoGeral(validar(form));
			if ("outra".equals(acao)) {
				redirect.addFlashAttribute("sucesso", "Questão salva no banco geral. Escreva a próxima.");
				return "redirect:" + BASE + "/nova?categoria=" + questao.getCategoriaId();
			}
			redirect.addFlashAttribute("sucesso", "Questão salva no banco geral.");
			return "redirect:" + BASE + "#questao-" + questao.getId();
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			redirect.addFlashAttribute("form", form.completo());
			return "redirect:" + BASE + "/nova";
		}
	}

	@GetMapping(BASE + "/{questaoId}/editar")
	public String editar(@PathVariable Long questaoId, Model model) {
		Questao questao = questoes.doBancoGeral(questaoId);
		model.addAttribute("questao", questao);
		model.addAttribute("usada", questoes.foiUsada(questaoId));
		if (!model.containsAttribute("form")) {
			model.addAttribute("form", FormQuestao.de(questao));
		}
		prepararFormulario(model);
		return "professor/questao-form";
	}

	@PostMapping(BASE + "/{questaoId}/editar")
	public String salvar(@PathVariable Long questaoId, FormQuestao form, RedirectAttributes redirect) {
		try {
			questoes.editarNoBancoGeral(questaoId, validar(form));
			redirect.addFlashAttribute("sucesso", "Questão atualizada. Tentativas já feitas continuam com a versão anterior.");
			return "redirect:" + BASE + "#questao-" + questaoId;
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			redirect.addFlashAttribute("form", form.completo());
			return "redirect:" + BASE + "/" + questaoId + "/editar";
		}
	}

	@PostMapping(BASE + "/{questaoId}/arquivar")
	public String arquivar(@PathVariable Long questaoId, @RequestParam boolean arquivar, RedirectAttributes redirect) {
		questoes.arquivarNoBancoGeral(questaoId, arquivar);
		redirect.addFlashAttribute("sucesso", arquivar
				? "Questão arquivada. Ela deixa de entrar em novos simulados; tentativas já feitas não mudam."
				: "Questão reativada.");
		return "redirect:" + BASE + (arquivar ? "" : "?arquivadas=true");
	}

	@PostMapping(BASE + "/{questaoId}/excluir")
	public String excluir(@PathVariable Long questaoId, RedirectAttributes redirect) {
		boolean apagou = questoes.excluirDoBancoGeral(questaoId);
		redirect.addFlashAttribute("sucesso", apagou ? "Questão excluída do banco geral."
				: "A questão já foi usada em simulado, então foi arquivada em vez de excluída.");
		return "redirect:" + BASE;
	}

	// ---------- Curadoria ----------

	@GetMapping("/admin/curadoria")
	public String curadoria(@RequestParam(required = false) String situacao, @RequestParam(required = false) Long professor,
			@RequestParam(required = false) Long categoria, @RequestParam(required = false) Dificuldade dificuldade,
			HttpServletRequest requisicao, Model model) {
		model.addAttribute("voltar", "/admin/curadoria" + (requisicao.getQueryString() == null ? "" : "?" + requisicao.getQueryString()));
		// Sem parâmetro, abre na fila de não revisadas; "TODAS" mostra tudo.
		Curadoria escolhida = situacao == null ? Curadoria.NAO_REVISADA
				: java.util.Arrays.stream(Curadoria.values()).filter(c -> c.name().equals(situacao)).findFirst().orElse(null);
		var filtro = new CuradoriaService.FiltroCuradoria(escolhida, professor, categoria, dificuldade);
		model.addAttribute("itens", curadoria.fila(filtro));
		model.addAttribute("filtro", filtro);
		model.addAttribute("situacoes", Curadoria.values());
		model.addAttribute("professores", curadoria.autores());
		model.addAttribute("resumo", curadoria.resumo());
		prepararListas(model);
		return "admin/curadoria";
	}

	@PostMapping("/admin/curadoria/{questaoId}/promover")
	public String promover(@PathVariable Long questaoId, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(defaultValue = "") String voltar, RedirectAttributes redirect) {
		return executarCuradoria(redirect, voltar, "Questão promovida: uma cópia entrou no banco geral.",
				() -> curadoria.promover(questaoId, eu.getId()));
	}

	@PostMapping("/admin/curadoria/{questaoId}/descartar")
	public String descartar(@PathVariable Long questaoId, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(defaultValue = "") String voltar, RedirectAttributes redirect) {
		return executarCuradoria(redirect, voltar, "Questão marcada como descartada. O professor continua com ela no banco dele.",
				() -> curadoria.descartar(questaoId, eu.getId()));
	}

	@PostMapping("/admin/curadoria/{questaoId}/reabrir")
	public String reabrir(@PathVariable Long questaoId, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(defaultValue = "") String voltar, RedirectAttributes redirect) {
		return executarCuradoria(redirect, voltar, "Questão voltou para a fila de revisão.",
				() -> curadoria.reabrir(questaoId, eu.getId()));
	}

	private String executarCuradoria(RedirectAttributes redirect, String voltar, String mensagem, Runnable acao) {
		try {
			acao.run();
			redirect.addFlashAttribute("sucesso", mensagem);
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
		}
		return "redirect:" + destinoCuradoria(voltar);
	}

	/** Volta para a própria tela de curadoria, com os filtros (evita redirecionamento aberto). */
	static String destinoCuradoria(String voltar) {
		if (voltar != null && voltar.startsWith("/admin/curadoria") && !voltar.contains("//") && !voltar.contains("\\")
				&& !voltar.contains("\r") && !voltar.contains("\n")) {
			return voltar;
		}
		return "/admin/curadoria";
	}

	private DadosQuestao validar(FormQuestao form) {
		return DadosQuestao.validar(form.categoriaId(), form.dificuldade(), sanitizador.limpar(form.enunciado()),
				form.justificativa(), form.alternativas(), form.correta());
	}

	private void prepararListas(Model model) {
		model.addAttribute("arvore", categorias.arvore());
		model.addAttribute("caminhos", categorias.caminhos());
		model.addAttribute("dificuldades", Dificuldade.values());
	}

	private void prepararFormulario(Model model) {
		model.addAttribute("arvore", categorias.arvore());
		model.addAttribute("dificuldades", Dificuldade.values());
		model.addAttribute("bancoBase", BASE);
		model.addAttribute("bancoNome", "Banco Geral");
	}
}
