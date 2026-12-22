package volvet.educahub.forum;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.usuario.Usuario;
import volvet.educahub.identidade.usuario.UsuarioRepository;
import volvet.educahub.notificacao.AvisosTurma;
import volvet.educahub.notificacao.TipoNotificacao;
import volvet.educahub.turma.MatriculaService;
import volvet.educahub.turma.PreferenciasEmail;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/**
 * Fórum da turma (Fase 7): linha do tempo com discussões e comunicados, comentários em árvore,
 * edição com versão guardada e exclusão lógica. Regras da especificação 10.1 a 10.6.
 */
@Service
@RequiredArgsConstructor
public class ForumService {

	private final PublicacaoRepository publicacoes;
	private final ComentarioRepository comentarios;
	private final VersaoConteudoRepository versoes;
	private final TurmaService turmas;
	private final MatriculaService matriculas;
	private final UsuarioRepository usuarios;
	private final AvisosTurma avisos;
	private final Clock clock;

	/** Quem é o usuário no fórum da turma. Turma encerrada: só leitura. */
	public record Acesso(Turma turma, Long usuarioId, boolean equipe) {
		public boolean podeEscrever() {
			return turma.isAtiva();
		}
	}

	public record ItemLinha(Publicacao publicacao, String autor, boolean autorDaEquipe, long comentarios) {
	}

	/** Comentário já na ordem de leitura (pai antes dos filhos), com a profundidade para o recuo. */
	public record NoComentario(Comentario comentario, String autor, boolean autorDaEquipe, int profundidade,
			boolean podeEditar, boolean podeExcluir, boolean podeDenunciar) {
	}

	public record Detalhe(Publicacao publicacao, String autor, boolean autorDaEquipe, List<NoComentario> comentarios,
			boolean podeEditar, boolean podeExcluir, boolean podeDenunciar) {
	}

	// ---------- Leitura ----------

	@Transactional(readOnly = true)
	public Acesso acesso(Long turmaId, Long usuarioId) {
		Turma turma = turmas.buscar(turmaId);
		boolean equipe = turma.getProfessorId().equals(usuarioId) || turmas.ehAssistente(turmaId, usuarioId);
		if (!equipe && !matriculas.temAcesso(turmaId, usuarioId)) {
			throw new AccessDeniedException("Sem acesso ao fórum desta turma");
		}
		return new Acesso(turma, usuarioId, equipe);
	}

	/** Fixadas primeiro; depois as mais recentes. tipo nulo = todas. */
	@Transactional(readOnly = true)
	public List<ItemLinha> linhaDoTempo(Long turmaId, Long usuarioId, TipoPublicacao tipo) {
		Acesso acesso = acesso(turmaId, usuarioId);
		List<Publicacao> lista = publicacoes.findByTurmaIdAndExcluidaEmIsNull(turmaId).stream()
				.filter(p -> tipo == null || p.getTipo() == tipo)
				.sorted(Comparator.comparing(Publicacao::isFixada).reversed()
						.thenComparing(Publicacao::getCriadoEm, Comparator.reverseOrder()))
				.toList();
		Map<Long, Long> contagem = new HashMap<>();
		if (!lista.isEmpty()) {
			for (Object[] linha : comentarios.contarPorPublicacao(lista.stream().map(Publicacao::getId).toList())) {
				contagem.put((Long) linha[0], (Long) linha[1]);
			}
		}
		Map<Long, String> nomes = nomes(lista.stream().map(Publicacao::getAutorId).toList());
		Set<Long> equipe = equipe(acesso.turma());
		return lista.stream().map(p -> new ItemLinha(p, nomes.get(p.getAutorId()), equipe.contains(p.getAutorId()),
				contagem.getOrDefault(p.getId(), 0L))).toList();
	}

