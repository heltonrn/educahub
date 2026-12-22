package volvet.educahub.simulado;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;

import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.IdentidadeTesteBase;
import volvet.educahub.identidade.convite.OrigemIngresso;
import volvet.educahub.identidade.usuario.Papel;
import volvet.educahub.identidade.usuario.Usuario;
import volvet.educahub.turma.CorTurma;
import volvet.educahub.turma.DadosTurma;
import volvet.educahub.turma.Matricula;
import volvet.educahub.turma.MatriculaService;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/** Fase 4: banco de questões, categorias, simulados (manual e por regra), tentativas e resultados. */
class SimuladoTest extends IdentidadeTesteBase {

	@Autowired
	TurmaService turmas;

	@Autowired
	MatriculaService matriculas;

	@Autowired
	CategoriaService categorias;

	@Autowired
	QuestaoService questoes;

	@Autowired
	SimuladoService simulados;

	@Autowired
	TentativaService tentativas;

	@Autowired
	TentativaQuestaoRepository questoesDaTentativa;

	Usuario professor;
	Usuario aluno;
	Turma turma;
	Categoria bd;
	Categoria sql;
	MockHttpSession sessaoProfessor;

	@BeforeEach
	void preparar() throws Exception {
		professor = criarUsuario("Prof. Hélton", "prof@teste.local");
		turma = turmas.criar(professor.getId(), DadosTurma.validar("Banco de Dados", "BD", null, null, CorTurma.VERDE));
		aluno = aluno("Ana", "ana@teste.local");
		bd = categorias.criar("Banco de Dados", null);
		sql = categorias.criar("SQL", bd.getId());
		sessaoProfessor = entrar("prof@teste.local", SENHA);
	}

	private Usuario aluno(String nome, String email) {
		Usuario u = criarUsuario(nome, email);
		jdbc.update("DELETE FROM usuario_papel WHERE usuario_id = ?", u.getId());
		Matricula m = matriculas.solicitar(turma.getId(), u.getId(), OrigemIngresso.CONVITE);
		matriculas.aprovar(m.getId(), professor.getId());
		return u;
	}

	private Questao questao(Categoria categoria, Dificuldade dificuldade, String enunciado) {
		return questoes.criar(professor.getId(), DadosQuestao.validar(categoria.getId(), dificuldade, "<p>" + enunciado + "</p>",
				"Porque sim.", List.of("Certa " + enunciado, "Errada " + enunciado), 0));
	}

	private Simulado simuladoManual(Integer maxTentativas, Questao... lista) {
		Simulado s = simulados.criar(turma.getId(), professor.getId(),
				DadosSimulado.validar("Simulado 1", null, ModoSimulado.MANUAL, maxTentativas, false, false, null));
		simulados.adicionarQuestoes(turma.getId(), s.getId(), professor.getId(), java.util.Arrays.stream(lista).map(Questao::getId).toList());
		simulados.publicar(turma.getId(), s.getId(), professor.getId(), true);
		return s;
	}

	private String base(Simulado s) {
		return "/professor/turmas/" + turma.getId() + "/simulados/" + s.getId();
	}

	// ---------- Banco de questões ----------

	@Test
	void questaoPelaTelaIgnoraLinhasEmBrancoSanitizaEAcertaAIndiceDaCorreta() throws Exception {
		mvc.perform(post("/professor/questoes").session(sessaoProfessor).with(csrf())
				.param("categoriaId", sql.getId().toString()).param("dificuldade", "FACIL")
				.param("enunciado", "<p>Qual comando lê dados?</p><script>alert(1)</script>")
				.param("alternativas", "INSERT", "", "SELECT", "", "", "")
				.param("correta", "2").param("justificativa", "SELECT consulta."))
				.andExpect(status().is3xxRedirection())
				.andExpect(flash().attribute("sucesso", containsString("salva")));

		Questao q = questoes.doProfessor(professor.getId(), new QuestaoService.Filtro(null, null, false)).getFirst();
		assertThat(q.getEnunciadoHtml()).contains("Qual comando").doesNotContain("script");
		assertThat(q.getAlternativas()).extracting(Alternativa::getTexto).containsExactly("INSERT", "SELECT");
		assertThat(q.getIndiceCorreta()).isEqualTo(1);

		mvc.perform(get("/professor/questoes").session(sessaoProfessor))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Banco de Dados › SQL")))
				.andExpect(content().string(containsString("Qual comando lê dados?")));
	}

