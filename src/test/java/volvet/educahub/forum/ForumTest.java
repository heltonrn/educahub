package volvet.educahub.forum;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;

import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.conteudo.ConteudoService;
import volvet.educahub.conteudo.DadosMaterial;
import volvet.educahub.conteudo.TipoMaterial;
import volvet.educahub.identidade.IdentidadeTesteBase;
import volvet.educahub.identidade.convite.OrigemIngresso;
import volvet.educahub.identidade.usuario.Usuario;
import volvet.educahub.notificacao.TipoNotificacao;
import volvet.educahub.notificacao.AvisosTurma.EmailAviso;
import volvet.educahub.notificacao.NotificacaoService;
import volvet.educahub.turma.AssistenteService;
import volvet.educahub.turma.CorTurma;
import volvet.educahub.turma.DadosTurma;
import volvet.educahub.turma.Matricula;
import volvet.educahub.turma.MatriculaRepository;
import volvet.educahub.turma.MatriculaService;
import volvet.educahub.turma.PreferenciasEmail;
import volvet.educahub.turma.SituacaoMatricula;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/** Fase 7: fórum, comunicados, denúncias, moderação e notificações. */
class ForumTest extends IdentidadeTesteBase {

	@Autowired
	TurmaService turmas;

	@Autowired
	MatriculaService matriculas;

	@Autowired
	MatriculaRepository repositorio;

	@Autowired
	AssistenteService assistentes;

	@Autowired
	ForumService forum;

	@Autowired
	ModeracaoService moderacao;

	@Autowired
	NotificacaoService notificacoes;

	@Autowired
	ConteudoService conteudo;

	Usuario professor;
	Usuario ana;
	Usuario bia;
	Usuario caio;
	Turma turma;

	@BeforeEach
	void preparar() {
		professor = criarUsuario("Prof. Hélton", "prof@teste.local");
		turma = turmas.criar(professor.getId(), DadosTurma.validar("Banco de Dados", "BD", null, null, CorTurma.VERDE));
		ana = aluno("Ana", "ana@teste.local");
		bia = aluno("Bia", "bia@teste.local");
		caio = aluno("Caio", "caio@teste.local");
	}

	private Usuario aluno(String nome, String email) {
		Usuario u = criarUsuario(nome, email);
		jdbc.update("DELETE FROM usuario_papel WHERE usuario_id = ?", u.getId());
		Matricula m = matriculas.solicitar(turma.getId(), u.getId(), OrigemIngresso.CONVITE);
		matriculas.aprovar(m.getId(), professor.getId());
		return u;
	}

	// ---------- Discussões e comentários ----------