	@Transactional(readOnly = true)
	public Detalhe detalhe(Long turmaId, Long publicacaoId, Long usuarioId) {
		Acesso acesso = acesso(turmaId, usuarioId);
		Publicacao pub = publicacaoVisivel(turmaId, publicacaoId);
		List<Comentario> todos = comentarios.findByPublicacaoIdOrderByCriadoEmAscIdAsc(publicacaoId);
		Map<Long, List<Comentario>> filhos = new HashMap<>();
		for (Comentario c : todos) {
			filhos.computeIfAbsent(c.getPaiId() == null ? 0L : c.getPaiId(), k -> new ArrayList<>()).add(c);
		}
		Map<Long, String> nomes = nomes(todos.stream().map(Comentario::getAutorId).toList());
		nomes.putAll(nomes(List.of(pub.getAutorId())));
		Set<Long> equipe = equipe(acesso.turma());
		List<NoComentario> ordem = new ArrayList<>();
		percorrer(0L, 0, filhos, nomes, equipe, acesso, ordem);
		boolean interacao = temInteracaoNaPublicacao(pub, todos);
		return new Detalhe(pub, nomes.get(pub.getAutorId()), equipe.contains(pub.getAutorId()), ordem,
				podeAlterar(acesso, pub.getAutorId(), interacao), podeAlterar(acesso, pub.getAutorId(), interacao),
				podeDenunciar(acesso, pub.getAutorId()));
	}

	private void percorrer(Long pai, int nivel, Map<Long, List<Comentario>> filhos, Map<Long, String> nomes, Set<Long> equipe,
			Acesso acesso, List<NoComentario> saida) {
		for (Comentario c : filhos.getOrDefault(pai, List.of())) {
			if (c.isExcluida()) {
				continue; // some junto com as respostas
			}
			boolean interacao = filhos.getOrDefault(c.getId(), List.of()).stream()
					.anyMatch(f -> !f.isExcluida() && !f.getAutorId().equals(c.getAutorId()));
			saida.add(new NoComentario(c, nomes.get(c.getAutorId()), equipe.contains(c.getAutorId()), nivel,
					podeAlterar(acesso, c.getAutorId(), interacao), podeAlterar(acesso, c.getAutorId(), interacao),
					podeDenunciar(acesso, c.getAutorId())));
			percorrer(c.getId(), nivel + 1, filhos, nomes, equipe, acesso, saida);
		}
	}

	// ---------- Publicações ----------

	@Transactional
	public Publicacao publicar(Long turmaId, Long usuarioId, TipoPublicacao tipo, String titulo, String texto) {
		Acesso acesso = escrita(turmaId, usuarioId);
		TipoPublicacao t = tipo == null ? TipoPublicacao.DISCUSSAO : tipo;
		if (t == TipoPublicacao.COMUNICADO && !acesso.equipe()) {
			throw new AccessDeniedException("Só a equipe publica comunicados");
		}
		Publicacao pub = publicacoes.save(Publicacao.nova(turmaId, t, titulo(titulo), texto(texto, Publicacao.MAX_TEXTO), usuarioId));
		String link = "/turmas/" + turmaId + "/forum/" + pub.getId();
		String autor = nome(usuarioId);
		if (t == TipoPublicacao.COMUNICADO) {
			avisos.paraAlunos(acesso.turma(), PreferenciasEmail.Evento.NOVO_COMUNICADO, TipoNotificacao.NOVO_COMUNICADO,
					"Novo Comunicado: " + pub.getTitulo(), resumo(pub.getTexto()), link, usuarioId);
			avisos.paraEquipe(acesso.turma(), TipoNotificacao.NOVO_COMUNICADO, "Novo Comunicado: " + pub.getTitulo(),
					autor + " publicou um comunicado.", link, usuarioId);
		} else {
			avisos.paraAlunos(acesso.turma(), PreferenciasEmail.Evento.NOVA_PUBLICACAO, TipoNotificacao.NOVA_PUBLICACAO,
					"Nova Discussão: " + pub.getTitulo(), autor + " abriu uma discussão no fórum.", link, usuarioId);
			avisos.paraEquipe(acesso.turma(), TipoNotificacao.NOVA_PUBLICACAO, "Nova Discussão: " + pub.getTitulo(),
					autor + " abriu uma discussão no fórum.", link, usuarioId);
		}
		return pub;
	}

