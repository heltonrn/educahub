package volvet.educahub.forum.web;

import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;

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
import volvet.educahub.forum.AcaoAutor;
import volvet.educahub.forum.Comentario;
import volvet.educahub.forum.ForumService;
import volvet.educahub.forum.ModeracaoService;
import volvet.educahub.forum.MotivoDenuncia;
import volvet.educahub.forum.Publicacao;
import volvet.educahub.forum.TipoAlvo;
import volvet.educahub.forum.TipoPublicacao;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.turma.PainelTurmas;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/** Fórum da turma: mesma tela para equipe e alunos; as ações mudam conforme o papel. */
@Controller
@RequiredArgsConstructor
public class ForumController {

	static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

	private final ForumService forum;
	private final ModeracaoService moderacao;
	private final TurmaService turmas;
	private final PainelTurmas painel;

	/** Fóruns das turmas do usuário (como equipe ou como aluno). */
	@GetMapping("/forum")
	public String turmas(@AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		Map<Long, Turma> lista = new LinkedHashMap<>();
		turmas.doProfessor(eu.getId()).forEach(t -> lista.put(t.getId(), t));
		turmas.comoAssistente(eu.getId()).forEach(t -> lista.putIfAbsent(t.getId(), t));
		painel.doAluno(eu.getId()).forEach(t -> lista.putIfAbsent(t.getId(), t));
		model.addAttribute("turmas", lista.values().stream()
				.sorted((a, b) -> Boolean.compare(b.isAtiva(), a.isAtiva())).toList());
		return "forum/turmas";
	}

	@GetMapping("/turmas/{id}/forum")
	public String linha(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(required = false) TipoPublicacao tipo, Model model) {
		var acesso = forum.acesso(id, eu.getId());
		model.addAttribute("acesso", acesso);
		model.addAttribute("turma", acesso.turma());
		model.addAttribute("itens", forum.linhaDoTempo(id, eu.getId(), tipo));
		model.addAttribute("tipo", tipo);
		model.addAttribute("fuso", FUSO);
		model.addAttribute("voltar", voltar(acesso));
		if (acesso.equipe()) {
			model.addAttribute("denunciasAbertas", moderacao.abertas(id));
		}
		return "forum/turma";
	}