	@Test
	void alunoEditaEnquantoNinguemRespondeDepoisNaoPodeMais() {
		Publicacao p = forum.publicar(turma.getId(), ana.getId(), TipoPublicacao.DISCUSSAO, "Dúvida sobre JOIN", "Como funciona?");
		forum.editarPublicacao(turma.getId(), p.getId(), ana.getId(), "Dúvida sobre LEFT JOIN", "Como funciona o LEFT?");
		Publicacao editada = forum.publicacaoVisivel(turma.getId(), p.getId());
		assertThat(editada.isEditada()).isTrue();
		assertThat(forum.versoes(TipoAlvo.PUBLICACAO, p.getId())).hasSize(1)
				.first().extracting(VersaoConteudo::getTitulo).isEqualTo("Dúvida sobre JOIN");

		// Comentário da própria autora não conta como interação.
		forum.comentar(turma.getId(), p.getId(), null, ana.getId(), "Complementando.");
		forum.editarPublicacao(turma.getId(), p.getId(), ana.getId(), "Dúvida sobre LEFT JOIN", "Texto novo");

		Comentario daBia = forum.comentar(turma.getId(), p.getId(), null, bia.getId(), "Mantém as linhas da esquerda.");
		assertThatThrownBy(() -> forum.editarPublicacao(turma.getId(), p.getId(), ana.getId(), "X", "Y"))
				.isInstanceOf(RegraNegocioException.class).hasMessageContaining("já respondeu");
		assertThatThrownBy(() -> forum.excluirPublicacao(turma.getId(), p.getId(), ana.getId()))
				.isInstanceOf(RegraNegocioException.class);
		assertThatThrownBy(() -> forum.editarComentario(turma.getId(), daBia.getId(), ana.getId(), "Hackeado"))
				.isInstanceOf(AccessDeniedException.class);

		// A Bia ainda pode editar o comentário dela (ninguém respondeu); depois da resposta do Caio, não.
		forum.editarComentario(turma.getId(), daBia.getId(), bia.getId(), "Mantém todas as linhas da esquerda.");
		Comentario resposta = forum.comentar(turma.getId(), p.getId(), daBia.getId(), caio.getId(), "Valeu!");
		assertThatThrownBy(() -> forum.excluirComentario(turma.getId(), daBia.getId(), bia.getId()))
				.isInstanceOf(RegraNegocioException.class);

		var detalhe = forum.detalhe(turma.getId(), p.getId(), ana.getId());
		assertThat(detalhe.comentarios()).hasSize(3);
		assertThat(detalhe.comentarios().stream().filter(n -> n.comentario().getId().equals(resposta.getId())).findFirst()
				.orElseThrow().profundidade()).isEqualTo(1);

		// Professor edita e exclui livremente; excluir o comentário leva junto as respostas.
		forum.editarComentario(turma.getId(), daBia.getId(), professor.getId(), "Moderado pelo professor.");
		forum.excluirComentario(turma.getId(), daBia.getId(), professor.getId());
		assertThat(forum.detalhe(turma.getId(), p.getId(), ana.getId()).comentarios()).hasSize(1);
		assertThat(notificacoes.recentes(bia.getId())).anyMatch(n -> n.getTitulo().contains("Comentário Foi Removido"));
	}

	@Test
	void comunicadoSoDaEquipeSemComentariosEFixadoNoTopo() {
		assertThatThrownBy(() -> forum.publicar(turma.getId(), ana.getId(), TipoPublicacao.COMUNICADO, "Aviso", "Texto"))
				.isInstanceOf(AccessDeniedException.class);
		Publicacao antiga = forum.publicar(turma.getId(), professor.getId(), TipoPublicacao.COMUNICADO, "Prova adiada", "Nova data: 20/12.");
		relogio.avancar(java.time.Duration.ofMinutes(5));
		forum.publicar(turma.getId(), ana.getId(), TipoPublicacao.DISCUSSAO, "Grupo de estudo", "Quem topa?");
		assertThatThrownBy(() -> forum.comentar(turma.getId(), antiga.getId(), null, ana.getId(), "Oi"))
				.hasMessageContaining("não recebem comentários");

		assertThat(forum.linhaDoTempo(turma.getId(), ana.getId(), null).getFirst().publicacao().getTitulo()).isEqualTo("Grupo de estudo");
		forum.fixar(turma.getId(), antiga.getId(), professor.getId(), true);
		assertThat(forum.linhaDoTempo(turma.getId(), ana.getId(), null).getFirst().publicacao().getTitulo()).isEqualTo("Prova adiada");
		assertThat(forum.linhaDoTempo(turma.getId(), ana.getId(), TipoPublicacao.COMUNICADO)).hasSize(1);

		// Comunicado: sino para todos os alunos e e-mail (ligado por padrão).
		assertThat(notificacoes.recentes(bia.getId())).filteredOn(n -> n.getTipo() == TipoNotificacao.NOVO_COMUNICADO).hasSize(1);
		assertThat(eventos.stream(EmailAviso.class)).anyMatch(e -> e.assunto().contains("Prova adiada") && e.destinatarios().size() == 3);
		// Nova discussão: sino sim, e-mail não (fórum desligado por padrão).
		assertThat(eventos.stream(EmailAviso.class)).noneMatch(e -> e.assunto().contains("Grupo de estudo"));
		assertThat(notificacoes.recentes(professor.getId())).anyMatch(n -> n.getTitulo().contains("Grupo de estudo"));
	}

