package volvet.educahub.perfil.web;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.identidade.usuario.UsuarioService;
import volvet.educahub.perfil.AreaAtuacao;
import volvet.educahub.perfil.GrupoTecnologia;
import volvet.educahub.perfil.NivelCarreira;
import volvet.educahub.perfil.NivelFormacao;
import volvet.educahub.perfil.NivelHabilidade;
import volvet.educahub.perfil.Objetivo;
import volvet.educahub.perfil.Perfil;
import volvet.educahub.perfil.PerfilService;
import volvet.educahub.perfil.PerfilService.DadosCurso;
import volvet.educahub.perfil.PerfilService.DadosExperiencia;
import volvet.educahub.perfil.PerfilService.DadosFormacao;
import volvet.educahub.perfil.PerfilService.DadosPessoais;
import volvet.educahub.perfil.PerfilService.MomentoAtual;
import volvet.educahub.perfil.SituacaoFormacao;
import volvet.educahub.perfil.SituacaoProfissional;
import volvet.educahub.perfil.TecnologiaPerfil;
import volvet.educahub.perfil.TecnologiaService;
import volvet.educahub.perfil.TempoExperiencia;
import volvet.educahub.perfil.TipoCurso;

/**
 * Meu Perfil em abas: Dados Pessoais, Profissional, Acadêmico, Meu Cartão e Segurança.
 * Cada aba grava sozinha. Senha e desativação continuam em MeuPerfilController.
 */
@Controller
@RequestMapping("/meu-perfil")
@RequiredArgsConstructor
public class PerfilController {

	static final List<String> ABAS = List.of("pessoais", "profissional", "academico", "cartao", "seguranca");

	private final PerfilService perfis;
	private final TecnologiaService tecnologias;
	private final UsuarioService usuarios;

