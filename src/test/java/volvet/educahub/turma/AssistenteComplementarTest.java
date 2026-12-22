package volvet.educahub.turma;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;

import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.conteudo.ConteudoService;
import volvet.educahub.identidade.IdentidadeTesteBase;
import volvet.educahub.identidade.convite.OrigemIngresso;
import volvet.educahub.identidade.usuario.Usuario;
import volvet.educahub.turma.EventosTurma.SaidaVoluntaria;

/** Fase 5: turma complementar (ingresso imediato, saída livre, bloqueio) e assistentes. */
class AssistenteComplementarTest extends IdentidadeTesteBase {

	@Autowired
	TurmaService turmas;

	@Autowired
	LinkTurmaService links;

	@Autowired
	MatriculaService matriculas;

	@Autowired
	IngressoService ingresso;

	@Autowired
	AssistenteService assistentes;

	@Autowired
	ConteudoService conteudo;

	@Autowired
	MatriculaRepository repositorio;

	Usuario professor;
	Turma regular;
	Turma complementar;

	@BeforeEach
	void preparar() {
		professor = criarUsuario("Prof. Hélton", "prof@teste.local");
		regular = turmas.criar(professor.getId(),
				DadosTurma.validar("Banco de Dados", "Fundamentos de BD", "2027/1", null, CorTurma.VERDE));
		complementar = turmas.criar(professor.getId(), TipoTurma.COMPLEMENTAR,
				DadosTurma.validar("Reforço de SQL", "Consultas", null, null, CorTurma.PETROLEO));
	}

	private Usuario aluno(String nome, String email) {
		Usuario u = criarUsuario(nome, email);
		jdbc.update("DELETE FROM usuario_papel WHERE usuario_id = ?", u.getId());
		return u;
	}

	private Matricula aprovada(Turma turma, Usuario aluno) {
		Matricula m = matriculas.solicitar(turma.getId(), aluno.getId(), OrigemIngresso.CONVITE);
		if (m.getSituacao() == SituacaoMatricula.PENDENTE) {
			matriculas.aprovar(m.getId(), professor.getId());
		}
		return repositorio.findById(m.getId()).orElseThrow();
	}

	// ---------- Turma complementar ----------

	@Test
	void complementarAprovaNaHoraPeloLinkERegularContinuaPendente() {
		Usuario ana = aluno("Ana", "ana@teste.local");
		String tokenComp = links.gerar(complementar.getId(), professor.getId(), null).getToken();
		String tokenReg = links.gerar(regular.getId(), professor.getId(), null).getToken();

		assertThat(ingresso.solicitarPeloLink(tokenComp, ana.getId()).getSituacao()).isEqualTo(SituacaoMatricula.APROVADA);
		assertThat(ingresso.solicitarPeloLink(tokenReg, ana.getId()).getSituacao()).isEqualTo(SituacaoMatricula.PENDENTE);
		assertThat(turmas.buscar(complementar.getId()).isComplementar()).isTrue();
	}

	@Test
	void saidaDaComplementarDispensaJustificativaENaoAvisaProfessor() {
		Usuario ana = aluno("Ana", "ana@teste.local");
		aprovada(complementar, ana);
		matriculas.sair(complementar.getId(), ana.getId(), "");
		assertThat(eventos.stream(SaidaVoluntaria.class)).isEmpty();

		Usuario bia = aluno("Bia", "bia@teste.local");
		aprovada(regular, bia);
		assertThatThrownBy(() -> matriculas.sair(regular.getId(), bia.getId(), "curta"))
				.isInstanceOf(RegraNegocioException.class);
	}

