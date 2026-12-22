package volvet.educahub.turma.web;

import java.time.Clock;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
import volvet.educahub.conteudo.ConteudoService;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.identidade.usuario.UsuarioRepository;
import volvet.educahub.simulado.TentativaService;
import volvet.educahub.turma.Matricula;
import volvet.educahub.turma.MatriculaService;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/** Turmas do ponto de vista do aluno: matrículas, solicitações e saída voluntária. */
@Controller
@RequestMapping("/aluno/turmas")
@RequiredArgsConstructor
public class AlunoTurmaController {

	private final MatriculaService matriculas;
	private final TurmaService turmas;
	private final UsuarioRepository usuarios;
	private final ConteudoService conteudo;
	private final TentativaService simulados;
	private final Clock clock;

	@GetMapping
	public String listar(@AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		var minhas = matriculas.doAluno(eu.getId());
		Map<Long, Turma> porId = minhas.stream().map(Matricula::getTurmaId).distinct().map(turmas::buscar)
				.collect(Collectors.toMap(Turma::getId, Function.identity()));
		model.addAttribute("matriculas", minhas);
		model.addAttribute("turmas", porId);
		model.addAttribute("fuso", ProfessorTurmaController.FUSO);
		return "aluno/turmas";
	}

	@GetMapping("/{id}")
	public String detalhe(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		if (!matriculas.temAcesso(id, eu.getId())) {
			throw new AccessDeniedException("Sem matrícula na turma");
		}
		Turma turma = turmas.buscar(id);
		model.addAttribute("turma", turma);
		model.addAttribute("professor", usuarios.findById(turma.getProfessorId()).map(u -> u.getNome()).orElse(""));
		model.addAttribute("podeSair", turma.isAtiva());
		var publicado = conteudo.publicado(id);
		model.addAttribute("secoes", publicado);
		model.addAttribute("arquivos", conteudo.arquivosDe(publicado));
		model.addAttribute("simulados", simulados.daTurma(id, eu.getId()));
		model.addAttribute("agora", clock.instant());
		model.addAttribute("fuso", ProfessorTurmaController.FUSO);
		return "aluno/turma";
	}

	@PostMapping("/{id}/sair")
	public String sair(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(defaultValue = "") String justificativa, RedirectAttributes redirect) {
		try {
			matriculas.sair(id, eu.getId(), justificativa);
			redirect.addFlashAttribute("sucesso", "Você saiu da turma. O professor foi avisado.");
			return "redirect:/aluno/turmas";
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			redirect.addFlashAttribute("justificativa", justificativa);
			return "redirect:/aluno/turmas/" + id;
		}
	}
}
