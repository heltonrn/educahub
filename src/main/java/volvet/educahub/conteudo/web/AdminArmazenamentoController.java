package volvet.educahub.conteudo.web;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.conteudo.armazenamento.ConfiguracaoArmazenamentoService;
import volvet.educahub.conteudo.armazenamento.ConsumoArmazenamento;
import volvet.educahub.conteudo.armazenamento.FormatoArquivo;

/** Limites de armazenamento e consulta de consumo (ADMIN). */
@Controller
@RequestMapping("/admin/armazenamento")
@RequiredArgsConstructor
public class AdminArmazenamentoController {

	private final ConfiguracaoArmazenamentoService configuracao;
	private final ConsumoArmazenamento consumo;

	@GetMapping
	public String exibir(Model model) {
		model.addAttribute("config", configuracao.atual());
		model.addAttribute("formatos", FormatoArquivo.values());
		model.addAttribute("teto", ConfiguracaoArmazenamentoService.TETO_ARQUIVO_MB);
		model.addAttribute("total", consumo.total());
		model.addAttribute("porProfessor", consumo.porProfessor());
		model.addAttribute("porTurma", consumo.porTurma());
		return "admin/armazenamento";
	}

	@PostMapping
	public String salvar(@RequestParam(required = false) Integer maxArquivoMb,
			@RequestParam(required = false) Integer limiteTurmaMb, @RequestParam(required = false) Integer limiteProfessorMb,
			@RequestParam(required = false) List<FormatoArquivo> formatos, RedirectAttributes redirect) {
		try {
			Set<FormatoArquivo> escolhidos = formatos == null || formatos.isEmpty() ? EnumSet.noneOf(FormatoArquivo.class)
					: EnumSet.copyOf(formatos);
			configuracao.alterar(maxArquivoMb, limiteTurmaMb, limiteProfessorMb, escolhidos);
			redirect.addFlashAttribute("sucesso", "Limites salvos. Eles valem para os próximos envios; arquivos já enviados não são afetados.");
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
		}
		return "redirect:/admin/armazenamento";
	}
}