	@Test
	void questaoInvalidaEhRecusadaComMensagem() {
		assertThatThrownBy(() -> DadosQuestao.validar(sql.getId(), Dificuldade.FACIL, "<p>Enunciado</p>", null,
				List.of("Só uma", "", ""), 0)).isInstanceOf(RegraNegocioException.class).hasMessageContaining("de 2 a 6");
		assertThatThrownBy(() -> DadosQuestao.validar(sql.getId(), Dificuldade.FACIL, "<p>Enunciado</p>", null,
				List.of("A", "B"), null)).hasMessageContaining("correta");
		assertThatThrownBy(() -> DadosQuestao.validar(sql.getId(), Dificuldade.FACIL, "<p>Enunciado</p>", null,
				List.of("A", "a"), 0)).hasMessageContaining("repetidas");
		assertThatThrownBy(() -> DadosQuestao.validar(sql.getId(), Dificuldade.FACIL, "<p> </p>", null,
				List.of("A", "B"), 0)).hasMessageContaining("enunciado");
	}

	@Test
	void questaoUsadaEhArquivadaEmVezDeExcluida() {
		Questao usada = questao(sql, Dificuldade.FACIL, "Q1");
		Questao livre = questao(sql, Dificuldade.FACIL, "Q2");
		simuladoManual(1, usada);

		assertThat(questoes.excluir(livre.getId(), professor.getId())).isTrue();
		assertThat(questoes.excluir(usada.getId(), professor.getId())).isFalse();
		assertThat(questoes.doProfessor(usada.getId(), professor.getId()).isArquivada()).isTrue();
	}

	@Test
	void outroProfessorNaoMexeNaQuestao() throws Exception {
		Questao q = questao(sql, Dificuldade.FACIL, "Q1");
		criarUsuario("Outro", "outro@teste.local");
		var sessaoOutro = entrar("outro@teste.local", SENHA);
		mvc.perform(get("/professor/questoes/" + q.getId() + "/editar").session(sessaoOutro)).andExpect(status().isForbidden());
	}

	// ---------- Categorias ----------

