package volvet.educahub.simulado;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;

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

/** Fase 6: banco geral de questões e curadoria do ADMIN. */
class BancoGeralCuradoriaTest extends IdentidadeTesteBase {

	@Autowired
	TurmaService turmas;

	@Autowired
	MatriculaService matriculas;

	@Autowired
	CategoriaService categorias;

	@Autowired
	QuestaoService questoes;

	@Autowired
	CuradoriaService curadoria;

	@Autowired
	SimuladoService simulados;

	@Autowired
	TentativaService tentativas;

	@Autowired
	TentativaQuestaoRepository questoesDaTentativa;

	Usuario professor;
	Usuario outro;
	Usuario admin;
	Usuario aluno;
	Turma turma;
	Categoria sql;

	@BeforeEach
	void preparar() {
		professor = criarUsuario("Prof. Hélton", "prof@teste.local");
		outro = criarUsuario("Prof. Outro", "outro@teste.local");
		admin = criarUsuario("Admin", "admin@teste.local", Papel.ADMIN);
		turma = turmas.criar(outro.getId(), DadosTurma.validar("Banco de Dados", "BD", null, null, CorTurma.VERDE));
		aluno = criarUsuario("Ana", "ana@teste.local");
		jdbc.update("DELETE FROM usuario_papel WHERE usuario_id = ?", aluno.getId());
		Matricula m = matriculas.solicitar(turma.getId(), aluno.getId(), OrigemIngresso.CONVITE);
		matriculas.aprovar(m.getId(), outro.getId());
		sql = categorias.criar("SQL", null);
	}

	private DadosQuestao dados(String enunciado, Dificuldade dificuldade) {
		return DadosQuestao.validar(sql.getId(), dificuldade, "<p>" + enunciado + "</p>", "Porque sim.",
				List.of("Certa", "Errada"), 0);
	}

	@Test
	void promoverCriaCopiaIndependenteComOrigem() {
		Questao original = questoes.criar(professor.getId(), dados("Original", Dificuldade.FACIL));
		assertThat(original.getCuradoria()).isEqualTo(Curadoria.NAO_REVISADA);

		Questao copia = curadoria.promover(original.getId(), admin.getId());
		assertThat(copia.isGeral()).isTrue();
		assertThat(copia.getProfessorId()).isNull();
		assertThat(copia.getOrigemQuestaoId()).isEqualTo(original.getId());
		assertThat(copia.getOrigemProfessorId()).isEqualTo(professor.getId());
		assertThat(questoes.doProfessor(original.getId(), professor.getId()).getCuradoria()).isEqualTo(Curadoria.PROMOVIDA);

		questoes.editar(original.getId(), professor.getId(), dados("Alterada pelo professor", Dificuldade.DIFICIL));
		assertThat(questoes.doBancoGeral(copia.getId()).getEnunciadoHtml()).isEqualTo("<p>Original</p>");

		assertThatThrownBy(() -> curadoria.promover(original.getId(), admin.getId())).hasMessageContaining("já foi promovida");
		assertThatThrownBy(() -> curadoria.promover(copia.getId(), admin.getId())).hasMessageContaining("professores");

		// O professor apaga a original (nunca usada): a cópia continua, com o autor registrado.
		assertThat(questoes.excluir(original.getId(), professor.getId())).isTrue();
		Questao depois = questoes.doBancoGeral(copia.getId());
		assertThat(depois.getOrigemQuestaoId()).isNull();
		assertThat(depois.getOrigemProfessorId()).isEqualTo(professor.getId());
	}

	@Test
	void descartarEReabrirMudamAFila() {
		Questao q = questoes.criar(professor.getId(), dados("Q", Dificuldade.MEDIO));
		var naoRevisadas = new CuradoriaService.FiltroCuradoria(Curadoria.NAO_REVISADA, null, null, null);
		assertThat(curadoria.fila(naoRevisadas)).hasSize(1);
		assertThat(curadoria.resumo().naoRevisadas()).isEqualTo(1);

		curadoria.descartar(q.getId(), admin.getId());
		assertThat(curadoria.fila(naoRevisadas)).isEmpty();
		assertThat(curadoria.fila(new CuradoriaService.FiltroCuradoria(Curadoria.DESCARTADA, professor.getId(), null, null)))
				.hasSize(1);

		curadoria.reabrir(q.getId(), admin.getId());
		assertThat(curadoria.fila(naoRevisadas)).hasSize(1);
		curadoria.promover(q.getId(), admin.getId());
		assertThatThrownBy(() -> curadoria.descartar(q.getId(), admin.getId())).hasMessageContaining("banco geral");
	}