	@Transactional
	public void editarPublicacao(Long turmaId, Long publicacaoId, Long usuarioId, String titulo, String texto) {
		Acesso acesso = escrita(turmaId, usuarioId);
		Publicacao pub = publicacaoVisivel(turmaId, publicacaoId);
		exigirAlteracao(acesso, pub.getAutorId(), temInteracaoNaPublicacao(pub, comentarios.findByPublicacaoIdOrderByCriadoEmAscIdAsc(publicacaoId)));
		String novoTitulo = titulo(titulo);
		String novoTexto = texto(texto, Publicacao.MAX_TEXTO);
		if (novoTitulo.equals(pub.getTitulo()) && novoTexto.equals(pub.getTexto())) {
			return;
		}
		versoes.save(VersaoConteudo.de(TipoAlvo.PUBLICACAO, pub.getId(), pub.getTitulo(), pub.getTexto(), usuarioId, clock.instant()));
		pub.editar(novoTitulo, novoTexto, usuarioId, clock.instant());
	}

	/** Some do fórum com toda a árvore de comentários (exclusão lógica). */
	@Transactional
	public void excluirPublicacao(Long turmaId, Long publicacaoId, Long usuarioId) {
		Acesso acesso = escrita(turmaId, usuarioId);
		Publicacao pub = publicacaoVisivel(turmaId, publicacaoId);
		exigirAlteracao(acesso, pub.getAutorId(), temInteracaoNaPublicacao(pub, comentarios.findByPublicacaoIdOrderByCriadoEmAscIdAsc(publicacaoId)));
		removerPublicacao(acesso.turma(), pub, usuarioId);
	}

	/** Usado também pela moderação. O autor é avisado quando outra pessoa remove o conteúdo dele. */
	void removerPublicacao(Turma turma, Publicacao pub, Long por) {
		pub.excluir(por, clock.instant());
		if (!pub.getAutorId().equals(por)) {
			avisos.paraUsuario(pub.getAutorId(), turma, TipoNotificacao.CONTEUDO_REMOVIDO,
					"Sua Publicação Foi Removida", "A moderação da turma removeu \"" + pub.getTitulo() + "\" do fórum.",
					"/turmas/" + turma.getId() + "/forum", false);
		}
	}

	@Transactional
	public void fixar(Long turmaId, Long publicacaoId, Long usuarioId, boolean fixar) {
		Acesso acesso = escrita(turmaId, usuarioId);
		if (!acesso.equipe()) {
			throw new AccessDeniedException("Só a equipe fixa publicações");
		}
		Publicacao pub = publicacaoVisivel(turmaId, publicacaoId);
		if (!pub.isComunicado()) {
			throw new RegraNegocioException("Só comunicados podem ser fixados no topo.");
		}
		pub.fixar(fixar);
	}

	// ---------- Comentários ----------

