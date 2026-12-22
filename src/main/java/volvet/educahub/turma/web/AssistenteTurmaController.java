package volvet.educahub.turma.web;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import lombok.RequiredArgsConstructor;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.turma.PainelTurmas;

/**
 * Lista das turmas em que o usuário atua como assistente. As telas de cada turma
 * são as mesmas do professor (/professor/turmas/{id}/...), liberadas para a equipe.
 */
@Controller
@RequiredArgsConstructor
public class AssistenteTurmaController {

	private final PainelTurmas painel;

	@GetMapping("/assistente/turmas")
	public String turmas(Authentication autenticacao, Model model) {
		UsuarioAutenticado usuario = (UsuarioAutenticado) autenticacao.getPrincipal();
		model.addAttribute("turmasAssistente", painel.assistente(usuario.getId()));
		return "assistente/turmas";
	}
}
