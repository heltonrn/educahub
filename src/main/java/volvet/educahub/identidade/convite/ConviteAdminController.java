package volvet.educahub.identidade.convite;

import java.time.Clock;
import java.time.ZoneId;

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

/** Convites de professores (acesso restrito a ADMIN em SegurancaConfig). */
@Controller
@RequestMapping("/admin/convites")
@RequiredArgsConstructor
public class ConviteAdminController {

	private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

	private final ConviteService convites;
	private final Clock clock;

	@GetMapping
	public String listar(Model model) {
		model.addAttribute("convites", convites.listar());
		model.addAttribute("agora", clock.instant());
		model.addAttribute("fuso", FUSO);
		return "admin/convites";
	}

	@PostMapping
	public String convidar(@RequestParam(defaultValue = "") String nome, @RequestParam(defaultValue = "") String email,
			RedirectAttributes redirect) {
		try {
			var resultado = convites.convidarProfessor(nome, email);
			redirect.addFlashAttribute("sucesso", resultado == ConviteService.Resultado.PAPEL_CONCEDIDO
					? "Este e-mail já tinha conta: o acesso de professor foi liberado e a pessoa foi avisada por e-mail."
					: "Convite enviado. O link vale por 7 dias.");
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			redirect.addFlashAttribute("nome", nome);
			redirect.addFlashAttribute("email", email);
		}
		return "redirect:/admin/convites";
	}

	@PostMapping("/{id}/reenviar")
	public String reenviar(@PathVariable Long id, RedirectAttributes redirect) {
		try {
			convites.reenviar(id);
			redirect.addFlashAttribute("sucesso", "Convite reenviado com um link novo. O link anterior deixou de valer.");
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
		}
		return "redirect:/admin/convites";
	}

	@PostMapping("/{id}/revogar")
	public String revogar(@PathVariable Long id, RedirectAttributes redirect) {
		try {
			convites.revogar(id);
			redirect.addFlashAttribute("sucesso", "Convite revogado. O link deixou de valer.");
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
		}
		return "redirect:/admin/convites";
	}
}
