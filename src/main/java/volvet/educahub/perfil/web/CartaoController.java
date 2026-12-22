package volvet.educahub.perfil.web;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import lombok.RequiredArgsConstructor;
import volvet.educahub.perfil.PerfilService;

/**
 * Cartão de apresentação ao clicar no nome de alguém (fórum, comunicados, lista de alunos).
 * Qualquer usuário logado vê o cartão de qualquer usuário ativo (decisão de 15/12).
 * Com JavaScript, o cartão abre num painel lateral (/cartao); sem, abre a página inteira.
 */
@Controller
@RequiredArgsConstructor
public class CartaoController {

	private final PerfilService perfis;

	@GetMapping("/pessoas/{id}")
	public String pagina(@PathVariable Long id, Model model) {
		model.addAttribute("cartao", perfis.cartao(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
		return "perfil/pessoa";
	}

	@GetMapping("/pessoas/{id}/cartao")
	public String painel(@PathVariable Long id, Model model) {
		model.addAttribute("cartao", perfis.cartao(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
		return "fragments/cartao :: painel";
	}
}
