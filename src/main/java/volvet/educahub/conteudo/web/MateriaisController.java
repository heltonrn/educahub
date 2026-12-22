package volvet.educahub.conteudo.web;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import lombok.RequiredArgsConstructor;
import volvet.educahub.conteudo.ConteudoService;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.turma.PainelTurmas;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/**
 * Lista "Materiais" do menu: os materiais mais recentes de todas as turmas da pessoa, com link
 * para o lugar do material na turma. Equipe vê também rascunhos; aluno só o publicado.
 */
@Controller
@RequiredArgsConstructor
public class MateriaisController {

	static final int LIMITE = 60;

	private final ConteudoService conteudo;
	private final TurmaService turmas;
	private final PainelTurmas painel;

	@GetMapping("/materiais")
	public String listar(@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam(required = false) String como,
			Model model) {
		Map<Long, Turma> equipe = new LinkedHashMap<>();
		turmas.doProfessor(eu.getId()).forEach(t -> equipe.put(t.getId(), t));
		turmas.comoAssistente(eu.getId()).forEach(t -> equipe.putIfAbsent(t.getId(), t));
		boolean comoEquipe = "equipe".equals(como) || (como == null && !equipe.isEmpty());
		Map<Long, Turma> lista = new LinkedHashMap<>();
		if (comoEquipe) {
			lista.putAll(equipe);
		} else {
			painel.doAluno(eu.getId()).forEach(t -> lista.put(t.getId(), t));
		}
		model.addAttribute("itens", conteudo.recentes(lista.keySet(), comoEquipe, LIMITE));
		model.addAttribute("turmas", lista);
		model.addAttribute("equipe", comoEquipe);
		model.addAttribute("limite", LIMITE);
		model.addAttribute("fuso", ProfessorConteudoController.FUSO);
		return "materiais";
	}
}