	@Test
	void exclusaoPelaEquipeTiraAArvoreEAvisaOAutor() {
		Publicacao p = forum.publicar(turma.getId(), ana.getId(), TipoPublicacao.DISCUSSAO, "Spam", "Compre já");
		forum.comentar(turma.getId(), p.getId(), null, bia.getId(), "Isso é spam.");
		forum.excluirPublicacao(turma.getId(), p.getId(), professor.getId());
		assertThat(forum.linhaDoTempo(turma.getId(), bia.getId(), null)).isEmpty();
		assertThatThrownBy(() -> forum.detalhe(turma.getId(), p.getId(), bia.getId())).isInstanceOf(RegraNegocioException.class);
		assertThat(notificacoes.recentes(ana.getId())).anyMatch(n -> n.getTitulo().contains("Publicação Foi Removida"));
		// Fica guardada para auditoria.
		assertThat(jdbc.queryForObject("SELECT excluida_por FROM publicacao WHERE id = ?", Long.class, p.getId()))
				.isEqualTo(professor.getId());
	}

	@Test
	void turmaEncerradaDeixaOForumSoParaLeituraEQuemNaoEstaNaTurmaNaoVe() {
		Publicacao p = forum.publicar(turma.getId(), ana.getId(), TipoPublicacao.DISCUSSAO, "Oi", "Texto");
		Usuario estranho = criarUsuario("Estranho", "estranho@teste.local");
		assertThatThrownBy(() -> forum.linhaDoTempo(turma.getId(), estranho.getId(), null)).isInstanceOf(AccessDeniedException.class);

		turmas.encerrar(turma.getId(), professor.getId(), turma.getNome());
		assertThat(forum.linhaDoTempo(turma.getId(), ana.getId(), null)).hasSize(1);
		assertThatThrownBy(() -> forum.comentar(turma.getId(), p.getId(), null, ana.getId(), "Oi"))
				.hasMessageContaining("só para leitura");
	}

	@Test
	void assistenteModeraEPublicaComunicado() {
		Usuario colega = criarUsuario("Colega", "colega@teste.local");
		assistentes.adicionarPorEmail(turma.getId(), professor.getId(), "colega@teste.local");
		assertThat(notificacoes.recentes(colega.getId())).anyMatch(n -> n.getTitulo().contains("Assistente"));
		assertThat(eventos.stream(EmailAviso.class)).anyMatch(e -> e.assunto().contains("Assistente"));

		forum.publicar(turma.getId(), colega.getId(), TipoPublicacao.COMUNICADO, "Monitoria", "Quinta, 19h.");
		Publicacao p = forum.publicar(turma.getId(), ana.getId(), TipoPublicacao.DISCUSSAO, "Pergunta", "Texto");
		forum.comentar(turma.getId(), p.getId(), null, bia.getId(), "Resposta");
		forum.excluirPublicacao(turma.getId(), p.getId(), colega.getId());
		assertThat(forum.linhaDoTempo(turma.getId(), ana.getId(), TipoPublicacao.DISCUSSAO)).isEmpty();
	}

	// ---------- Denúncias ----------

