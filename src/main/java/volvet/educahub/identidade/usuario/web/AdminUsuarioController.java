package volvet.educahub.identidade.usuario.web;

import java.time.ZoneId;
import java.util.Arrays;

import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.email.RegistroEnvioEmailRepository;
import volvet.educahub.compartilhado.email.SituacaoEnvioEmail;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.usuario.ContaService;
import volvet.educahub.identidade.usuario.ContaService.Grupo;
import volvet.educahub.identidade.usuario.SituacaoUsuario;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;

/** ADMIN: lista de usuários, desativar e reativar contas (especificação 12) e registro de e-mails (11.1). */
@Controller
@RequiredArgsConstructor
public class AdminUsuarioController {

	static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
	private static final int PAGINA_EMAILS = 50;

	private final ContaService contas;
	private final RegistroEnvioEmailRepository registros;

	@GetMapping("/admin/usuarios")
	public String listar(@RequestParam(required = false) String busca, @RequestParam(required = false) String grupo,
			@RequestParam(required = false) String situacao, @RequestParam(defaultValue = "0") int pagina, Model model) {
		Grupo g = Arrays.stream(Grupo.values()).filter(x -> x.name().equals(grupo)).findFirst().orElse(Grupo.TODOS);
		SituacaoUsuario s = Arrays.stream(SituacaoUsuario.values()).filter(x -> x.name().equals(situacao)).findFirst()
				.orElse(null);
		model.addAttribute("pagina", contas.listar(busca, g, s, pagina));
		model.addAttribute("busca", busca);
		model.addAttribute("grupo", g);
		model.addAttribute("situacao", s);
		model.addAttribute("fuso", FUSO);
		return "admin/usuarios";
	}

	@GetMapping("/admin/usuarios/{id}")
	public String detalhe(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado admin, Model model) {
		model.addAttribute("usuario", contas.buscar(id));
		model.addAttribute("historico", contas.historico(id));
		model.addAttribute("nomes", contas.nomesDoHistorico(id));
		model.addAttribute("proprio", id.equals(admin.getId()));
		model.addAttribute("fuso", FUSO);
		return "admin/usuario";
	}

	@PostMapping("/admin/usuarios/{id}/desativar")
	public String desativar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado admin,
			@RequestParam(defaultValue = "") String justificativa, RedirectAttributes redirect) {
		try {
			contas.desativarPeloAdmin(id, admin.getId(), justificativa);
			redirect.addFlashAttribute("sucesso", "Conta desativada. A pessoa perde o acesso na próxima ação que fizer.");
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
		}
		return "redirect:/admin/usuarios/" + id;
	}

	@PostMapping("/admin/usuarios/{id}/reativar")
	public String reativar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado admin,
			RedirectAttributes redirect) {
		try {
			contas.reativarPeloAdmin(id, admin.getId());
			redirect.addFlashAttribute("sucesso", "Conta reativada.");
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
		}
		return "redirect:/admin/usuarios/" + id;
	}

	@GetMapping("/admin/emails")
	public String emails(@RequestParam(required = false) String busca, @RequestParam(required = false) String situacao,
			@RequestParam(defaultValue = "0") int pagina, Model model) {
		SituacaoEnvioEmail s = Arrays.stream(SituacaoEnvioEmail.values()).filter(x -> x.name().equals(situacao))
				.findFirst().orElse(null);
		String termo = busca == null || busca.isBlank() ? null : "%" + busca.strip().toLowerCase() + "%";
		model.addAttribute("pagina", registros.buscar(termo, s, PageRequest.of(Math.max(pagina, 0), PAGINA_EMAILS)));
		model.addAttribute("busca", busca);
		model.addAttribute("situacao", s);
		model.addAttribute("situacoes", SituacaoEnvioEmail.values());
		model.addAttribute("falhas", registros.countBySituacao(SituacaoEnvioEmail.FALHA));
		model.addAttribute("fuso", FUSO);
		return "admin/emails";
	}
}