	@PostMapping("/turmas/{id}/forum")
	public String publicar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(required = false) TipoPublicacao tipo, @RequestParam(defaultValue = "") String titulo,
			@RequestParam(defaultValue = "") String texto, RedirectAttributes redirect) {
		try {
			Publicacao p = forum.publicar(id, eu.getId(), tipo, titulo, texto);
			redirect.addFlashAttribute("sucesso", p.isComunicado() ? "Comunicado publicado." : "Discussão publicada.");
			return "redirect:/turmas/" + id + "/forum/" + p.getId();
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			redirect.addFlashAttribute("rascunhoTitulo", titulo);
			redirect.addFlashAttribute("rascunhoTexto", texto);
			return "redirect:/turmas/" + id + "/forum#nova";
		}
	}

	@GetMapping("/turmas/{id}/forum/{pid}")
	public String publicacao(@PathVariable Long id, @PathVariable Long pid, @AuthenticationPrincipal UsuarioAutenticado eu,
			Model model) {
		var acesso = forum.acesso(id, eu.getId());
		model.addAttribute("acesso", acesso);
		model.addAttribute("turma", acesso.turma());
		model.addAttribute("detalhe", forum.detalhe(id, pid, eu.getId()));
		model.addAttribute("motivos", MotivoDenuncia.values());
		model.addAttribute("fuso", FUSO);
		return "forum/publicacao";
	}

	@GetMapping("/turmas/{id}/forum/{pid}/editar")
	public String editarPublicacao(@PathVariable Long id, @PathVariable Long pid, @AuthenticationPrincipal UsuarioAutenticado eu,
			Model model) {
		var acesso = forum.acesso(id, eu.getId());
		var detalhe = forum.detalhe(id, pid, eu.getId());
		if (!detalhe.podeEditar()) {
			throw new org.springframework.security.access.AccessDeniedException("Sem permissão para editar");
		}
		model.addAttribute("turma", acesso.turma());
		model.addAttribute("publicacao", detalhe.publicacao());
		return "forum/editar";
	}

	@PostMapping("/turmas/{id}/forum/{pid}/editar")
	public String salvarPublicacao(@PathVariable Long id, @PathVariable Long pid, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(defaultValue = "") String titulo, @RequestParam(defaultValue = "") String texto,
			RedirectAttributes redirect) {
		return executar(redirect, "/turmas/" + id + "/forum/" + pid, "Publicação atualizada.",
				() -> forum.editarPublicacao(id, pid, eu.getId(), titulo, texto));
	}

	@PostMapping("/turmas/{id}/forum/{pid}/excluir")
	public String excluirPublicacao(@PathVariable Long id, @PathVariable Long pid, @AuthenticationPrincipal UsuarioAutenticado eu,
			RedirectAttributes redirect) {
		try {
			forum.excluirPublicacao(id, pid, eu.getId());
			redirect.addFlashAttribute("sucesso", "Publicação excluída, com todos os comentários.");
			return "redirect:/turmas/" + id + "/forum";
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			return "redirect:/turmas/" + id + "/forum/" + pid;
		}
	}

	@PostMapping("/turmas/{id}/forum/{pid}/fixar")
	public String fixar(@PathVariable Long id, @PathVariable Long pid, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam boolean fixar, RedirectAttributes redirect) {
		return executar(redirect, "/turmas/" + id + "/forum", fixar ? "Comunicado fixado no topo." : "Comunicado desafixado.",
				() -> forum.fixar(id, pid, eu.getId(), fixar));
	}

	@PostMapping("/turmas/{id}/forum/{pid}/comentarios")
	public String comentar(@PathVariable Long id, @PathVariable Long pid, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(required = false) Long paiId, @RequestParam(defaultValue = "") String texto, RedirectAttributes redirect) {
		try {
			Comentario c = forum.comentar(id, pid, paiId, eu.getId(), texto);
			redirect.addFlashAttribute("sucesso", paiId == null ? "Comentário publicado." : "Resposta publicada.");
			return "redirect:/turmas/" + id + "/forum/" + pid + "#comentario-" + c.getId();
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
			return "redirect:/turmas/" + id + "/forum/" + pid;
		}
	}

	@GetMapping("/turmas/{id}/forum/comentarios/{cid}/editar")
	public String editarComentario(@PathVariable Long id, @PathVariable Long cid, @AuthenticationPrincipal UsuarioAutenticado eu,
			Model model) {
		Comentario c = forum.comentarioDaTurma(id, cid);
		var no = forum.detalhe(id, c.getPublicacaoId(), eu.getId()).comentarios().stream()
				.filter(n -> n.comentario().getId().equals(cid)).findFirst().orElseThrow();
		if (!no.podeEditar()) {
			throw new org.springframework.security.access.AccessDeniedException("Sem permissão para editar");
		}
		model.addAttribute("turma", forum.acesso(id, eu.getId()).turma());
		model.addAttribute("comentario", c);
		return "forum/editar";
	}

	@PostMapping("/turmas/{id}/forum/comentarios/{cid}/editar")
	public String salvarComentario(@PathVariable Long id, @PathVariable Long cid, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(defaultValue = "") String texto, RedirectAttributes redirect) {
		Long pid = forum.comentarioDaTurma(id, cid).getPublicacaoId();
		return executar(redirect, "/turmas/" + id + "/forum/" + pid + "#comentario-" + cid, "Comentário atualizado.",
				() -> forum.editarComentario(id, cid, eu.getId(), texto));
	}

	@PostMapping("/turmas/{id}/forum/comentarios/{cid}/excluir")
	public String excluirComentario(@PathVariable Long id, @PathVariable Long cid, @AuthenticationPrincipal UsuarioAutenticado eu,
			RedirectAttributes redirect) {
		Long pid = forum.comentarioDaTurma(id, cid).getPublicacaoId();
		return executar(redirect, "/turmas/" + id + "/forum/" + pid, "Comentário excluído.",
				() -> forum.excluirComentario(id, cid, eu.getId()));
	}

	// ---------- Denúncias ----------

	@PostMapping("/turmas/{id}/forum/{pid}/denunciar")
	public String denunciarPublicacao(@PathVariable Long id, @PathVariable Long pid, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(required = false) MotivoDenuncia motivo, @RequestParam(required = false) String descricao,
			RedirectAttributes redirect) {
		return executar(redirect, "/turmas/" + id + "/forum/" + pid, MENSAGEM_DENUNCIA,
				() -> moderacao.denunciar(id, TipoAlvo.PUBLICACAO, pid, eu.getId(), motivo, descricao));
	}

	@PostMapping("/turmas/{id}/forum/comentarios/{cid}/denunciar")
	public String denunciarComentario(@PathVariable Long id, @PathVariable Long cid, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(required = false) MotivoDenuncia motivo, @RequestParam(required = false) String descricao,
			RedirectAttributes redirect) {
		Long pid = forum.comentarioDaTurma(id, cid).getPublicacaoId();
		return executar(redirect, "/turmas/" + id + "/forum/" + pid + "#comentario-" + cid, MENSAGEM_DENUNCIA,
				() -> moderacao.denunciar(id, TipoAlvo.COMENTARIO, cid, eu.getId(), motivo, descricao));
	}

	private static final String MENSAGEM_DENUNCIA = "Denúncia enviada. A equipe da turma vai analisar; sua identidade não é mostrada aos demais participantes.";

	@GetMapping("/turmas/{id}/forum/moderacao")
	public String moderacao(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(defaultValue = "false") boolean analisadas, Model model) {
		model.addAttribute("ocorrencias", moderacao.ocorrencias(id, eu.getId(), !analisadas));
		model.addAttribute("turma", turmas.buscar(id));
		model.addAttribute("analisadas", analisadas);
		model.addAttribute("acoes", AcaoAutor.values());
		model.addAttribute("fuso", FUSO);
		return "forum/moderacao";
	}

	@PostMapping("/turmas/{id}/forum/moderacao/{oid}/analisar")
	public String analisar(@PathVariable Long id, @PathVariable Long oid, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(required = false) Boolean remover, @RequestParam(required = false) AcaoAutor acao,
			@RequestParam(required = false) String comentario, RedirectAttributes redirect) {
		return executar(redirect, "/turmas/" + id + "/forum/moderacao", "Ocorrência analisada.",
				() -> moderacao.analisar(id, oid, eu.getId(), Boolean.TRUE.equals(remover), acao, comentario));
	}

	private static String voltar(ForumService.Acesso acesso) {
		return (acesso.equipe() ? "/professor/turmas/" : "/aluno/turmas/") + acesso.turma().getId();
	}

	private static String executar(RedirectAttributes redirect, String destino, String mensagem, Runnable acao) {
		try {
			acao.run();
			redirect.addFlashAttribute("sucesso", mensagem);
		} catch (RegraNegocioException ex) {
			redirect.addFlashAttribute("erro", ex.getMessage());
		}
		return "redirect:" + destino;
	}
}