	@Test
	void denunciasAgrupamReabremEAnaliseDesligaOAutor() {
		Publicacao p = forum.publicar(turma.getId(), ana.getId(), TipoPublicacao.DISCUSSAO, "Gabarito da prova", "Segue...");
		moderacao.denunciar(turma.getId(), TipoAlvo.PUBLICACAO, p.getId(), bia.getId(), MotivoDenuncia.FRAUDE, null);
		moderacao.denunciar(turma.getId(), TipoAlvo.PUBLICACAO, p.getId(), caio.getId(), MotivoDenuncia.FORA_DO_TEMA, "Não tem a ver");
		assertThatThrownBy(() -> moderacao.denunciar(turma.getId(), TipoAlvo.PUBLICACAO, p.getId(), bia.getId(), MotivoDenuncia.SPAM, null))
				.hasMessageContaining("já denunciou");
		assertThatThrownBy(() -> moderacao.denunciar(turma.getId(), TipoAlvo.PUBLICACAO, p.getId(), ana.getId(), MotivoDenuncia.SPAM, null))
				.hasMessageContaining("próprio conteúdo");
		assertThatThrownBy(() -> moderacao.denunciar(turma.getId(), TipoAlvo.PUBLICACAO, p.getId(), bia.getId(), null, null))
				.isInstanceOf(RegraNegocioException.class);

		var abertas = moderacao.ocorrencias(turma.getId(), professor.getId(), true);
		assertThat(abertas).hasSize(1);
		assertThat(abertas.getFirst().denuncias()).hasSize(2);
		assertThat(notificacoes.recentes(professor.getId()).stream().filter(n -> n.getTitulo().contains("Denúncia")).count()).isEqualTo(1);
		// O denunciado não fica sabendo.
		assertThat(notificacoes.recentes(ana.getId())).noneMatch(n -> n.getTitulo().contains("Denúncia"));
		assertThatThrownBy(() -> moderacao.ocorrencias(turma.getId(), bia.getId(), true)).isInstanceOf(AccessDeniedException.class);

		// Primeira análise: mantém. Nova denúncia (de quem já denunciou) reabre a mesma ocorrência.
		Long oid = abertas.getFirst().ocorrencia().getId();
		moderacao.analisar(turma.getId(), oid, professor.getId(), false, AcaoAutor.NENHUMA, "Sem problema.");
		assertThat(moderacao.abertas(turma.getId())).isZero();
		moderacao.denunciar(turma.getId(), TipoAlvo.PUBLICACAO, p.getId(), bia.getId(), MotivoDenuncia.FRAUDE, "Insisto");
		var reaberta = moderacao.ocorrencias(turma.getId(), professor.getId(), true);
		assertThat(reaberta).hasSize(1);
		assertThat(reaberta.getFirst().ocorrencia().getId()).isEqualTo(oid);
		assertThat(reaberta.getFirst().denuncias()).hasSize(3);
		assertThat(reaberta.getFirst().analises()).hasSize(1);

		// Segunda análise: remove e desliga a autora.
		assertThatThrownBy(() -> moderacao.analisar(turma.getId(), oid, professor.getId(), true, AcaoAutor.BLOQUEAR, null))
				.hasMessageContaining("complementar");
		moderacao.analisar(turma.getId(), oid, professor.getId(), true, AcaoAutor.DESLIGAR, "Divulgou gabarito.");
		assertThat(forum.linhaDoTempo(turma.getId(), bia.getId(), null)).isEmpty();
		assertThat(repositorio.buscarEmAndamento(turma.getId(), ana.getId())).isEmpty();
		assertThat(repositorio.findByUsuarioIdOrderBySolicitadaEmDesc(ana.getId()).getFirst().getSituacao())
				.isEqualTo(SituacaoMatricula.DESLIGADA);
		assertThat(moderacao.ocorrencias(turma.getId(), professor.getId(), false).getFirst().analises()).hasSize(2);
	}

	@Test
	void denunciaDeComentario() {
		Publicacao p = forum.publicar(turma.getId(), ana.getId(), TipoPublicacao.DISCUSSAO, "Tema", "Texto");
		Comentario c = forum.comentar(turma.getId(), p.getId(), null, bia.getId(), "Ofensa");
		moderacao.denunciar(turma.getId(), TipoAlvo.COMENTARIO, c.getId(), ana.getId(), MotivoDenuncia.OFENSIVO, null);
		Long oid = moderacao.ocorrencias(turma.getId(), professor.getId(), true).getFirst().ocorrencia().getId();
		moderacao.analisar(turma.getId(), oid, professor.getId(), true, AcaoAutor.NENHUMA, null);
		assertThat(forum.detalhe(turma.getId(), p.getId(), ana.getId()).comentarios()).isEmpty();
		assertThat(repositorio.buscarEmAndamento(turma.getId(), bia.getId())).isPresent();
	}

	// ---------- Notificações de outras áreas ----------

