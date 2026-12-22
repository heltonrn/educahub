package volvet.educahub.notificacao.web;

import java.time.ZoneId;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import lombok.RequiredArgsConstructor;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.notificacao.NotificacaoService;

/** Caixa de notificações (sino). */
@Controller
@RequiredArgsConstructor
public class NotificacaoController {

	private final NotificacaoService notificacoes;

	@GetMapping("/notificacoes")
	public String listar(@AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		model.addAttribute("notificacoes", notificacoes.recentes(eu.getId()));
		model.addAttribute("fuso", ZoneId.of("America/Sao_Paulo"));
		return "notificacoes";
	}

	/** Abre o destino e marca como lida. O link é sempre interno (gravado pelo sistema). */
	@PostMapping("/notificacoes/{id}/abrir")
	public String abrir(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu) {
		String destino = notificacoes.abrir(id, eu.getId());
		return "redirect:" + (destino.startsWith("/") && !destino.startsWith("//") ? destino : "/notificacoes");
	}

	@PostMapping("/notificacoes/ler-todas")
	public String lerTodas(@AuthenticationPrincipal UsuarioAutenticado eu, RedirectAttributes redirect) {
		int n = notificacoes.lerTodas(eu.getId());
		redirect.addFlashAttribute("sucesso", n == 0 ? "Não havia notificações por ler." : "Todas as notificações foram marcadas como lidas.");
		return "redirect:/notificacoes";
	}
}
