package volvet.educahub.simulado.web;

import java.time.Clock;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.simulado.Tentativa;
import volvet.educahub.simulado.TentativaService;
import volvet.educahub.simulado.TentativaService.SituacaoAluno;
import volvet.educahub.turma.Matricula;
import volvet.educahub.turma.MatriculaService;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/**
 * Simulados do ponto de vista do aluno. O acesso vem da matrícula na turma (conferido no serviço) e cada
 * tentativa só é vista pelo próprio aluno.
 */
@Controller
@RequiredArgsConstructor
public class AlunoSimuladoController {

	private final TentativaService tentativas;
	private final MatriculaService matriculas;
	private final TurmaService turmas;
	private final Clock clock;

	/** Simulados publicados de todas as turmas do aluno e o histórico de resultados. */
	@GetMapping("/aluno/simulados")
	public String visaoGeral(@AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		Map<Turma, List<SituacaoAluno>> porTurma = new LinkedHashMap<>();
		matriculas.doAluno(eu.getId()).stream().map(Matricula::getTurmaId).distinct()
				.filter(id -> matriculas.temAcesso(id, eu.getId()))
				.forEach(id -> {
					var lista = tentativas.daTurma(id, eu.getId());
					if (!lista.isEmpty()) {
						porTurma.put(turmas.buscar(id), lista);
					}
				});
		model.addAttribute("porTurma", porTurma);
		model.addAttribute("resultados", tentativas.resultadosDoAluno(eu.getId()));
		model.addAttribute("agora", clock.instant());
		model.addAttribute("fuso", ProfessorSimuladoController.FUSO);
		return "aluno/simulados";
	}

	@GetMapping("/aluno/turmas/{id}/simulados/{sid}")
	public String exibir(@PathVariable Long id, @PathVariable Long sid, @AuthenticationPrincipal UsuarioAutenticado eu,
			Model model) {
		model.addAttribute("turma", turmas.buscar(id));
		model.addAttribute("s", tentativas.situacao(id, sid, eu.getId()));
		model.addAttribute("fuso", ProfessorSimuladoController.FUSO);
		return "aluno/simulado";
	}

	@PostMapping("/aluno/turmas/{id}/simulados/{sid}/iniciar")
	public String iniciar(@PathVariable Long id, @PathVariable Long sid, @AuthenticationPrincipal UsuarioAutenticado eu,
			RedirectAttributes redirect) {
		try {
			Tentativa tentativa = tentativas.iniciar(id, sid, eu.getId());
			return "redirect:/aluno/tentativas/" + tentativa.getId();
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			return "redirect:/aluno/turmas/" + id + "/simulados/" + sid;
		}
	}

	/** Em andamento: a prova. Finalizada: o resultado com correção e justificativas. */
	@GetMapping("/aluno/tentativas/{tid}")
	public String tentativa(@PathVariable Long tid, @AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		var completa = tentativas.tentativa(tid, eu.getId());
		model.addAttribute("t", completa);
		model.addAttribute("fuso", ProfessorSimuladoController.FUSO);
		return completa.tentativa().isFinalizada() ? "aluno/tentativa-resultado" : "aluno/tentativa";
	}

	/** Salva a resposta a cada clique (chamado pelo JavaScript da página). */
	@PostMapping("/aluno/tentativas/{tid}/responder")
	@ResponseBody
	public ResponseEntity<String> responder(@PathVariable Long tid, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam int ordem, @RequestParam(required = false) Integer alternativa) {
		try {
			tentativas.responder(tid, eu.getId(), ordem, alternativa);
			return ResponseEntity.noContent().build();
		} catch (RegraNegocioException ex) {
			return ResponseEntity.status(409).body(ex.getMessage());
		}
	}

	/** Envio do formulário inteiro: "Salvar Respostas" (sem JavaScript) ou "Finalizar". */
	@PostMapping("/aluno/tentativas/{tid}")
	public String enviar(@PathVariable Long tid, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam Map<String, String> campos, @RequestParam(defaultValue = "salvar") String acao,
			RedirectAttributes redirect) {
		try {
			tentativas.responderTodas(tid, eu.getId(), respostas(campos));
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			return "redirect:/aluno/tentativas/" + tid;
		}
		if ("finalizar".equals(acao)) {
			Tentativa t = tentativas.finalizar(tid, eu.getId());
			redirect.addFlashAttribute("sucesso", "Simulado finalizado. Sua nota: " + t.getNota().toPlainString().replace('.', ',') + ".");
		} else {
			redirect.addFlashAttribute("sucesso", "Respostas salvas.");
		}
		return "redirect:/aluno/tentativas/" + tid;
	}

	/** Campos "q{ordem}" = índice da alternativa. */
	static Map<Integer, Integer> respostas(Map<String, String> campos) {
		Map<Integer, Integer> mapa = new HashMap<>();
		campos.forEach((nome, valor) -> {
			if (nome.matches("q\\d{1,4}") && valor != null && valor.matches("\\d{1,2}")) {
				mapa.put(Integer.parseInt(nome.substring(1)), Integer.parseInt(valor));
			}
		});
		return mapa;
	}
}
