package volvet.educahub.turma.web;

import java.time.Clock;
import java.time.ZoneId;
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
import volvet.educahub.compartilhado.config.AplicacaoProperties;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.convite.ConviteService;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.turma.AssistenteService;
import volvet.educahub.turma.CorTurma;
import volvet.educahub.turma.DadosTurma;
import volvet.educahub.turma.IngressoService;
import volvet.educahub.turma.LinkTurmaService;
import volvet.educahub.turma.MatriculaService;
import volvet.educahub.turma.MotivoSaida;
import volvet.educahub.turma.PreferenciasEmail;
import volvet.educahub.turma.SituacaoMatricula;
import volvet.educahub.turma.TipoTurma;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/**
 * Turmas do professor responsável. Dentro de uma turma, a equipe (professor e assistentes) usa as mesmas
 * telas; editar, encerrar e cuidar dos assistentes ficam só com o responsável.
 */
@Controller
@RequestMapping("/professor/turmas")
@RequiredArgsConstructor
public class ProfessorTurmaController {

	static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

	private final TurmaService turmas;
	private final LinkTurmaService links;
	private final MatriculaService matriculas;
	private final IngressoService ingresso;
	private final ConviteService convites;
	private final AssistenteService assistentes;
	private final AplicacaoProperties aplicacao;
	private final Clock clock;

	/** Preferências de e-mail como vieram da tela (checkbox desmarcado não é enviado: Boolean nulo = Não). */
	public record FormEmails(Boolean novoMaterial, Boolean materialAlterado, Boolean novoSimulado, Boolean novoComunicado,
			Boolean novaPublicacao, Boolean novoComentario) {

		static FormEmails de(PreferenciasEmail p) {
			return new FormEmails(p.novoMaterial(), p.materialAlterado(), p.novoSimulado(), p.novoComunicado(),
					p.novaPublicacao(), p.novoComentario());
		}

		PreferenciasEmail preferencias() {
			return new PreferenciasEmail(Boolean.TRUE.equals(novoMaterial), Boolean.TRUE.equals(materialAlterado),
					Boolean.TRUE.equals(novoSimulado), Boolean.TRUE.equals(novoComunicado),
					Boolean.TRUE.equals(novaPublicacao), Boolean.TRUE.equals(novoComentario));
		}
	}

	@GetMapping
	public String listar(@AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		var lista = turmas.doProfessor(eu.getId());
		model.addAttribute("turmas", lista);
		model.addAttribute("alunos", lista.stream().collect(java.util.stream.Collectors.toMap(Turma::getId,
				t -> matriculas.contar(t.getId(), SituacaoMatricula.APROVADA))));
		model.addAttribute("pendentes", lista.stream().collect(java.util.stream.Collectors.toMap(Turma::getId,
				t -> matriculas.contar(t.getId(), SituacaoMatricula.PENDENTE))));
		return "professor/turmas";
	}

	@GetMapping("/nova")
	public String nova(@RequestParam(defaultValue = "REGULAR") TipoTurma tipo, Model model) {
		model.addAttribute("cores", CorTurma.values());
		model.addAttribute("tipo", tipo);
		if (!model.containsAttribute("form")) {
			model.addAttribute("form", new FormTurma(null, null, null, null, CorTurma.VERDE));
		}
		if (!model.containsAttribute("emails")) {
			model.addAttribute("emails", FormEmails.de(PreferenciasEmail.padrao()));
		}
		return "professor/turma-form";
	}

	@PostMapping
	public String criar(@AuthenticationPrincipal UsuarioAutenticado eu, FormTurma form, FormEmails emails,
			@RequestParam(defaultValue = "REGULAR") TipoTurma tipo, RedirectAttributes redirect) {
		try {
			Turma turma = turmas.criar(eu.getId(), tipo, form.validar());
			turmas.definirPreferencias(turma.getId(), eu.getId(), emails.preferencias());
			redirect.addFlashAttribute("sucesso", "Turma criada. Agora gere o link ou convide os alunos.");
			return "redirect:/professor/turmas/" + turma.getId();
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			redirect.addFlashAttribute("form", form);
			redirect.addFlashAttribute("emails", emails);
			return "redirect:/professor/turmas/nova?tipo=" + tipo;
		}
	}

