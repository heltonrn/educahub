package volvet.educahub.identidade.usuario;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;

/** Meu Perfil, aba Segurança: troca de senha e desativação voluntária. As outras abas ficam em perfil.web.PerfilController. */
@Controller
@RequiredArgsConstructor
public class MeuPerfilController {

	private final UsuarioService usuarios;
	private final ContaService contas;

	@PostMapping("/meu-perfil/senha")
	public String trocarSenha(@AuthenticationPrincipal UsuarioAutenticado autenticado,
			@RequestParam(defaultValue = "") String senhaAtual, @RequestParam(defaultValue = "") String senha,
			@RequestParam(defaultValue = "") String confirmacao, RedirectAttributes redirect) {
		try {
			usuarios.trocarSenha(autenticado.getId(), senhaAtual, senha, confirmacao);
			redirect.addFlashAttribute("sucesso",
					"Senha alterada. Os outros dispositivos em que você marcou \"Lembrar de mim\" vão pedir login de novo.");
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
		}
		return "redirect:/meu-perfil?aba=seguranca";
	}

	/** Desativação voluntária (especificação 4.3). A sessão cai na próxima requisição (ContaAtivaFilter). */
	@PostMapping("/meu-perfil/desativar")
	public String desativar(@AuthenticationPrincipal UsuarioAutenticado autenticado,
			@RequestParam(defaultValue = "") String senha, @RequestParam(defaultValue = "") String confirmacao,
			RedirectAttributes redirect) {
		try {
			contas.desativarPropria(autenticado.getId(), senha, confirmacao);
			return "redirect:/login?desativada";
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			return "redirect:/meu-perfil?aba=seguranca";
		}
	}
}
