package volvet.educahub.turma.web;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import lombok.RequiredArgsConstructor;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.turma.MatriculaService;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/** Solicitações pendentes de todas as turmas do professor, num lugar só. */
@Controller
@RequiredArgsConstructor
public class ProfessorSolicitacoesController {

	private final MatriculaService matriculas;
	private final TurmaService turmas;

	@GetMapping("/professor/solicitacoes")
	public String listar(@AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		Map<Long, Turma> porId = turmas.doProfessor(eu.getId()).stream()
				.collect(Collectors.toMap(Turma::getId, Function.identity()));
		model.addAttribute("pendentes", matriculas.pendentesDoProfessor(eu.getId()));
		model.addAttribute("turmas", porId);
		model.addAttribute("fuso", ProfessorTurmaController.FUSO);
		return "professor/solicitacoes";
	}
}