	@GetMapping
	public String exibir(@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam(defaultValue = "pessoais") String aba,
			@RequestParam(required = false) Long experiencia, @RequestParam(required = false) Long formacao,
			@RequestParam(required = false) Long curso, Model model) {
		Long id = eu.getId();
		Perfil perfil = perfis.buscar(id).orElse(null);
		model.addAttribute("aba", ABAS.contains(aba) ? aba : "pessoais");
		model.addAttribute("usuario", usuarios.buscar(id));
		model.addAttribute("perfil", perfil);
		model.addAttribute("completude", perfis.completude(id));
		model.addAttribute("experiencias", perfis.experiencias(id));
		model.addAttribute("formacoes", perfis.formacoes(id));
		model.addAttribute("cursos", perfis.cursos(id));
		model.addAttribute("experienciaEmEdicao", experiencia == null ? null
				: perfis.experiencias(id).stream().filter(e -> e.getId().equals(experiencia)).findFirst().orElse(null));
		model.addAttribute("formacaoEmEdicao", formacao == null ? null
				: perfis.formacoes(id).stream().filter(f -> f.getId().equals(formacao)).findFirst().orElse(null));
		model.addAttribute("cursoEmEdicao", curso == null ? null
				: perfis.cursos(id).stream().filter(c -> c.getId().equals(curso)).findFirst().orElse(null));
		model.addAttribute("catalogo", tecnologias.catalogo());
		Map<Long, TecnologiaPerfil> minhas = perfil == null ? Map.of()
				: perfil.getTecnologias().stream().collect(Collectors.toMap(TecnologiaPerfil::getTecnologiaId, Function.identity()));
		model.addAttribute("minhasTecnologias", minhas);
		model.addAttribute("nomesTecnologias", tecnologias.porId(minhas.keySet()).entrySet().stream()
				.filter(e -> e.getValue().isAtiva())
				.sorted(Map.Entry.comparingByValue((a, b) -> a.getNome().compareToIgnoreCase(b.getNome())))
				.collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().getNome(), (a, b) -> a, java.util.LinkedHashMap::new)));
		model.addAttribute("interesses", perfil == null ? Set.of() : perfil.getInteresses());
		model.addAttribute("objetivosMarcados", perfil == null ? Set.of() : perfil.getObjetivos());
		model.addAttribute("cartao", perfis.cartao(id).orElse(null));
		model.addAttribute("situacoes", SituacaoProfissional.values());
		model.addAttribute("tempos", TempoExperiencia.values());
		model.addAttribute("areas", AreaAtuacao.values());
		model.addAttribute("niveisCarreira", NivelCarreira.values());
		model.addAttribute("niveisHabilidade", NivelHabilidade.values());
		model.addAttribute("objetivos", Objetivo.values());
		model.addAttribute("niveisFormacao", NivelFormacao.values());
		model.addAttribute("situacoesFormacao", SituacaoFormacao.values());
		model.addAttribute("tiposCurso", TipoCurso.values());
		model.addAttribute("grupos", GrupoTecnologia.values());
		return "perfil/meu-perfil";
	}

	@PostMapping("/pessoais")
	public String pessoais(@AuthenticationPrincipal UsuarioAutenticado eu, @ModelAttribute DadosPessoais dados,
			BindingResult binding, RedirectAttributes redirect) {
		return executar(redirect, binding, "pessoais", "Dados pessoais salvos.", () -> perfis.salvarDadosPessoais(eu.getId(), dados));
	}

	@PostMapping("/profissional")
	public String profissional(@AuthenticationPrincipal UsuarioAutenticado eu, @ModelAttribute MomentoAtual dados,
			BindingResult binding, RedirectAttributes redirect) {
		return executar(redirect, binding, "profissional", "Dados profissionais salvos.", () -> perfis.salvarMomentoAtual(eu.getId(), dados));
	}

	/** Lista inteira: tecnologia=<id> marcadas, nivel-<id> e ajuda-<id> de cada uma. */
	@PostMapping("/tecnologias")
	public String tecnologias(@AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(name = "tecnologia", required = false) List<Long> marcadas,
			@RequestParam(required = false) Long remover, @RequestParam MultiValueMap<String, String> parametros,
			RedirectAttributes redirect) {
		if (remover != null) {
			perfis.removerTecnologia(eu.getId(), remover);
			redirect.addFlashAttribute("sucesso", "Tecnologia removida.");
			return redirecionar("profissional");
		}
		List<Long> ids = marcadas == null ? List.of() : marcadas;
		Map<Long, NivelHabilidade> niveis = new HashMap<>();
		Set<Long> ajuda = new HashSet<>();
		for (Long id : ids) {
			String nivel = parametros.getFirst("nivel-" + id);
			if (nivel != null) {
				try {
					niveis.put(id, NivelHabilidade.valueOf(nivel));
				} catch (IllegalArgumentException ex) {
					// valor estranho: fica o padrão (básico)
				}
			}
			if (parametros.containsKey("ajuda-" + id)) {
				ajuda.add(id);
			}
		}
		return executar(redirect, null, "profissional", "Tecnologias salvas.",
				() -> perfis.salvarTecnologias(eu.getId(), ids, niveis, ajuda));
	}

	@PostMapping("/objetivos")
	public String objetivos(@AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(name = "objetivo", required = false) List<Objetivo> objetivos,
			@RequestParam(name = "interesse", required = false) List<Long> interesses, RedirectAttributes redirect) {
		return executar(redirect, null, "academico", "Objetivos e interesses salvos.",
				() -> perfis.salvarObjetivosEInteresses(eu.getId(), objetivos, interesses));
	}

	@PostMapping("/experiencias")
	public String experiencia(@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam(required = false) Long id,
			@ModelAttribute DadosExperiencia dados, BindingResult binding, RedirectAttributes redirect) {
		return executar(redirect, binding, "profissional", "Experiência salva.", () -> perfis.salvarExperiencia(eu.getId(), id, dados));
	}

	@PostMapping("/experiencias/{id}/remover")
	public String removerExperiencia(@AuthenticationPrincipal UsuarioAutenticado eu, @PathVariable Long id, RedirectAttributes redirect) {
		return executar(redirect, null, "profissional", "Experiência removida.", () -> perfis.removerExperiencia(eu.getId(), id));
	}

	@PostMapping("/formacoes")
	public String formacao(@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam(required = false) Long id,
			@ModelAttribute DadosFormacao dados, BindingResult binding, RedirectAttributes redirect) {
		return executar(redirect, binding, "academico", "Formação salva.", () -> perfis.salvarFormacao(eu.getId(), id, dados));
	}

	@PostMapping("/formacoes/{id}/remover")
	public String removerFormacao(@AuthenticationPrincipal UsuarioAutenticado eu, @PathVariable Long id, RedirectAttributes redirect) {
		return executar(redirect, null, "academico", "Formação removida.", () -> perfis.removerFormacao(eu.getId(), id));
	}

	@PostMapping("/cursos")
	public String curso(@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam(required = false) Long id,
			@ModelAttribute DadosCurso dados, BindingResult binding, RedirectAttributes redirect) {
		return executar(redirect, binding, "academico", "Curso ou certificação salvo.", () -> perfis.salvarCurso(eu.getId(), id, dados));
	}

	@PostMapping("/cursos/{id}/remover")
	public String removerCurso(@AuthenticationPrincipal UsuarioAutenticado eu, @PathVariable Long id, RedirectAttributes redirect) {
		return executar(redirect, null, "academico", "Curso ou certificação removido.", () -> perfis.removerCurso(eu.getId(), id));
	}

	@PostMapping("/sugerir-tecnologia")
	public String sugerir(@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam(defaultValue = "") String nome,
			@RequestParam(required = false) GrupoTecnologia grupo, @RequestParam(defaultValue = "profissional") String voltar,
			RedirectAttributes redirect) {
		return executar(redirect, null, ABAS.contains(voltar) ? voltar : "profissional",
				"Sugestão enviada. Quando o administrador aprovar, ela aparece no catálogo.",
				() -> tecnologias.sugerir(eu.getId(), nome, grupo));
	}

	private static String executar(RedirectAttributes redirect, BindingResult binding, String aba, String sucesso, Runnable acao) {
		if (binding != null && binding.hasErrors()) {
			redirect.addFlashAttribute("erro", "Confira os campos: há um valor em formato inválido (ano, carga horária ou opção).");
			return redirecionar(aba);
		}
		try {
			acao.run();
			redirect.addFlashAttribute("sucesso", sucesso);
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
		}
		return redirecionar(aba);
	}

	private static String redirecionar(String aba) {
		return "redirect:/meu-perfil?aba=" + aba;
	}
}
