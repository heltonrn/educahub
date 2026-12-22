package volvet.educahub.identidade.convite;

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
import volvet.educahub.perfil.PerfilService;

/**
 * Aceite do convite.
 * - Sem conta: a pessoa define nome e senha e a conta nasce ativa.
 * - Convite de aluno para quem já tem conta: a pessoa entra e confirma (gera a solicitação).
 */
@Controller
@RequiredArgsConstructor
public class AceiteConviteController {

	private final ConviteService convites;
	private final PerfilService perfis;

	@GetMapping("/convite/{token}")
	public String exibir(@PathVariable String token, @AuthenticationPrincipal UsuarioAutenticado logado, Model model) {
		return convites.buscarPendente(token).map(convite -> {
			model.addAttribute("convite", convite);
			model.addAttribute("token", token);
			model.addAttribute("turma", convites.nomeDaTurma(convite));
			if (convite.getTipo() == TipoConvite.ALUNO && convites.contaExiste(convite)) {
				model.addAttribute("logadoComOutroEmail", logado != null && !logado.getEmail().equals(convite.getEmail()));
				model.addAttribute("logado", logado != null);
				model.addAttribute("reativar", convites.contaParaReativar(convite));
				return "auth/confirmar-convite";
			}
			if (!model.containsAttribute("nome")) {
				model.addAttribute("nome", convite.getNomeSugerido());
			}
			return "auth/aceitar-convite";
		}).orElse("auth/link-invalido");
	}

	@PostMapping("/convite/{token}")
	public String aceitar(@PathVariable String token, @RequestParam(defaultValue = "") String nome,
			@RequestParam(defaultValue = "") String senha, @RequestParam(defaultValue = "") String confirmacao,
			Model model, RedirectAttributes redirect) {
		try {
			var convite = convites.buscarPendente(token).orElseThrow(ConviteService.LinkInvalidoException::new);
			var usuario = convites.aceitar(token, nome, senha, confirmacao);
			// No primeiro acesso, a pessoa vê a apresentação rápida (etapa 2 do cadastro, opcional).
			perfis.marcarApresentacaoPendente(usuario.getId());
			redirect.addFlashAttribute("sucesso", convite.getTipo() == TipoConvite.ALUNO
					? "Conta criada e solicitação de matrícula enviada ao professor. Entre com seu e-mail e a senha que você definiu."
					: "Conta criada. Entre com seu e-mail e a senha que você acabou de definir.");
			return "redirect:/login";
		} catch (ConviteService.LinkInvalidoException ex) {
			return "auth/link-invalido";
		} catch (RegraNegocioException ex) {
			model.addAttribute("erro", ex.getMessage());
			model.addAttribute("nome", nome);
			return exibir(token, null, model);
		}
	}

	/** Exige login (SegurancaConfig): depois de entrar, volta para a página do convite. */
	@GetMapping("/convite/{token}/entrar")
	public String entrar(@PathVariable String token) {
		return "redirect:/convite/" + token;
	}

	/** Conta desativada pela própria pessoa: a senha confirma a identidade e a conta volta (sem login prévio). */
	@PostMapping("/convite/{token}/reativar")
	public String reativar(@PathVariable String token, @RequestParam(defaultValue = "") String senha, Model model,
			RedirectAttributes redirect) {
		try {
			convites.reativarEConfirmar(token, senha);
			redirect.addFlashAttribute("sucesso", "Conta reativada. Entre com seu e-mail e sua senha. Em turma regular, o professor ainda vai analisar seu pedido.");
			return "redirect:/login";
		} catch (ConviteService.LinkInvalidoException ex) {
			return "auth/link-invalido";
		} catch (RegraNegocioException ex) {
			model.addAttribute("erro", ex.getMessage());
			return exibir(token, null, model);
		}
	}

	@PostMapping("/convite/{token}/confirmar")
	public String confirmar(@PathVariable String token, @AuthenticationPrincipal UsuarioAutenticado logado,
			Model model, RedirectAttributes redirect) {
		try {
			convites.confirmarComConta(token, logado.getId());
			redirect.addFlashAttribute("sucesso", "Pronto. Em turma regular, o professor ainda vai analisar seu pedido; em turma complementar, você já está dentro.");
			return "redirect:/aluno/turmas";
		} catch (ConviteService.LinkInvalidoException ex) {
			return "auth/link-invalido";
		} catch (RegraNegocioException ex) {
			model.addAttribute("erro", ex.getMessage());
			return exibir(token, logado, model);
		}
	}
}