	@Test
	void professorUsaQuestaoDoBancoGeralMasNaoAlteraNemUsaADeOutro() {
		Questao doOutroProfessor = questoes.criar(professor.getId(), dados("Do Hélton", Dificuldade.FACIL));
		Questao geral = questoes.criarNoBancoGeral(dados("Geral", Dificuldade.FACIL));

		Simulado s = simulados.criar(turma.getId(), outro.getId(),
				DadosSimulado.validar("Manual", null, ModoSimulado.MANUAL, null, false, false, null));
		assertThat(simulados.adicionarQuestoes(turma.getId(), s.getId(), outro.getId(), List.of(geral.getId()))).isEqualTo(1);
		assertThatThrownBy(() -> simulados.adicionarQuestoes(turma.getId(), s.getId(), outro.getId(), List.of(doOutroProfessor.getId())))
				.isInstanceOf(AccessDeniedException.class);
		assertThatThrownBy(() -> questoes.doProfessor(geral.getId(), outro.getId())).isInstanceOf(AccessDeniedException.class);

		simulados.publicar(turma.getId(), s.getId(), outro.getId(), true);
		Tentativa t = tentativas.iniciar(turma.getId(), s.getId(), aluno.getId());
		assertThat(questoesDaTentativa.findByTentativaIdOrderByOrdemAsc(t.getId())).hasSize(1);

		// Usada em simulado: excluir no banco geral vira arquivar.
		assertThat(questoes.excluirDoBancoGeral(geral.getId())).isFalse();
		assertThat(questoes.doBancoGeral(geral.getId()).isArquivada()).isTrue();
	}

	@Test
	void regraSoSorteiaDoBancoGeralQuandoMarcado() {
		questoes.criar(outro.getId(), dados("Minha", Dificuldade.FACIL));
		questoes.criarNoBancoGeral(dados("Geral 1", Dificuldade.FACIL));
		questoes.criarNoBancoGeral(dados("Geral 2", Dificuldade.FACIL));

		Simulado semGeral = simulados.criar(turma.getId(), outro.getId(),
				DadosSimulado.validar("Só meu banco", null, ModoSimulado.REGRA, null, false, false, null, false));
		simulados.adicionarRegra(turma.getId(), semGeral.getId(), outro.getId(), sql.getId(), null, 3);
		assertThatThrownBy(() -> simulados.publicar(turma.getId(), semGeral.getId(), outro.getId(), true))
				.hasMessageContaining("Faltam questões");

		Simulado comGeral = simulados.criar(turma.getId(), outro.getId(),
				DadosSimulado.validar("Com geral", null, ModoSimulado.REGRA, null, false, false, null, true));
		assertThat(comGeral.isUsarBancoGeral()).isTrue();
		simulados.adicionarRegra(turma.getId(), comGeral.getId(), outro.getId(), sql.getId(), null, 3);
		simulados.publicar(turma.getId(), comGeral.getId(), outro.getId(), true);
		Tentativa t = tentativas.iniciar(turma.getId(), comGeral.getId(), aluno.getId());
		assertThat(questoesDaTentativa.findByTentativaIdOrderByOrdemAsc(t.getId())).hasSize(3);

		// No modo manual a marcação não vale (não há sorteio).
		assertThat(DadosSimulado.validar("M", null, ModoSimulado.MANUAL, null, false, false, null, true).usarBancoGeral()).isFalse();
	}

	@Test
	void telasDoAdminEDoProfessor() throws Exception {
		Questao q = questoes.criar(professor.getId(), dados("Para revisar", Dificuldade.FACIL));
		var sessaoProfessor = entrar("prof@teste.local", SENHA);
		mvc.perform(get("/admin/curadoria").session(sessaoProfessor)).andExpect(status().isForbidden());
		mvc.perform(get("/admin/questoes").session(sessaoProfessor)).andExpect(status().isForbidden());

		var sessaoAdmin = entrar("admin@teste.local", SENHA);
		mvc.perform(get("/admin/curadoria").session(sessaoAdmin)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Para revisar")));
		mvc.perform(post("/admin/curadoria/" + q.getId() + "/promover").param("voltar", "/admin/curadoria?situacao=TODAS")
				.session(sessaoAdmin).with(csrf()))
				.andExpect(status().is3xxRedirection())
				.andExpect(flash().attribute("sucesso", containsString("promovida")));
		mvc.perform(get("/admin/curadoria").param("situacao", "TODAS").session(sessaoAdmin)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Promovida")));
		mvc.perform(get("/admin/questoes").session(sessaoAdmin)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Origem: Prof. Hélton")));
		mvc.perform(get("/admin/questoes/nova").session(sessaoAdmin)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Banco Geral")));
		mvc.perform(post("/admin/questoes").session(sessaoAdmin).with(csrf())
				.param("categoriaId", sql.getId().toString()).param("dificuldade", "MEDIO")
				.param("enunciado", "<p>Criada pelo admin</p>").param("alternativas", "A", "B", "", "", "", "")
				.param("correta", "1"))
				.andExpect(flash().attribute("sucesso", "Questão salva no banco geral."));
		mvc.perform(get("/dashboard/admin").session(sessaoAdmin)).andExpect(status().isOk());

		mvc.perform(get("/professor/questoes/geral").session(sessaoProfessor)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Criada pelo admin")));
		mvc.perform(get("/professor/questoes").session(sessaoProfessor)).andExpect(status().isOk())
				.andExpect(content().string(containsString("No Banco Geral")));
	}
}
