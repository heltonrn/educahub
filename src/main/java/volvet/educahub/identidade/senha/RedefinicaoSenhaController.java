package volvet.educahub.identidade.senha;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;

@Controller
@RequiredArgsConstructor
public class RedefinicaoSenhaController {

	private final RedefinicaoSenhaService redefinicao;

	@GetMapping("/senha/esqueci")
	public String esqueci() {
		return "auth/esqueci-senha";
	}

	@PostMapping("/senha/esqueci")
	public String solicitar(@RequestParam(defaultValue = "") String email, RedirectAttributes redirect) {
		redefinicao.solicitar(email);
		redirect.addFlashAttribute("enviado", true);
		return "redirect:/senha/esqueci";
	}

	@GetMapping("/senha/redefinir/{token}")
	public String exibir(@PathVariable String token, Model model) {
		if (!redefinicao.linkValido(token)) {
			return "auth/link-invalido";
		}
		model.addAttribute("token", token);
		return "auth/redefinir-senha";
	}

	@PostMapping("/senha/redefinir/{token}")
	public String redefinir(@PathVariable String token, @RequestParam(defaultValue = "") String senha,
			@RequestParam(defaultValue = "") String confirmacao, Model model, RedirectAttributes redirect) {
		try {
			if (!redefinicao.redefinir(token, senha, confirmacao)) {
				return "auth/link-invalido";
			}
		} catch (RegraNegocioException ex) {
			model.addAttribute("erro", ex.getMessage());
			model.addAttribute("token", token);
			return "auth/redefinir-senha";
		}
		redirect.addFlashAttribute("sucesso", "Senha alterada. Entre com a nova senha.");
		return "redirect:/login";
	}
}
