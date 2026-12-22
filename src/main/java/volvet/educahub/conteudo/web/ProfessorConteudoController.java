package volvet.educahub.conteudo.web;

import java.time.ZoneId;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.conteudo.ConteudoService;
import volvet.educahub.conteudo.DadosMaterial;
import volvet.educahub.conteudo.Material;
import volvet.educahub.conteudo.TipoMaterial;
import volvet.educahub.conteudo.armazenamento.ArquivoService;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/** Conteúdo da turma (tópicos e materiais), do ponto de vista do professor responsável. */
@Controller
@RequestMapping("/professor/turmas/{id}/conteudo")
@RequiredArgsConstructor
public class ProfessorConteudoController {

	static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

	private final ConteudoService conteudo;
	private final TurmaService turmas;
	private final ArquivoService arquivos;

	@GetMapping
	public String exibir(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		Turma turma = turmas.daEquipe(id, eu.getId());
		var lista = conteudo.doProfessor(id, eu.getId());
		model.addAttribute("turma", turma);
		model.addAttribute("secoes", lista);
		model.addAttribute("arquivos", conteudo.arquivosDe(lista));
		model.addAttribute("uso", arquivos.uso(id, turma.getProfessorId()));
		model.addAttribute("tipos", TipoMaterial.values());
		model.addAttribute("fuso", FUSO);
		return "professor/conteudo";
	}

	// ---------- Tópicos ----------

	@PostMapping("/topicos")
	public String criarTopico(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(defaultValue = "") String titulo, @RequestParam(defaultValue = "") String descricao,
			RedirectAttributes redirect) {
		try {
			var topico = conteudo.criarTopico(id, eu.getId(), titulo, descricao);
			redirect.addFlashAttribute("sucesso", "Tópico criado como rascunho. Adicione materiais e publique quando estiver pronto.");
			return voltar(id, "topico-" + topico.getId());
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			redirect.addFlashAttribute("novoTitulo", titulo);
			redirect.addFlashAttribute("novaDescricao", descricao);
			return voltar(id, "novo-topico");
		}
	}

	@GetMapping("/topicos/{topicoId}/editar")
	public String editarTopico(@PathVariable Long id, @PathVariable Long topicoId,
			@AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		model.addAttribute("turma", turmas.ativaDaEquipe(id, eu.getId()));
		model.addAttribute("topico", conteudo.topico(id, topicoId, eu.getId()));
		return "professor/topico-form";
	}

	@PostMapping("/topicos/{topicoId}/editar")
	public String salvarTopico(@PathVariable Long id, @PathVariable Long topicoId,
			@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam(defaultValue = "") String titulo,
			@RequestParam(defaultValue = "") String descricao, RedirectAttributes redirect) {
		try {
			conteudo.editarTopico(id, topicoId, eu.getId(), titulo, descricao);
			redirect.addFlashAttribute("sucesso", "Tópico atualizado.");
			return voltar(id, "topico-" + topicoId);
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			return "redirect:/professor/turmas/" + id + "/conteudo/topicos/" + topicoId + "/editar";
		}
	}

	@PostMapping("/topicos/{topicoId}/publicar")
	public String publicarTopico(@PathVariable Long id, @PathVariable Long topicoId,
			@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam boolean publicar, RedirectAttributes redirect) {
		return executar(redirect, id, "topico-" + topicoId, publicar ? "Tópico publicado. Os alunos já veem os materiais publicados dele."
				: "Tópico voltou para rascunho. Os alunos deixam de vê-lo.",
				() -> conteudo.publicarTopico(id, topicoId, eu.getId(), publicar));
	}

	@PostMapping("/topicos/{topicoId}/mover")
	public String moverTopico(@PathVariable Long id, @PathVariable Long topicoId,
			@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam String direcao, RedirectAttributes redirect) {
		return executar(redirect, id, "topico-" + topicoId, null,
				() -> conteudo.moverTopico(id, topicoId, eu.getId(), "subir".equals(direcao)));
	}

	@PostMapping("/topicos/{topicoId}/excluir")
	public String excluirTopico(@PathVariable Long id, @PathVariable Long topicoId,
			@AuthenticationPrincipal UsuarioAutenticado eu, RedirectAttributes redirect) {
		return executar(redirect, id, "topico-" + topicoId, "Tópico excluído.",
				() -> conteudo.excluirTopico(id, topicoId, eu.getId()));
	}

	// ---------- Materiais ----------

	@GetMapping("/topicos/{topicoId}/materiais/novo")
	public String novoMaterial(@PathVariable Long id, @PathVariable Long topicoId, @RequestParam TipoMaterial tipo,
			@AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		Turma turma = turmas.ativaDaEquipe(id, eu.getId());
		model.addAttribute("turma", turma);
		model.addAttribute("topico", conteudo.topico(id, topicoId, eu.getId()));
		model.addAttribute("tipo", tipo);
		prepararFormulario(model, turma);
		if (!model.containsAttribute("form")) {
			model.addAttribute("form", new DadosMaterial(null, null, null, null));
		}
		return "professor/material-form";
	}