	@GetMapping("/{id}")
	public String detalhe(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		Turma turma = turmas.daEquipe(id, eu.getId());
		model.addAttribute("turma", turma);
		model.addAttribute("responsavel", turma.getProfessorId().equals(eu.getId()));
		model.addAttribute("assistentes", assistentes.ativos(id));
		model.addAttribute("historicoAssistentes", assistentes.historico(id));
		model.addAttribute("idsAssistentes", assistentes.ativos(id).stream().map(a -> a.assistente().getUsuarioId()).toList());
		model.addAttribute("bloqueados", turma.isComplementar() ? matriculas.bloqueados(id) : List.of());
		model.addAttribute("agora", clock.instant());
		model.addAttribute("fuso", FUSO);
		model.addAttribute("link", links.vigente(id).orElse(null));
		model.addAttribute("urlLink", links.vigente(id)
				.map(l -> UriComponentsBuilder.fromUri(aplicacao.getUrlPublica()).path("/t/{t}").buildAndExpand(l.getToken()).toUriString())
				.orElse(null));
		model.addAttribute("pendentes", matriculas.daTurma(id, SituacaoMatricula.PENDENTE));
		model.addAttribute("ativos", matriculas.daTurma(id, turma.isAtiva() ? SituacaoMatricula.APROVADA : SituacaoMatricula.ENCERRADA));
		model.addAttribute("historico", matriculas.historicoDaTurma(id));
		model.addAttribute("convites", convites.listarDaTurma(id));
		return "professor/turma";
	}