	@Test
	void bloqueioDesligaImpedeVoltaEPodeSerRetirado() {
		Usuario ana = aluno("Ana", "ana@teste.local");
		Matricula m = aprovada(complementar, ana);

		matriculas.bloquear(complementar.getId(), ana.getId(), professor.getId(), "Spam no fórum");
		Matricula depois = repositorio.findById(m.getId()).orElseThrow();
		assertThat(depois.getSituacao()).isEqualTo(SituacaoMatricula.DESLIGADA);
		assertThat(depois.getMotivoSaida()).isEqualTo(MotivoSaida.BLOQUEIO);
		assertThat(matriculas.bloqueado(complementar.getId(), ana.getId())).isTrue();

		assertThatThrownBy(() -> matriculas.solicitar(complementar.getId(), ana.getId(), OrigemIngresso.LINK))
				.isInstanceOf(RegraNegocioException.class).hasMessageContaining("não pode ingressar");
		assertThatThrownBy(() -> ingresso.convidar(complementar.getId(), professor.getId(), "Ana", "ana@teste.local"))
				.isInstanceOf(RegraNegocioException.class);

		Long bloqueioId = matriculas.bloqueados(complementar.getId()).getFirst().bloqueio().getId();
		matriculas.desbloquear(complementar.getId(), bloqueioId, professor.getId());
		assertThat(matriculas.solicitar(complementar.getId(), ana.getId(), OrigemIngresso.LINK).getSituacao())
				.isEqualTo(SituacaoMatricula.APROVADA);
	}

	@Test
	void bloqueioSoExisteNaComplementarENaoAtingeEquipe() {
		Usuario ana = aluno("Ana", "ana@teste.local");
		aprovada(regular, ana);
		assertThatThrownBy(() -> matriculas.bloquear(regular.getId(), ana.getId(), professor.getId(), null))
				.isInstanceOf(RegraNegocioException.class);
		assertThatThrownBy(() -> matriculas.bloquear(complementar.getId(), professor.getId(), professor.getId(), null))
				.isInstanceOf(RegraNegocioException.class);
	}

	// ---------- Assistentes ----------

	@Test
	void responsavelAdicionaPorEmailEPromoveAlunoQueContinuaAluno() {
		Usuario colega = criarUsuario("Colega", "colega@teste.local");
		assistentes.adicionarPorEmail(regular.getId(), professor.getId(), "colega@teste.local");
		assertThat(turmas.ehAssistente(regular.getId(), colega.getId())).isTrue();
		assertThatThrownBy(() -> assistentes.adicionarPorEmail(regular.getId(), professor.getId(), "colega@teste.local"))
				.isInstanceOf(RegraNegocioException.class);
		assertThatThrownBy(() -> assistentes.adicionarPorEmail(regular.getId(), professor.getId(), "ninguem@teste.local"))
				.isInstanceOf(RegraNegocioException.class).hasMessageContaining("Não há conta");

		Usuario ana = aluno("Ana", "ana@teste.local");
		Matricula m = aprovada(regular, ana);
		assistentes.promover(regular.getId(), professor.getId(), m.getId());
		assertThat(turmas.ehAssistente(regular.getId(), ana.getId())).isTrue();
		assertThat(repositorio.findById(m.getId()).orElseThrow().getSituacao()).isEqualTo(SituacaoMatricula.APROVADA);
		assertThat(assistentes.ativos(regular.getId())).hasSize(2);
	}

	@Test
	void retirarPapelGuardaHistoricoETiraAcesso() {
		Usuario colega = criarUsuario("Colega", "colega@teste.local");
		Assistente a = assistentes.adicionarPorEmail(regular.getId(), professor.getId(), "colega@teste.local");
		assistentes.remover(regular.getId(), professor.getId(), a.getId());

		assertThat(turmas.ehAssistente(regular.getId(), colega.getId())).isFalse();
		assertThat(assistentes.ativos(regular.getId())).isEmpty();
		assertThat(assistentes.historico(regular.getId())).hasSize(1);
		assertThatThrownBy(() -> turmas.daEquipe(regular.getId(), colega.getId()))
				.isInstanceOf(AccessDeniedException.class);
	}

	@Test
	void assistenteNaoGerenciaAssistentes() {
		Usuario colega = criarUsuario("Colega", "colega@teste.local");
		criarUsuario("Outro", "outro@teste.local");
		assistentes.adicionarPorEmail(regular.getId(), professor.getId(), "colega@teste.local");
		assertThatThrownBy(() -> assistentes.adicionarPorEmail(regular.getId(), colega.getId(), "outro@teste.local"))
				.isInstanceOf(AccessDeniedException.class);
	}