	@PostMapping("/topicos/{topicoId}/materiais")
	public String criarMaterial(@PathVariable Long id, @PathVariable Long topicoId,
			@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam TipoMaterial tipo, DadosMaterial form,
			@RequestParam(required = false) MultipartFile arquivo, @RequestParam(defaultValue = "rascunho") String acao,
			RedirectAttributes redirect) {
		try {
			boolean publicar = "publicar".equals(acao);
			Material material = conteudo.criarMaterial(id, topicoId, eu.getId(), tipo, form, arquivo, publicar);
			redirect.addFlashAttribute("sucesso", publicar ? "Material publicado." : "Material salvo como rascunho.");
			return voltar(id, "material-" + material.getId());
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			redirect.addFlashAttribute("form", form);
			return "redirect:/professor/turmas/" + id + "/conteudo/topicos/" + topicoId + "/materiais/novo?tipo=" + tipo;
		}
	}

	@GetMapping("/materiais/{materialId}/editar")
	public String editarMaterial(@PathVariable Long id, @PathVariable Long materialId,
			@AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		Turma turma = turmas.ativaDaEquipe(id, eu.getId());
		Material material = conteudo.material(id, materialId, eu.getId());
		model.addAttribute("turma", turma);
		model.addAttribute("topico", conteudo.topico(id, material.getTopicoId(), eu.getId()));
		model.addAttribute("material", material);
		model.addAttribute("tipo", material.getTipo());
		prepararFormulario(model, turma);
		if (material.getArquivoId() != null) {
			model.addAttribute("arquivoAtual", arquivos.buscar(material.getArquivoId()));
		}
		if (!model.containsAttribute("form")) {
			model.addAttribute("form", new DadosMaterial(material.getTitulo(), material.getDescricao(), material.getUrl(),
					material.getConteudoHtml()));
		}
		return "professor/material-form";
	}

	@PostMapping("/materiais/{materialId}/editar")
	public String salvarMaterial(@PathVariable Long id, @PathVariable Long materialId,
			@AuthenticationPrincipal UsuarioAutenticado eu, DadosMaterial form,
			@RequestParam(required = false) MultipartFile arquivo, RedirectAttributes redirect) {
		try {
			conteudo.editarMaterial(id, materialId, eu.getId(), form, arquivo);
			redirect.addFlashAttribute("sucesso", "Material atualizado.");
			return voltar(id, "material-" + materialId);
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			redirect.addFlashAttribute("form", form);
			return "redirect:/professor/turmas/" + id + "/conteudo/materiais/" + materialId + "/editar";
		}
	}

	@PostMapping("/materiais/{materialId}/publicar")
	public String publicarMaterial(@PathVariable Long id, @PathVariable Long materialId,
			@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam boolean publicar, RedirectAttributes redirect) {
		return executar(redirect, id, "material-" + materialId, publicar ? "Material publicado." : "Material voltou para rascunho.",
				() -> conteudo.publicarMaterial(id, materialId, eu.getId(), publicar));
	}

	@PostMapping("/materiais/{materialId}/mover")
	public String moverMaterial(@PathVariable Long id, @PathVariable Long materialId,
			@AuthenticationPrincipal UsuarioAutenticado eu, @RequestParam String direcao, RedirectAttributes redirect) {
		return executar(redirect, id, "material-" + materialId, null,
				() -> conteudo.moverMaterial(id, materialId, eu.getId(), "subir".equals(direcao)));
	}

	@PostMapping("/materiais/{materialId}/excluir")
	public String excluirMaterial(@PathVariable Long id, @PathVariable Long materialId,
			@AuthenticationPrincipal UsuarioAutenticado eu, RedirectAttributes redirect) {
		return executar(redirect, id, null, "Material excluído.",
				() -> conteudo.excluirMaterial(id, materialId, eu.getId()));
	}

	private void prepararFormulario(Model model, Turma turma) {
		var uso = arquivos.uso(turma.getId(), turma.getProfessorId());
		model.addAttribute("uso", uso);
		model.addAttribute("aceita", String.join(",", uso.formatos().stream()
				.flatMap(f -> f.getExtensoes().stream()).map(e -> "." + e).toList()));
	}

	private static String executar(RedirectAttributes redirect, Long id, String ancora, String sucesso, Runnable acao) {
		try {
			acao.run();
			if (sucesso != null) {
				redirect.addFlashAttribute("sucesso", sucesso);
			}
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
		}
		return voltar(id, ancora);
	}

	private static String voltar(Long id, String ancora) {
		return "redirect:/professor/turmas/" + id + "/conteudo" + (ancora == null ? "" : "#" + ancora);
	}
}