	@GetMapping("/{id}/editar")
	public String editar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		Turma turma = turmas.ativaDoProfessor(id, eu.getId());
		model.addAttribute("turma", turma);
		model.addAttribute("tipo", turma.getTipo());
		model.addAttribute("cores", CorTurma.values());
		if (!model.containsAttribute("form")) {
			model.addAttribute("form", new FormTurma(turma.getNome(), turma.getDisciplina(), turma.getCodigo(),
					turma.getDescricao(), turma.getCor()));
		}
		if (!model.containsAttribute("emails")) {
			model.addAttribute("emails", FormEmails.de(turma.getPreferenciasEmail()));
		}
		return "professor/turma-form";
	}

	@PostMapping("/{id}/editar")
	public String salvar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu, FormTurma form,
			FormEmails emails, RedirectAttributes redirect) {
		try {
			turmas.editar(id, eu.getId(), form.validar());
			turmas.definirPreferencias(id, eu.getId(), emails.preferencias());
			redirect.addFlashAttribute("sucesso", "Turma atualizada.");
			return "redirect:/professor/turmas/" + id;
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			redirect.addFlashAttribute("form", form);
			redirect.addFlashAttribute("emails", emails);
			return "redirect:/professor/turmas/" + id + "/editar";
		}
	}

	@PostMapping("/{id}/link")
	public String gerarLink(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(required = false) Integer limiteUsos, RedirectAttributes redirect) {
		return executar(id, redirect, "Link gerado. Ele vale por 7 dias; o link anterior, se havia, deixou de valer.",
				() -> links.gerar(id, eu.getId(), limiteUsos));
	}

	@PostMapping("/{id}/link/revogar")
	public String revogarLink(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu,
			RedirectAttributes redirect) {
		return executar(id, redirect, "Link revogado.", () -> links.revogar(id, eu.getId()));
	}

	@PostMapping("/{id}/convites")
	public String convidar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(defaultValue = "") String nome, @RequestParam(defaultValue = "") String email,
			RedirectAttributes redirect) {
		return executar(id, redirect, "Convite enviado para " + email.strip() + ". O link vale por 7 dias.",
				() -> ingresso.convidar(id, eu.getId(), nome, email));
	}

	@PostMapping("/{id}/convites/{conviteId}/revogar")
	public String revogarConvite(@PathVariable Long id, @PathVariable Long conviteId,
			@AuthenticationPrincipal UsuarioAutenticado eu, RedirectAttributes redirect) {
		return executar(id, redirect, "Convite revogado.", () -> {
			turmas.daEquipe(id, eu.getId());
			convites.revogarDeAluno(conviteId, id);
		});
	}

	@PostMapping("/{id}/matriculas/{matriculaId}/aprovar")
	public String aprovar(@PathVariable Long id, @PathVariable Long matriculaId,
			@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam(defaultValue = "") String voltar,
			RedirectAttributes redirect) {
		executar(id, redirect, "Matrícula aprovada. O aluno foi avisado por e-mail.",
				() -> matriculas.aprovar(matriculaId, eu.getId()));
		return voltar(id, voltar);
	}

	@PostMapping("/{id}/matriculas/{matriculaId}/recusar")
	public String recusar(@PathVariable Long id, @PathVariable Long matriculaId,
			@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam(defaultValue = "") String motivo,
			@RequestParam(defaultValue = "") String voltar, RedirectAttributes redirect) {
		executar(id, redirect, "Solicitação recusada. O aluno foi avisado por e-mail.",
				() -> matriculas.recusar(matriculaId, eu.getId(), motivo));
		return voltar(id, voltar);
	}

	@GetMapping("/{id}/aprovar-todas")
	public String confirmarAprovarTodas(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu,
			Model model) {
		model.addAttribute("turma", turmas.ativaDaEquipe(id, eu.getId()));
		model.addAttribute("pendentes", matriculas.daTurma(id, SituacaoMatricula.PENDENTE));
		model.addAttribute("acao", "aprovar-todas");
		return "professor/turma-acao";
	}

	@PostMapping("/{id}/aprovar-todas")
	public String aprovarTodas(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(defaultValue = "false") boolean confirmo, RedirectAttributes redirect) {
		if (!confirmo) {
			redirect.addFlashAttribute("erro", "Marque a confirmação para aprovar todas.");
			return "redirect:/professor/turmas/" + id + "/aprovar-todas";
		}
		try {
			int total = matriculas.aprovarTodas(id, eu.getId());
			redirect.addFlashAttribute("sucesso", total == 1 ? "1 matrícula aprovada." : total + " matrículas aprovadas.");
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
		}
		return "redirect:/professor/turmas/" + id;
	}

	@GetMapping("/{id}/matriculas/{matriculaId}/desligar")
	public String confirmarDesligar(@PathVariable Long id, @PathVariable Long matriculaId,
			@AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		model.addAttribute("turma", turmas.ativaDaEquipe(id, eu.getId()));
		model.addAttribute("linha", matriculas.daTurma(id, SituacaoMatricula.APROVADA).stream()
				.filter(l -> l.matricula().getId().equals(matriculaId)).findFirst()
				.orElseThrow(() -> new RegraNegocioException("Este aluno não está matriculado na turma.")));
		model.addAttribute("motivos", MotivoSaida.deDesligamento());
		model.addAttribute("acao", "desligar");
		return "professor/turma-acao";
	}

	@PostMapping("/{id}/matriculas/{matriculaId}/desligar")
	public String desligar(@PathVariable Long id, @PathVariable Long matriculaId,
			@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam(required = false) MotivoSaida motivo,
			@RequestParam(defaultValue = "") String comentario, RedirectAttributes redirect) {
		try {
			matriculas.desligar(matriculaId, eu.getId(), motivo, comentario);
			redirect.addFlashAttribute("sucesso", "Aluno desligado da turma. O histórico foi preservado.");
			return "redirect:/professor/turmas/" + id;
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			return "redirect:/professor/turmas/" + id + "/matriculas/" + matriculaId + "/desligar";
		}
	}

	@GetMapping("/{id}/encerrar")
	public String confirmarEncerrar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu,
			Model model) {
		model.addAttribute("turma", turmas.ativaDoProfessor(id, eu.getId()));
		model.addAttribute("acao", "encerrar");
		return "professor/turma-acao";
	}

	@PostMapping("/{id}/encerrar")
	public String encerrar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(defaultValue = "") String nomeConfirmacao, RedirectAttributes redirect) {
		try {
			turmas.encerrar(id, eu.getId(), nomeConfirmacao);
			redirect.addFlashAttribute("sucesso", "Turma encerrada. Os alunos mantêm acesso de consulta.");
			return "redirect:/professor/turmas/" + id;
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			return "redirect:/professor/turmas/" + id + "/encerrar";
		}
	}

	private String executar(Long id, RedirectAttributes redirect, String sucesso, Runnable acao) {
		try {
			acao.run();
			redirect.addFlashAttribute("sucesso", sucesso);
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
		}
		return "redirect:/professor/turmas/" + id;
	}

	// ---------- Assistentes (só o professor responsável) ----------

	@PostMapping("/{id}/assistentes")
	public String adicionarAssistente(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(defaultValue = "") String email, RedirectAttributes redirect) {
		return executar(id, redirect, "Assistente adicionado. Ele já vê a turma no perfil Assistente.",
				() -> assistentes.adicionarPorEmail(id, eu.getId(), email));
	}

	@PostMapping("/{id}/matriculas/{matriculaId}/promover")
	public String promover(@PathVariable Long id, @PathVariable Long matriculaId,
			@AuthenticationPrincipal UsuarioAutenticado eu, RedirectAttributes redirect) {
		return executar(id, redirect, "Aluno promovido a assistente. Ele continua aluno da turma.",
				() -> assistentes.promover(id, eu.getId(), matriculaId));
	}

	@PostMapping("/{id}/assistentes/{assistenteId}/remover")
	public String removerAssistente(@PathVariable Long id, @PathVariable Long assistenteId,
			@AuthenticationPrincipal UsuarioAutenticado eu, RedirectAttributes redirect) {
		return executar(id, redirect, "Papel de assistente retirado. O histórico foi preservado.",
				() -> assistentes.remover(id, eu.getId(), assistenteId));
	}

	// ---------- Bloqueio (turma complementar) ----------

	@PostMapping("/{id}/bloqueios")
	public String bloquear(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam Long usuarioId, @RequestParam(defaultValue = "") String motivo, RedirectAttributes redirect) {
		return executar(id, redirect, "Aluno bloqueado nesta turma. Ele não consegue entrar de novo até você retirar o bloqueio.",
				() -> matriculas.bloquear(id, usuarioId, eu.getId(), motivo));
	}

	@PostMapping("/{id}/bloqueios/{bloqueioId}/remover")
	public String desbloquear(@PathVariable Long id, @PathVariable Long bloqueioId,
			@AuthenticationPrincipal UsuarioAutenticado eu, RedirectAttributes redirect) {
		return executar(id, redirect, "Bloqueio retirado. A pessoa pode entrar de novo pelo link.",
				() -> matriculas.desbloquear(id, bloqueioId, eu.getId()));
	}

	private static String voltar(Long id, String voltar) {
		return "solicitacoes".equals(voltar) ? "redirect:/professor/solicitacoes" : "redirect:/professor/turmas/" + id;
	}

	/** Campos do formulário de turma. */
	public record FormTurma(String nome, String disciplina, String codigo, String descricao, CorTurma cor) {
		DadosTurma validar() {
			return DadosTurma.validar(nome, disciplina, codigo, descricao, cor);
		}
	}
}