	@Test
	void avisosDeMaterialSolicitacaoEPreferenciasDaTurma() {
		var topico = conteudo.criarTopico(turma.getId(), professor.getId(), "Unidade 1", null);
		conteudo.publicarTopico(turma.getId(), topico.getId(), professor.getId(), true);
		conteudo.criarMaterial(turma.getId(), topico.getId(), professor.getId(), TipoMaterial.LINK,
				new DadosMaterial("Artigo", null, "https://example.com", null), null, true);
		assertThat(notificacoes.recentes(ana.getId())).anyMatch(n -> n.getTitulo().equals("Novo Material: Artigo"));
		assertThat(eventos.stream(EmailAviso.class)).anyMatch(e -> e.assunto().startsWith("Novo Material: Artigo"));

		// Professor desliga o e-mail de material: só o sino.
		turmas.definirPreferencias(turma.getId(), professor.getId(), new PreferenciasEmail(false, false, true, true, false, false));
		conteudo.criarMaterial(turma.getId(), topico.getId(), professor.getId(), TipoMaterial.LINK,
				new DadosMaterial("Vídeo extra", null, "https://example.com/2", null), null, true);
		assertThat(notificacoes.recentes(ana.getId())).anyMatch(n -> n.getTitulo().equals("Novo Material: Vídeo extra"));
		assertThat(eventos.stream(EmailAviso.class)).noneMatch(e -> e.assunto().contains("Vídeo extra"));
		assertThatThrownBy(() -> turmas.definirPreferencias(turma.getId(), ana.getId(), PreferenciasEmail.padrao()))
				.isInstanceOf(AccessDeniedException.class);

		// Solicitação de matrícula em turma regular avisa a equipe no sino.
		Usuario novo = criarUsuario("Novo", "novo@teste.local");
		matriculas.solicitar(turma.getId(), novo.getId(), OrigemIngresso.LINK);
		assertThat(notificacoes.recentes(professor.getId())).anyMatch(n -> n.getTitulo().equals("Nova Solicitação de Matrícula"));
	}

	// ---------- Telas ----------

	@Test
	void telasDoForumEDasNotificacoes() throws Exception {
		Publicacao p = forum.publicar(turma.getId(), professor.getId(), TipoPublicacao.COMUNICADO, "Bem-vindos", "Olá, turma!");
		var sessaoAna = entrar("ana@teste.local", SENHA);
		mvc.perform(get("/turmas/" + turma.getId() + "/forum").session(sessaoAna)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Bem-vindos")));
		mvc.perform(get("/turmas/" + turma.getId() + "/forum/" + p.getId()).session(sessaoAna)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Olá, turma!")));
		mvc.perform(get("/turmas/" + turma.getId() + "/forum/moderacao").session(sessaoAna)).andExpect(status().isForbidden());
		mvc.perform(get("/forum").session(sessaoAna)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Banco de Dados")));

		mvc.perform(post("/turmas/" + turma.getId() + "/forum").session(sessaoAna).with(csrf())
				.param("tipo", "DISCUSSAO").param("titulo", "Minha dúvida").param("texto", "<script>alert(1)</script>"))
				.andExpect(status().is3xxRedirection());
		Long pid = jdbc.queryForObject("SELECT id FROM publicacao WHERE titulo = 'Minha dúvida'", Long.class);
		mvc.perform(get("/turmas/" + turma.getId() + "/forum/" + pid).session(sessaoAna)).andExpect(status().isOk())
				.andExpect(content().string(containsString("&lt;script&gt;")));

		mvc.perform(get("/notificacoes").session(sessaoAna)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Novo Comunicado: Bem-vindos")))
				.andExpect(content().string(containsString("contador-sino")));
		Long nid = jdbc.queryForObject("SELECT id FROM notificacao WHERE usuario_id = ? AND tipo = 'NOVO_COMUNICADO'", Long.class, ana.getId());
		mvc.perform(post("/notificacoes/" + nid + "/abrir").session(sessaoAna).with(csrf()))
				.andExpect(redirectedUrl("/turmas/" + turma.getId() + "/forum/" + p.getId()));
		assertThat(jdbc.queryForObject("SELECT lida_em IS NOT NULL FROM notificacao WHERE id = ?", Boolean.class, nid)).isTrue();

		var sessaoProf = entrar("prof@teste.local", SENHA);
		mvc.perform(get("/turmas/" + turma.getId() + "/forum/moderacao").session(sessaoProf)).andExpect(status().isOk());
		mvc.perform(get("/dashboard/professor").session(sessaoProf)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Minha dúvida")));
		mvc.perform(get("/professor/turmas/" + turma.getId() + "/editar").session(sessaoProf)).andExpect(status().isOk())
				.andExpect(content().string(containsString("E-mails aos Alunos")));
	}
}
