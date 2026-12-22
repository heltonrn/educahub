package volvet.educahub.simulado.web;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.simulado.CategoriaService;
import volvet.educahub.simulado.DadosSimulado;
import volvet.educahub.simulado.Dificuldade;
import volvet.educahub.simulado.ModoSimulado;
import volvet.educahub.simulado.QuestaoService;
import volvet.educahub.simulado.ResultadoService;
import volvet.educahub.simulado.Simulado;
import volvet.educahub.simulado.SimuladoService;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/** Simulados do professor: configuração, composição (manual ou por regra), publicação e resultados. */
@Controller
@RequiredArgsConstructor
public class ProfessorSimuladoController {

	static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

	private final SimuladoService simulados;
	private final TurmaService turmas;
	private final QuestaoService questoes;
	private final CategoriaService categorias;
	private final ResultadoService resultados;
	private final Clock clock;

	/** Configuração como veio da tela. encerraEm no formato do campo datetime-local (horário de Brasília). */
	public record FormSimulado(String titulo, String instrucoes, ModoSimulado modo, Integer maxTentativas,
			Boolean embaralharQuestoes, Boolean embaralharAlternativas, String encerraEm, Boolean usarBancoGeral) {

		static FormSimulado padrao() {
			return new FormSimulado(null, null, ModoSimulado.MANUAL, 1, false, false, null, false);
		}

		static FormSimulado de(Simulado s) {
			return new FormSimulado(s.getTitulo(), s.getInstrucoes(), s.getModo(), s.getMaxTentativas(),
					s.isEmbaralharQuestoes(), s.isEmbaralharAlternativas(),
					s.getEncerraEm() == null ? null : LocalDateTime.ofInstant(s.getEncerraEm(), FUSO).toString(),
					s.isUsarBancoGeral());
		}

		DadosSimulado validar() {
			Instant prazo = null;
			if (encerraEm != null && !encerraEm.isBlank()) {
				try {
					prazo = LocalDateTime.parse(encerraEm.strip()).atZone(FUSO).toInstant();
				} catch (DateTimeParseException ex) {
					throw new RegraNegocioException("Data de encerramento inválida.");
				}
			}
			return DadosSimulado.validar(titulo, instrucoes, modo, maxTentativas, Boolean.TRUE.equals(embaralharQuestoes),
					Boolean.TRUE.equals(embaralharAlternativas), prazo, Boolean.TRUE.equals(usarBancoGeral));
		}
	}

	// ---------- Listas ----------

	@GetMapping("/professor/simulados")
	public String visaoGeral(@AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		List<Turma> minhas = turmas.doProfessor(eu.getId());
		List<Simulado> lista = simulados.doProfessor(eu.getId());
		model.addAttribute("simulados", lista);
		model.addAttribute("turmas", minhas.stream().collect(Collectors.toMap(Turma::getId, Function.identity())));
		model.addAttribute("turmasAtivas", minhas.stream().filter(Turma::isAtiva).toList());
		model.addAttribute("tentativas", resultados.tentativasPorSimulado(lista.stream().map(Simulado::getId).toList()));
		model.addAttribute("agora", clock.instant());
		model.addAttribute("fuso", FUSO);
		return "professor/simulados";
	}

	@GetMapping("/professor/simulados/novo")
	public String escolherTurma(@RequestParam Long turma) {
		return "redirect:/professor/turmas/" + turma + "/simulados/novo";
	}

	@GetMapping("/professor/turmas/{id}/simulados")
	public String daTurma(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		Turma turma = turmas.daEquipe(id, eu.getId());
		List<Simulado> lista = simulados.daTurma(id, eu.getId());
		model.addAttribute("turma", turma);
		model.addAttribute("simulados", lista);
		model.addAttribute("tentativas", resultados.tentativasPorSimulado(lista.stream().map(Simulado::getId).toList()));
		model.addAttribute("agora", clock.instant());
		model.addAttribute("fuso", FUSO);
		return "professor/simulados-turma";
	}

	// ---------- Configuração ----------

	@GetMapping("/professor/turmas/{id}/simulados/novo")
	public String novo(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		model.addAttribute("turma", turmas.ativaDaEquipe(id, eu.getId()));
		if (!model.containsAttribute("form")) {
			model.addAttribute("form", FormSimulado.padrao());
		}
		prepararConfiguracao(model, false);
		return "professor/simulado-form";
	}