	@Transactional
	public Comentario comentar(Long turmaId, Long publicacaoId, Long paiId, Long usuarioId, String texto) {
		Acesso acesso = escrita(turmaId, usuarioId);
		Publicacao pub = publicacaoVisivel(turmaId, publicacaoId);
		if (pub.isComunicado()) {
			throw new RegraNegocioException("Comunicados não recebem comentários.");
		}
		Long destinatario = pub.getAutorId();
		if (paiId != null) {
			Comentario pai = comentarioVisivel(publicacaoId, paiId);
			destinatario = pai.getAutorId();
		}
		Comentario novo = comentarios.save(Comentario.novo(publicacaoId, paiId, texto(texto, Comentario.MAX_TEXTO), usuarioId));
		if (!destinatario.equals(usuarioId)) {
			boolean email = !acesso.turma().getProfessorId().equals(destinatario) && !avisos.ehDaEquipe(acesso.turma(), destinatario)
					&& acesso.turma().getPreferenciasEmail().novoComentario();
			avisos.paraUsuario(destinatario, acesso.turma(), TipoNotificacao.NOVO_COMENTARIO,
					(paiId == null ? "Novo Comentário em " : "Nova Resposta em ") + pub.getTitulo(),
					nome(usuarioId) + (paiId == null ? " comentou a sua publicação." : " respondeu o seu comentário."),
					"/turmas/" + turmaId + "/forum/" + publicacaoId + "#comentario-" + novo.getId(), email);
		}
		return novo;
	}

	@Transactional
	public void editarComentario(Long turmaId, Long comentarioId, Long usuarioId, String texto) {
		Acesso acesso = escrita(turmaId, usuarioId);
		Comentario c = comentarioDaTurma(turmaId, comentarioId);
		exigirAlteracao(acesso, c.getAutorId(), temInteracaoNoComentario(c));
		String novo = texto(texto, Comentario.MAX_TEXTO);
		if (novo.equals(c.getTexto())) {
			return;
		}
		versoes.save(VersaoConteudo.de(TipoAlvo.COMENTARIO, c.getId(), null, c.getTexto(), usuarioId, clock.instant()));
		c.editar(novo, usuarioId, clock.instant());
	}

	@Transactional
	public void excluirComentario(Long turmaId, Long comentarioId, Long usuarioId) {
		Acesso acesso = escrita(turmaId, usuarioId);
		Comentario c = comentarioDaTurma(turmaId, comentarioId);
		exigirAlteracao(acesso, c.getAutorId(), temInteracaoNoComentario(c));
		removerComentario(acesso.turma(), c, usuarioId);
	}

	void removerComentario(Turma turma, Comentario c, Long por) {
		c.excluir(por, clock.instant());
		if (!c.getAutorId().equals(por)) {
			avisos.paraUsuario(c.getAutorId(), turma, TipoNotificacao.CONTEUDO_REMOVIDO, "Seu Comentário Foi Removido",
					"A moderação da turma removeu um comentário seu no fórum.",
					"/turmas/" + turma.getId() + "/forum/" + c.getPublicacaoId(), false);
		}
	}

	@Transactional(readOnly = true)
	public Comentario comentarioDaTurma(Long turmaId, Long comentarioId) {
		Comentario c = comentarios.findById(comentarioId).filter(x -> !x.isExcluida())
				.orElseThrow(() -> new RegraNegocioException("Comentário não encontrado."));
		publicacaoVisivel(turmaId, c.getPublicacaoId());
		return c;
	}

	@Transactional(readOnly = true)
	public Publicacao publicacaoVisivel(Long turmaId, Long publicacaoId) {
		return publicacoes.findById(publicacaoId)
				.filter(p -> p.getTurmaId().equals(turmaId) && !p.isExcluida())
				.orElseThrow(() -> new RegraNegocioException("Publicação não encontrada. Ela pode ter sido removida."));
	}

	@Transactional(readOnly = true)
	public List<VersaoConteudo> versoes(TipoAlvo tipo, Long id) {
		return versoes.findByAlvoTipoAndAlvoIdOrderBySubstituidaEmAsc(tipo, id);
	}

	/** Discussões e comunicados novos nas turmas (para o card do dashboard). */
	@Transactional(readOnly = true)
	public long recentes(Collection<Long> turmaIds, java.time.Duration janela) {
		if (turmaIds.isEmpty()) {
			return 0;
		}
		return publicacoes.countByTurmaIdInAndExcluidaEmIsNullAndCriadoEmAfter(turmaIds, clock.instant().minus(janela));
	}

