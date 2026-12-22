package volvet.educahub.turma.web;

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
import volvet.educahub.identidade.usuario.UsuarioRepository;
import volvet.educahub.turma.IngressoService;
import volvet.educahub.turma.SituacaoMatricula;
import volvet.educahub.turma.LinkTurmaService;

/** Página pública do link da turma (/t/{token}). */
@Controller
@RequiredArgsConstructor
public class LinkTurmaController {

	private final LinkTurmaService links;
	private final IngressoService ingresso;
	private final UsuarioRepository usuarios;

	@GetMapping("/t/{token}")
	public String exibir(@PathVariable String token, @AuthenticationPrincipal UsuarioAutenticado logado, Model model) {
		return links.resolver(token).map(valido -> {
			model.addAttribute("turma", valido.turma());
			model.addAttribute("professor", usuarios.findById(valido.turma().getProfessorId()).map(u -> u.getNome()).orElse(""));
			model.addAttribute("token", token);
			model.addAttribute("logado", logado);
			return "auth/link-turma";
		}).orElse("auth/link-invalido");
	}

	/** Exige login (SegurancaConfig): depois de entrar, volta para a página do link. */
	@GetMapping("/t/{token}/entrar")
	public String entrar(@PathVariable String token) {
		return "redirect:/t/" + token;
	}

	@PostMapping("/t/{token}")
	public String pedirSemLogin(@PathVariable String token, @RequestParam(defaultValue = "") String nome,
			@RequestParam(defaultValue = "") String email, RedirectAttributes redirect) {
		try {
			ingresso.pedirPeloLinkSemLogin(token, nome, email);
			redirect.addFlashAttribute("enviado", true);
		} catch (IngressoService.LinkInvalidoException ex) {
			return "redirect:/t/" + token;
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			redirect.addFlashAttribute("nome", nome);
			redirect.addFlashAttribute("email", email);
		}
		return "redirect:/t/" + token;
	}

	@PostMapping("/t/{token}/solicitar")
	public String solicitar(@PathVariable String token, @AuthenticationPrincipal UsuarioAutenticado logado,
			RedirectAttributes redirect) {
		try {
			var matricula = ingresso.solicitarPeloLink(token, logado.getId());
			if (matricula.getSituacao() == SituacaoMatricula.APROVADA) {
				redirect.addFlashAttribute("sucesso", "Pronto! Você já faz parte da turma.");
				return "redirect:/aluno/turmas/" + matricula.getTurmaId();
			}
			redirect.addFlashAttribute("sucesso", "Solicitação enviada. O professor vai analisar seu pedido de matrícula.");
			return "redirect:/aluno/turmas";
		} catch (IngressoService.LinkInvalidoException ex) {
			return "redirect:/t/" + token;
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			return "redirect:/t/" + token;
		}
	}
}