	@PostMapping("/professor/turmas/{id}/simulados")
	public String criar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu, FormSimulado form,
			RedirectAttributes redirect) {
		try {
			Simulado simulado = simulados.criar(id, eu.getId(), form.validar());
			redirect.addFlashAttribute("sucesso", "Simulado criado como rascunho. Agora defina as questões.");
			return "redirect:/professor/turmas/" + id + "/simulados/" + simulado.getId();
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			redirect.addFlashAttribute("form", form);
			return "redirect:/professor/turmas/" + id + "/simulados/novo";
		}
	}

	@GetMapping("/professor/turmas/{id}/simulados/{sid}/editar")
	public String editar(@PathVariable Long id, @PathVariable Long sid, @AuthenticationPrincipal UsuarioAutenticado eu,
			Model model) {
		model.addAttribute("turma", turmas.ativaDaEquipe(id, eu.getId()));
		Simulado simulado = simulados.doProfessor(id, sid, eu.getId());
		model.addAttribute("simulado", simulado);
		if (!model.containsAttribute("form")) {
			model.addAttribute("form", FormSimulado.de(simulado));
		}
		prepararConfiguracao(model, simulados.temTentativas(sid));
		return "professor/simulado-form";
	}

	@PostMapping("/professor/turmas/{id}/simulados/{sid}/editar")
	public String salvar(@PathVariable Long id, @PathVariable Long sid, @AuthenticationPrincipal UsuarioAutenticado eu,
			FormSimulado form, RedirectAttributes redirect) {
		try {
			simulados.editar(id, sid, eu.getId(), form.validar());
			redirect.addFlashAttribute("sucesso", "Configuração salva.");
			return detalhe(id, sid);
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			redirect.addFlashAttribute("form", form);
			return "redirect:/professor/turmas/" + id + "/simulados/" + sid + "/editar";
		}
	}

	private void prepararConfiguracao(Model model, boolean temTentativas) {
		model.addAttribute("modos", ModoSimulado.values());
		model.addAttribute("limiteTentativas", DadosSimulado.LIMITE_TENTATIVAS);
		model.addAttribute("temTentativas", temTentativas);
	}

	// ---------- Detalhe e composição ----------

	@GetMapping("/professor/turmas/{id}/simulados/{sid}")
	public String exibir(@PathVariable Long id, @PathVariable Long sid, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(required = false) Long categoria, @RequestParam(required = false) Dificuldade dificuldade,
			@RequestParam(defaultValue = "meu") String origem, Model model) {
		Turma turma = turmas.daEquipe(id, eu.getId());
		Simulado simulado = simulados.doProfessor(id, sid, eu.getId());
		boolean temTentativas = simulados.temTentativas(sid);
		model.addAttribute("turma", turma);
		model.addAttribute("simulado", simulado);
		model.addAttribute("temTentativas", temTentativas);
		model.addAttribute("editavel", turma.isAtiva() && !temTentativas);
		model.addAttribute("pendencias", simulados.pendencias(simulado));
		model.addAttribute("caminhos", categorias.caminhos());
		model.addAttribute("arvore", categorias.arvore());
		model.addAttribute("dificuldades", Dificuldade.values());
		model.addAttribute("agora", clock.instant());
		model.addAttribute("fuso", FUSO);
		if (simulado.getModo() == ModoSimulado.MANUAL) {
			var escolhidas = simulados.questoesEscolhidas(simulado);
			model.addAttribute("escolhidas", escolhidas);
			Set<Long> jaEstao = new HashSet<>(simulado.getQuestaoIds());
			var filtro = new QuestaoService.Filtro(categoria, dificuldade, false);
			model.addAttribute("filtro", filtro);
			boolean geral = "geral".equals(origem);
			model.addAttribute("origem", geral ? "geral" : "meu");
			var lista = geral ? questoes.doBancoGeral(filtro) : questoes.doProfessor(turma.getProfessorId(), filtro);
			model.addAttribute("banco", lista.stream().filter(q -> !jaEstao.contains(q.getId())).toList());
		} else {
			model.addAttribute("itens", simulados.regrasComOpcoes(simulado));
		}
		return "professor/simulado";
	}

	@PostMapping("/professor/turmas/{id}/simulados/{sid}/questoes")
	public String adicionarQuestoes(@PathVariable Long id, @PathVariable Long sid,
			@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam(name = "questao", required = false) List<Long> ids,
			RedirectAttributes redirect) {
		if (ids == null || ids.isEmpty()) {
			redirect.addFlashAttribute("erro", "Marque ao menos uma questão do banco.");
			return detalhe(id, sid) + "#banco";
		}
		return executar(redirect, id, sid, "escolhidas", () -> {
			int n = simulados.adicionarQuestoes(id, sid, eu.getId(), ids);
			redirect.addFlashAttribute("sucesso", n == 1 ? "1 questão adicionada." : n + " questões adicionadas.");
		});
	}

	@PostMapping("/professor/turmas/{id}/simulados/{sid}/questoes/{qid}/remover")
	public String removerQuestao(@PathVariable Long id, @PathVariable Long sid, @PathVariable Long qid,
			@AuthenticationPrincipal UsuarioAutenticado eu, RedirectAttributes redirect) {
		return executar(redirect, id, sid, "escolhidas", () -> {
			simulados.removerQuestao(id, sid, eu.getId(), qid);
			redirect.addFlashAttribute("sucesso", "Questão retirada do simulado (ela continua no seu banco).");
		});
	}

	@PostMapping("/professor/turmas/{id}/simulados/{sid}/regras")
	public String adicionarRegra(@PathVariable Long id, @PathVariable Long sid,
			@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam(required = false) Long categoriaId,
			@RequestParam(required = false) Dificuldade dificuldade, @RequestParam(required = false) Integer quantidade,
			RedirectAttributes redirect) {
		return executar(redirect, id, sid, "regra", () -> {
			simulados.adicionarRegra(id, sid, eu.getId(), categoriaId, dificuldade, quantidade);
			redirect.addFlashAttribute("sucesso", "Item adicionado à regra de sorteio.");
		});
	}

	@PostMapping("/professor/turmas/{id}/simulados/{sid}/regras/{indice}/remover")
	public String removerRegra(@PathVariable Long id, @PathVariable Long sid, @PathVariable int indice,
			@AuthenticationPrincipal UsuarioAutenticado eu, RedirectAttributes redirect) {
		return executar(redirect, id, sid, "regra", () -> {
			simulados.removerRegra(id, sid, eu.getId(), indice);
			redirect.addFlashAttribute("sucesso", "Item retirado da regra.");
		});
	}

	@PostMapping("/professor/turmas/{id}/simulados/{sid}/publicar")
	public String publicar(@PathVariable Long id, @PathVariable Long sid, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam boolean publicar, RedirectAttributes redirect) {
		return executar(redirect, id, sid, null, () -> {
			simulados.publicar(id, sid, eu.getId(), publicar);
			redirect.addFlashAttribute("sucesso", publicar ? "Simulado publicado. Os alunos da turma já podem fazê-lo."
					: "Simulado voltou para rascunho. Os alunos deixam de vê-lo; tentativas feitas continuam guardadas.");
		});
	}

	@PostMapping("/professor/turmas/{id}/simulados/{sid}/excluir")
	public String excluir(@PathVariable Long id, @PathVariable Long sid, @AuthenticationPrincipal UsuarioAutenticado eu,
			RedirectAttributes redirect) {
		try {
			simulados.excluir(id, sid, eu.getId());
			redirect.addFlashAttribute("sucesso", "Simulado excluído.");
			return "redirect:/professor/turmas/" + id + "/simulados";
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			return detalhe(id, sid);
		}
	}

	// ---------- Resultados ----------

	@GetMapping("/professor/turmas/{id}/simulados/{sid}/resultados")
	public String resultados(@PathVariable Long id, @PathVariable Long sid, @AuthenticationPrincipal UsuarioAutenticado eu,
			Model model) {
		model.addAttribute("turma", turmas.daEquipe(id, eu.getId()));
		model.addAttribute("simulado", simulados.doProfessor(id, sid, eu.getId()));
		var porAluno = resultados.porAluno(id, sid);
		model.addAttribute("alunos", porAluno);
		model.addAttribute("resumo", ResultadoService.resumo(porAluno));
		model.addAttribute("questoes", resultados.porQuestao(sid));
		model.addAttribute("fuso", FUSO);
		return "professor/simulado-resultados";
	}

	private static String executar(RedirectAttributes redirect, Long id, Long sid, String ancora, Runnable acao) {
		try {
			acao.run();
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
		}
		return detalhe(id, sid) + (ancora == null ? "" : "#" + ancora);
	}

	private static String detalhe(Long id, Long sid) {
		return "redirect:/professor/turmas/" + id + "/simulados/" + sid;
	}
}