	@Test
	void soAdminRenomeiaMoveEExcluiCategoria() throws Exception {
		mvc.perform(get("/admin/categorias").session(sessaoProfessor)).andExpect(status().isForbidden());

		criarUsuario("Admin", "admin@teste.local", Papel.ADMIN);
		var sessaoAdmin = entrar("admin@teste.local", SENHA);
		mvc.perform(get("/admin/categorias").session(sessaoAdmin)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Categorias de Questões")));

		mvc.perform(post("/admin/categorias/" + bd.getId() + "/mover").param("paiId", sql.getId().toString())
				.session(sessaoAdmin).with(csrf()))
				.andExpect(flash().attribute("erro", containsString("dentro dela mesma")));

		questao(sql, Dificuldade.FACIL, "Q1");
		mvc.perform(post("/admin/categorias/" + sql.getId() + "/excluir").session(sessaoAdmin).with(csrf()))
				.andExpect(flash().attribute("erro", containsString("tem questões")));

		mvc.perform(post("/admin/categorias/" + sql.getId() + "/renomear").param("nome", "Linguagem SQL")
				.session(sessaoAdmin).with(csrf()))
				.andExpect(flash().attribute("sucesso", "Categoria renomeada."));
		assertThat(categorias.buscar(sql.getId()).getNome()).isEqualTo("Linguagem SQL");

		assertThatThrownBy(() -> categorias.criar("linguagem sql", bd.getId())).hasMessageContaining("Já existe");
	}

	// ---------- Regra de sorteio ----------

	@Test
	void regraSemQuestoesSuficientesNaoPublicaEConsultaFiltraDificuldade() {
		questao(sql, Dificuldade.FACIL, "F1");
		questao(sql, Dificuldade.DIFICIL, "D1");
		questao(bd, Dificuldade.FACIL, "F2");

		assertThat(questoes.disponiveis(professor.getId(), bd.getId(), null)).hasSize(3);
		assertThat(questoes.disponiveis(professor.getId(), bd.getId(), Dificuldade.FACIL)).hasSize(2);
		assertThat(questoes.disponiveis(professor.getId(), sql.getId(), Dificuldade.FACIL)).hasSize(1);

		Simulado s = simulados.criar(turma.getId(), professor.getId(),
				DadosSimulado.validar("Sorteio", null, ModoSimulado.REGRA, null, true, true, null));
		simulados.adicionarRegra(turma.getId(), s.getId(), professor.getId(), bd.getId(), Dificuldade.FACIL, 3);
		assertThatThrownBy(() -> simulados.publicar(turma.getId(), s.getId(), professor.getId(), true))
				.hasMessageContaining("Faltam questões");

		simulados.removerRegra(turma.getId(), s.getId(), professor.getId(), 0);
		simulados.adicionarRegra(turma.getId(), s.getId(), professor.getId(), bd.getId(), Dificuldade.FACIL, 2);
		simulados.adicionarRegra(turma.getId(), s.getId(), professor.getId(), sql.getId(), null, 1);
		simulados.publicar(turma.getId(), s.getId(), professor.getId(), true);

		Tentativa t = tentativas.iniciar(turma.getId(), s.getId(), aluno.getId());
		var copias = questoesDaTentativa.findByTentativaIdOrderByOrdemAsc(t.getId());
		assertThat(copias).hasSize(3);
		assertThat(copias).extracting(TentativaQuestao::getQuestaoId).doesNotHaveDuplicates();
	}

	// ---------- Aluno ----------

	@Test
	void alunoFazResponderAoClicarFinalizaEVeCorrecao() throws Exception {
		Questao q1 = questao(sql, Dificuldade.FACIL, "Q1");
		Questao q2 = questao(sql, Dificuldade.MEDIO, "Q2");
		Simulado s = simuladoManual(2, q1, q2);
		var sessaoAluno = entrar("ana@teste.local", SENHA);

		mvc.perform(get("/aluno/turmas/" + turma.getId()).session(sessaoAluno))
				.andExpect(content().string(containsString("Simulado 1")));

		var redirecionado = mvc.perform(post("/aluno/turmas/" + turma.getId() + "/simulados/" + s.getId() + "/iniciar")
				.session(sessaoAluno).with(csrf())).andExpect(status().is3xxRedirection()).andReturn()
				.getResponse().getRedirectedUrl();
		Long tid = Long.valueOf(redirecionado.substring(redirecionado.lastIndexOf('/') + 1));

		mvc.perform(get("/aluno/tentativas/" + tid).session(sessaoAluno)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Certa Q1")))
				.andExpect(content().string(not(containsString("Porque sim."))));

		mvc.perform(post("/aluno/tentativas/" + tid + "/responder").param("ordem", "0").param("alternativa", "0")
				.session(sessaoAluno).with(csrf())).andExpect(status().isNoContent());
		mvc.perform(post("/aluno/tentativas/" + tid).param("q1", "1").param("acao", "finalizar")
				.session(sessaoAluno).with(csrf()))
				.andExpect(flash().attribute("sucesso", containsString("5,0")));

		mvc.perform(get("/aluno/tentativas/" + tid).session(sessaoAluno)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Resultado")))
				.andExpect(content().string(containsString("Porque sim.")))
				.andExpect(content().string(containsString("Sua resposta")));

		// Depois de finalizada, não aceita mais resposta
		mvc.perform(post("/aluno/tentativas/" + tid + "/responder").param("ordem", "1").param("alternativa", "0")
				.session(sessaoAluno).with(csrf())).andExpect(status().isConflict());

		// Professor vê a nota e o acerto por questão
		mvc.perform(get(base(s) + "/resultados").session(sessaoProfessor)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Ana")))
				.andExpect(content().string(containsString("5,0")))
				.andExpect(content().string(containsString("100%")))
				.andExpect(content().string(containsString("0%")));
	}

	@Test
	void valeAMaiorNotaERespeitaOLimiteDeTentativas() {
		Questao q1 = questao(sql, Dificuldade.FACIL, "Q1");
		Simulado s = simuladoManual(2, q1);

		Tentativa t1 = tentativas.iniciar(turma.getId(), s.getId(), aluno.getId());
		tentativas.responder(t1.getId(), aluno.getId(), 0, 0);
		assertThat(tentativas.finalizar(t1.getId(), aluno.getId()).getNota()).isEqualByComparingTo("10.0");

		Tentativa t2 = tentativas.iniciar(turma.getId(), s.getId(), aluno.getId());
		assertThat(tentativas.iniciar(turma.getId(), s.getId(), aluno.getId()).getId()).isEqualTo(t2.getId());
		tentativas.finalizar(t2.getId(), aluno.getId());

		var situacao = tentativas.situacao(turma.getId(), s.getId(), aluno.getId());
		assertThat(situacao.melhorNota()).isEqualByComparingTo(BigDecimal.TEN);
		assertThat(situacao.isPodeIniciar()).isFalse();
		assertThatThrownBy(() -> tentativas.iniciar(turma.getId(), s.getId(), aluno.getId()))
				.hasMessageContaining("todas as tentativas");
	}

	@Test
	void tentativaGuardaCopiaEComposicaoFicaFixaDepoisDaPrimeira() {
		Questao q1 = questao(sql, Dificuldade.FACIL, "Original");
		Questao q2 = questao(sql, Dificuldade.FACIL, "Outra");
		Simulado s = simuladoManual(null, q1);
		Tentativa t = tentativas.iniciar(turma.getId(), s.getId(), aluno.getId());

		questoes.editar(q1.getId(), professor.getId(), DadosQuestao.validar(sql.getId(), Dificuldade.DIFICIL,
				"<p>Mudou</p>", null, List.of("X", "Y"), 1));
		var copia = questoesDaTentativa.findByTentativaIdOrderByOrdemAsc(t.getId()).getFirst();
		assertThat(copia.getEnunciadoHtml()).contains("Original");
		assertThat(copia.getAlternativas()).containsExactly("Certa Original", "Errada Original");
		assertThat(copia.getCorreta()).isZero();

		assertThatThrownBy(() -> simulados.adicionarQuestoes(turma.getId(), s.getId(), professor.getId(), List.of(q2.getId())))
				.hasMessageContaining("já tem tentativas");
		assertThatThrownBy(() -> simulados.excluir(turma.getId(), s.getId(), professor.getId()))
				.hasMessageContaining("não pode ser excluído");
	}

	@Test
	void prazoVencidoFinalizaTentativaAbertaEBloqueiaNova() {
		Questao q1 = questao(sql, Dificuldade.FACIL, "Q1");
		Simulado s = simulados.criar(turma.getId(), professor.getId(), DadosSimulado.validar("Com prazo", null,
				ModoSimulado.MANUAL, null, false, false, relogio.instant().plus(Duration.ofHours(1))));
		simulados.adicionarQuestoes(turma.getId(), s.getId(), professor.getId(), List.of(q1.getId()));
		simulados.publicar(turma.getId(), s.getId(), professor.getId(), true);

		Tentativa t = tentativas.iniciar(turma.getId(), s.getId(), aluno.getId());
		tentativas.responder(t.getId(), aluno.getId(), 0, 0);
		relogio.avancar(Duration.ofHours(2));

		var completa = tentativas.tentativa(t.getId(), aluno.getId());
		assertThat(completa.tentativa().isFinalizada()).isTrue();
		assertThat(completa.tentativa().getNota()).isEqualByComparingTo("10.0");
		assertThatThrownBy(() -> tentativas.responder(t.getId(), aluno.getId(), 0, 1)).hasMessageContaining("finalizada");
		assertThatThrownBy(() -> tentativas.iniciar(turma.getId(), s.getId(), aluno.getId())).hasMessageContaining("prazo");
	}

	@Test
	void outroAlunoNaoVeTentativaENaoMatriculadoNaoVeSimulado() throws Exception {
		Questao q1 = questao(sql, Dificuldade.FACIL, "Q1");
		Simulado s = simuladoManual(1, q1);
		Tentativa t = tentativas.iniciar(turma.getId(), s.getId(), aluno.getId());

		aluno("Bruno", "bruno@teste.local");
		var sessaoBruno = entrar("bruno@teste.local", SENHA);
		mvc.perform(get("/aluno/tentativas/" + t.getId()).session(sessaoBruno)).andExpect(status().isForbidden());

		Usuario fora = criarUsuario("Fora", "fora@teste.local");
		jdbc.update("DELETE FROM usuario_papel WHERE usuario_id = ?", fora.getId());
		var sessaoFora = entrar("fora@teste.local", SENHA);
		mvc.perform(get("/aluno/turmas/" + turma.getId() + "/simulados/" + s.getId()).session(sessaoFora))
				.andExpect(status().isForbidden());
	}

	@Test
	void rascunhoNaoApareceParaOAluno() throws Exception {
		Questao q1 = questao(sql, Dificuldade.FACIL, "Q1");
		Simulado s = simulados.criar(turma.getId(), professor.getId(),
				DadosSimulado.validar("Escondido", null, ModoSimulado.MANUAL, 1, false, false, null));
		simulados.adicionarQuestoes(turma.getId(), s.getId(), professor.getId(), List.of(q1.getId()));

		var sessaoAluno = entrar("ana@teste.local", SENHA);
		mvc.perform(get("/aluno/simulados").session(sessaoAluno)).andExpect(content().string(not(containsString("Escondido"))));
		mvc.perform(get("/aluno/turmas/" + turma.getId() + "/simulados/" + s.getId()).session(sessaoAluno))
				.andExpect(status().isNotFound());
	}

	@Test
	void telasDoProfessorAbrem() throws Exception {
		Questao q1 = questao(sql, Dificuldade.FACIL, "Q1");
		Simulado s = simuladoManual(1, q1);
		mvc.perform(get("/professor/simulados").session(sessaoProfessor)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Simulado 1")));
		mvc.perform(get("/professor/turmas/" + turma.getId() + "/simulados").session(sessaoProfessor)).andExpect(status().isOk());
		mvc.perform(get(base(s)).session(sessaoProfessor)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Voltar a Rascunho")));
		mvc.perform(get(base(s) + "/editar").session(sessaoProfessor)).andExpect(status().isOk());
		mvc.perform(get("/professor/turmas/" + turma.getId() + "/simulados/novo").session(sessaoProfessor)).andExpect(status().isOk());
		mvc.perform(get("/professor/questoes/nova").session(sessaoProfessor)).andExpect(status().isOk());
		mvc.perform(get("/dashboard/professor").session(sessaoProfessor)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Abertos para os alunos")));

		mvc.perform(post("/professor/turmas/" + turma.getId() + "/simulados").session(sessaoProfessor).with(csrf())
				.param("titulo", "Novo pela tela").param("modo", "REGRA").param("maxTentativas", "")
				.param("encerraEm", "2030-01-10T18:30"))
				.andExpect(status().is3xxRedirection());
		Simulado novo = simulados.daTurma(turma.getId(), professor.getId()).getFirst();
		assertThat(novo.getTitulo()).isEqualTo("Novo pela tela");
		assertThat(novo.getMaxTentativas()).isNull();
		assertThat(novo.getEncerraEm()).hasToString("2030-01-10T21:30:00Z");
	}
}