	@Test
	void assistenteCuidaDoConteudoEDosAlunos() {
		Usuario colega = criarUsuario("Colega", "colega@teste.local");
		assistentes.adicionarPorEmail(regular.getId(), professor.getId(), "colega@teste.local");

		conteudo.criarTopico(regular.getId(), colega.getId(), "Unidade 1", null);
		Usuario ana = aluno("Ana", "ana@teste.local");
		Matricula m = matriculas.solicitar(regular.getId(), ana.getId(), OrigemIngresso.LINK);
		matriculas.aprovar(m.getId(), colega.getId());
		assertThat(repositorio.findById(m.getId()).orElseThrow().getSituacao()).isEqualTo(SituacaoMatricula.APROVADA);
	}

	@Test
	void telasDoAssistente() throws Exception {
		criarUsuario("Colega", "colega@teste.local");
		assistentes.adicionarPorEmail(regular.getId(), professor.getId(), "colega@teste.local");
		var sessao = entrar("colega@teste.local", SENHA);

		String turma = "/professor/turmas/" + regular.getId();
		mvc.perform(get(turma).session(sessao)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Você é Assistente")));
		mvc.perform(get(turma + "/conteudo").session(sessao)).andExpect(status().isOk());
		mvc.perform(get(turma + "/simulados").session(sessao)).andExpect(status().isOk());
		mvc.perform(get(turma + "/editar").session(sessao)).andExpect(status().isForbidden());
		mvc.perform(get(turma + "/encerrar").session(sessao)).andExpect(status().isForbidden());
		mvc.perform(get("/professor/turmas/" + complementar.getId()).session(sessao)).andExpect(status().isForbidden());

		mvc.perform(post("/visualizacao").param("perfil", "ASSISTENTE").session(sessao).with(csrf()))
				.andExpect(status().is3xxRedirection());
		mvc.perform(get("/dashboard/assistente").session(sessao)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Banco de Dados")));
		mvc.perform(get("/assistente/turmas").session(sessao)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Banco de Dados")));
	}

	@Test
	void alunoPromovidoGanhaPerfilDeAssistenteMasNaoCriaTurma() throws Exception {
		Usuario ana = aluno("Ana", "ana@teste.local");
		Matricula m = aprovada(regular, ana);
		var sessao = entrar("ana@teste.local", SENHA);
		mvc.perform(get("/dashboard/assistente").session(sessao)).andExpect(status().is3xxRedirection());

		assistentes.promover(regular.getId(), professor.getId(), m.getId());
		mvc.perform(post("/visualizacao").param("perfil", "ASSISTENTE").session(sessao).with(csrf()))
				.andExpect(status().is3xxRedirection());
		mvc.perform(get("/dashboard/assistente").session(sessao)).andExpect(status().isOk());
		mvc.perform(get("/professor/turmas/nova").session(sessao)).andExpect(status().isForbidden());
		mvc.perform(get("/professor/turmas").session(sessao)).andExpect(status().isForbidden());
		mvc.perform(get("/aluno/turmas/" + regular.getId()).session(sessao)).andExpect(status().isOk());
	}

	@Test
	void professorVeBotoesDaComplementar() throws Exception {
		var sessao = entrar("prof@teste.local", SENHA);
		mvc.perform(get("/professor/turmas").session(sessao)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Nova Turma Complementar")));
		mvc.perform(get("/professor/turmas/nova").param("tipo", "COMPLEMENTAR").session(sessao)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Nova Turma Complementar")));
		mvc.perform(post("/professor/turmas").session(sessao).with(csrf()).param("tipo", "COMPLEMENTAR")
				.param("nome", "Oficina").param("disciplina", "Git").param("cor", "VERDE"))
				.andExpect(status().is3xxRedirection());
		assertThat(jdbc.queryForObject("SELECT tipo FROM turma WHERE nome = 'Oficina'", String.class))
				.isEqualTo("COMPLEMENTAR");
	}
}