	// ---------- Regras ----------

	private Acesso escrita(Long turmaId, Long usuarioId) {
		Acesso acesso = acesso(turmaId, usuarioId);
		if (!acesso.podeEscrever()) {
			throw new RegraNegocioException("A turma foi encerrada: o fórum fica só para leitura.");
		}
		return acesso;
	}

	/** Equipe altera tudo; o aluno só o que é dele e ainda não teve interação de outra pessoa (10.4). */
	private static boolean podeAlterar(Acesso acesso, Long autorId, boolean interacao) {
		if (!acesso.podeEscrever()) {
			return false;
		}
		return acesso.equipe() || (autorId.equals(acesso.usuarioId()) && !interacao);
	}

	private static boolean podeDenunciar(Acesso acesso, Long autorId) {
		return acesso.podeEscrever() && !acesso.equipe() && !autorId.equals(acesso.usuarioId());
	}

	private static void exigirAlteracao(Acesso acesso, Long autorId, boolean interacao) {
		if (acesso.equipe()) {
			return;
		}
		if (!autorId.equals(acesso.usuarioId())) {
			throw new AccessDeniedException("Conteúdo de outra pessoa");
		}
		if (interacao) {
			throw new RegraNegocioException("Outra pessoa já respondeu, então não dá mais para editar nem excluir. Para corrigir ou complementar, escreva um novo comentário.");
		}
	}

	private static boolean temInteracaoNaPublicacao(Publicacao pub, List<Comentario> todos) {
		return todos.stream().anyMatch(c -> !c.isExcluida() && !c.getAutorId().equals(pub.getAutorId()));
	}

	private boolean temInteracaoNoComentario(Comentario c) {
		return comentarios.findByPublicacaoIdOrderByCriadoEmAscIdAsc(c.getPublicacaoId()).stream()
				.anyMatch(f -> c.getId().equals(f.getPaiId()) && !f.isExcluida() && !f.getAutorId().equals(c.getAutorId()));
	}

	private Comentario comentarioVisivel(Long publicacaoId, Long comentarioId) {
		return comentarios.findById(comentarioId)
				.filter(c -> c.getPublicacaoId().equals(publicacaoId) && !c.isExcluida())
				.orElseThrow(() -> new RegraNegocioException("O comentário que você quer responder não existe mais."));
	}

	private Set<Long> equipe(Turma turma) {
		Set<Long> ids = new HashSet<>();
		ids.add(turma.getProfessorId());
		turmas.idsAssistentes(turma.getId()).forEach(ids::add);
		return ids;
	}

	Map<Long, String> nomes(Collection<Long> ids) {
		return usuarios.findAllById(ids.stream().filter(Objects::nonNull).collect(Collectors.toSet())).stream()
				.collect(Collectors.toMap(Usuario::getId, Usuario::getNome, (a, b) -> a, HashMap::new));
	}

	private String nome(Long id) {
		return usuarios.findById(id).map(Usuario::getNome).orElse("Alguém");
	}

	private static String titulo(String titulo) {
		String t = titulo == null ? "" : titulo.strip();
		if (t.isEmpty()) {
			throw new RegraNegocioException("Informe o título.");
		}
		if (t.length() > Publicacao.MAX_TITULO) {
			throw new RegraNegocioException("O título pode ter até " + Publicacao.MAX_TITULO + " caracteres.");
		}
		return t;
	}

	private static String texto(String texto, int max) {
		String t = texto == null ? "" : texto.strip();
		if (t.isEmpty()) {
			throw new RegraNegocioException("Escreva o texto.");
		}
		if (t.length() > max) {
			throw new RegraNegocioException("O texto pode ter até " + max + " caracteres.");
		}
		return t;
	}

	static String resumo(String texto) {
		String t = texto.replaceAll("\\s+", " ").strip();
		return t.length() <= 200 ? t : t.substring(0, 199) + "…";
	}
}
