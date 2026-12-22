package volvet.educahub.turma;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.IdentidadeTesteBase;
import volvet.educahub.identidade.convite.OrigemIngresso;
import volvet.educahub.identidade.email.EventosIdentidade.ConviteEmitido;
import volvet.educahub.identidade.usuario.Papel;
import volvet.educahub.identidade.usuario.Usuario;
import volvet.educahub.turma.EventosTurma.LinkUsadoPorQuemTemConta;
import volvet.educahub.turma.EventosTurma.MatriculaDecidida;
import volvet.educahub.turma.EventosTurma.SaidaVoluntaria;

/** Fase 2: turma regular, link, convite individual, solicitações, saída, desligamento e encerramento. */
class TurmaTest extends IdentidadeTesteBase {

	@Autowired
	TurmaService turmas;

	@Autowired
	LinkTurmaService links;

	@Autowired
	MatriculaService matriculas;

	@Autowired
	IngressoService ingresso;

	@Autowired
	MatriculaRepository repositorio;

	Usuario professor;
	Turma turma;

	@BeforeEach
	void preparar() {
		professor = criarUsuario("Prof. Hélton", "prof@teste.local");
		turma = turmas.criar(professor.getId(),
				DadosTurma.validar("Banco de Dados", "Fundamentos de BD", "2027/1", null, CorTurma.VERDE));
	}

	/** Conta sem papel global (como um aluno real). */
	private Usuario aluno(String nome, String email) {
		Usuario u = criarUsuario(nome, email);
		jdbc.update("DELETE FROM usuario_papel WHERE usuario_id = ?", u.getId());
		return u;
	}

	private Matricula matriculaAprovada(Usuario aluno) {
		Matricula m = matriculas.solicitar(turma.getId(), aluno.getId(), OrigemIngresso.CONVITE);
		matriculas.aprovar(m.getId(), professor.getId());
		return repositorio.findById(m.getId()).orElseThrow();
	}

	// ---------- Turma ----------

	@Test
	void criarValidaCamposEEditarAltera() {
		assertThatThrownBy(() -> DadosTurma.validar(" ", "Disc", null, null, CorTurma.VERDE))
				.isInstanceOf(RegraNegocioException.class);
		turmas.editar(turma.getId(), professor.getId(),
				DadosTurma.validar("BD Noturno", "Fundamentos de BD", null, "Descrição", CorTurma.AMEIXA));
		Turma editada = turmas.buscar(turma.getId());
		assertThat(editada.getNome()).isEqualTo("BD Noturno");
		assertThat(editada.getCor()).isEqualTo(CorTurma.AMEIXA);
	}

	@Test
	void outroProfessorNaoVeNemAlteraATurma() throws Exception {
		criarUsuario("Outro", "outro@teste.local");
		var sessao = entrar("outro@teste.local", SENHA);
		mvc.perform(get("/professor/turmas/" + turma.getId()).session(sessao)).andExpect(status().isForbidden());
		mvc.perform(post("/professor/turmas/" + turma.getId() + "/link").session(sessao).with(csrf()))
				.andExpect(status().isForbidden());
	}

	@Test
	void alunoSemPapelDeProfessorNaoEntraNaAreaDoProfessor() throws Exception {
		aluno("Ana", "ana@teste.local");
		var sessao = entrar("ana@teste.local", SENHA);
		mvc.perform(get("/professor/turmas").session(sessao)).andExpect(status().isForbidden());
	}

	@Test
	void professorCriaTurmaPelaTelaEVeNaLista() throws Exception {
		var sessao = entrar("prof@teste.local", SENHA);
		mvc.perform(post("/professor/turmas").session(sessao).with(csrf())
				.param("nome", "Programação Java").param("disciplina", "POO").param("cor", "PETROLEO"))
				.andExpect(status().is3xxRedirection());
		mvc.perform(get("/professor/turmas").session(sessao))
				.andExpect(content().string(containsString("Programação Java")));
		mvc.perform(get("/dashboard/professor").session(sessao))
				.andExpect(content().string(containsString("Programação Java")));
	}

	@Test
	void encerrarExigeNomeEPreservaConsulta() {
		Usuario ana = aluno("Ana", "ana@teste.local");
		Usuario bia = aluno("Bia", "bia@teste.local");
		matriculaAprovada(ana);
		Matricula pendente = matriculas.solicitar(turma.getId(), bia.getId(), OrigemIngresso.CONVITE);
		links.gerar(turma.getId(), professor.getId(), null);

		assertThatThrownBy(() -> turmas.encerrar(turma.getId(), professor.getId(), "Banco"))
				.isInstanceOf(RegraNegocioException.class);
		turmas.encerrar(turma.getId(), professor.getId(), "  banco   de dados ");

		assertThat(turmas.buscar(turma.getId()).isAtiva()).isFalse();
		assertThat(repositorio.findById(pendente.getId()).orElseThrow().getSituacao()).isEqualTo(SituacaoMatricula.CANCELADA);
		assertThat(matriculas.temAcesso(turma.getId(), ana.getId())).isTrue();
		assertThat(links.vigente(turma.getId())).isEmpty();
		assertThatThrownBy(() -> turmas.editar(turma.getId(), professor.getId(),
				DadosTurma.validar("X", "Y", null, null, CorTurma.VERDE))).isInstanceOf(RegraNegocioException.class);
		assertThatThrownBy(() -> matriculas.solicitar(turma.getId(), bia.getId(), OrigemIngresso.LINK))
				.isInstanceOf(RegraNegocioException.class);
	}

	// ---------- Link da turma ----------

	@Test
	void linkValeSeteDiasERegenerarInvalidaOAnterior() {
		LinkTurma primeiro = links.gerar(turma.getId(), professor.getId(), null);
		assertThat(links.resolver(primeiro.getToken())).isPresent();

		LinkTurma segundo = links.gerar(turma.getId(), professor.getId(), null);
		assertThat(links.resolver(primeiro.getToken())).isEmpty();
		assertThat(links.resolver(segundo.getToken())).isPresent();

		relogio.avancar(Duration.ofDays(7).plusMinutes(1));
		assertThat(links.resolver(segundo.getToken())).isEmpty();
	}

	@Test
	void linkRevogadoELimiteDeUsos() throws Exception {
		LinkTurma link = links.gerar(turma.getId(), professor.getId(), 1);
		Usuario ana = aluno("Ana", "ana@teste.local");
		Usuario bia = aluno("Bia", "bia@teste.local");

		ingresso.solicitarPeloLink(link.getToken(), ana.getId());
		assertThatThrownBy(() -> ingresso.solicitarPeloLink(link.getToken(), bia.getId()))
				.isInstanceOf(IngressoService.LinkInvalidoException.class);

		LinkTurma novo = links.gerar(turma.getId(), professor.getId(), null);
		links.revogar(turma.getId(), professor.getId());
		mvc.perform(get("/t/" + novo.getToken())).andExpect(content().string(containsString("Link Inválido")));
	}

	@Test
	void alunoLogadoPedeMatriculaPeloLink() throws Exception {
		LinkTurma link = links.gerar(turma.getId(), professor.getId(), null);
		Usuario ana = aluno("Ana", "ana@teste.local");
		var sessao = entrar("ana@teste.local", SENHA);

		mvc.perform(get("/t/" + link.getToken()).session(sessao))
				.andExpect(content().string(containsString("Pedir Matrícula")));
		mvc.perform(post("/t/" + link.getToken() + "/solicitar").session(sessao).with(csrf()))
				.andExpect(redirectedUrl("/aluno/turmas"));

		Matricula m = repositorio.buscarEmAndamento(turma.getId(), ana.getId()).orElseThrow();
		assertThat(m.getSituacao()).isEqualTo(SituacaoMatricula.PENDENTE);
		assertThat(m.getOrigem()).isEqualTo(OrigemIngresso.LINK);
		mvc.perform(get("/aluno/turmas").session(sessao)).andExpect(content().string(containsString("Pendente")));

		// pedido repetido é barrado
		mvc.perform(post("/t/" + link.getToken() + "/solicitar").session(sessao).with(csrf()))
				.andExpect(redirectedUrl("/t/" + link.getToken()));
	}

	@Test
	void linkSemLoginParaEmailNovoEnviaConviteDeConfirmacao() throws Exception {
		LinkTurma link = links.gerar(turma.getId(), professor.getId(), null);
		mvc.perform(post("/t/" + link.getToken()).with(csrf()).param("nome", "Caio").param("email", "caio@teste.local"))
				.andExpect(redirectedUrl("/t/" + link.getToken()));

		ConviteEmitido emitido = eventos.stream(ConviteEmitido.class).reduce((a, b) -> b).orElseThrow();
		assertThat(emitido.email()).isEqualTo("caio@teste.local");
		assertThat(emitido.turma()).isEqualTo("Banco de Dados");

		// o aceite cria a conta (sem papel global) e a solicitação pendente com origem LINK
		convites.aceitar(ultimoTokenDeConvite(), "Caio Lima", SENHA, SENHA);
		Usuario caio = usuarios.findByEmail("caio@teste.local").orElseThrow();
		assertThat(caio.getPapeis()).isEmpty();
		Matricula m = repositorio.buscarEmAndamento(turma.getId(), caio.getId()).orElseThrow();
		assertThat(m.getOrigem()).isEqualTo(OrigemIngresso.LINK);
		assertThat(m.getSituacao()).isEqualTo(SituacaoMatricula.PENDENTE);
	}

	@Test
	void linkSemLoginParaEmailComContaSoAvisaUmaVezACadaDezMinutos() throws Exception {
		LinkTurma link = links.gerar(turma.getId(), professor.getId(), null);
		aluno("Ana", "ana@teste.local");
		for (int i = 0; i < 2; i++) {
			mvc.perform(post("/t/" + link.getToken()).with(csrf()).param("nome", "Ana").param("email", "ANA@teste.local"))
					.andExpect(redirectedUrl("/t/" + link.getToken()));
		}
		assertThat(eventos.stream(LinkUsadoPorQuemTemConta.class).count()).isEqualTo(1);
		assertThat(eventos.stream(ConviteEmitido.class).filter(e -> e.email().equals("ana@teste.local")).count())
				.isEqualTo(1); // só o da criação da conta no teste
	}

	// ---------- Convite individual ----------

	@Test
	void conviteParaQuemTemContaPedeConfirmacaoLogado() throws Exception {
		Usuario ana = aluno("Ana", "ana@teste.local");
		ingresso.convidar(turma.getId(), professor.getId(), "Ana", "ana@teste.local");
		String token = ultimoTokenDeConvite();

		mvc.perform(get("/convite/" + token)).andExpect(content().string(containsString("Entrar e Confirmar")));
		var sessao = entrar("ana@teste.local", SENHA);
		mvc.perform(post("/convite/" + token + "/confirmar").session(sessao).with(csrf()))
				.andExpect(redirectedUrl("/aluno/turmas"));

		Matricula m = repositorio.buscarEmAndamento(turma.getId(), ana.getId()).orElseThrow();
		assertThat(m.getOrigem()).isEqualTo(OrigemIngresso.CONVITE);
		mvc.perform(get("/convite/" + token)).andExpect(content().string(containsString("Link Inválido")));
	}

	@Test
	void conviteRecusadoParaQuemJaParticipa() {
		Usuario ana = aluno("Ana", "ana@teste.local");
		matriculaAprovada(ana);
		assertThatThrownBy(() -> ingresso.convidar(turma.getId(), professor.getId(), "Ana", "ana@teste.local"))
				.isInstanceOf(RegraNegocioException.class);
		assertThatThrownBy(() -> ingresso.convidar(turma.getId(), professor.getId(), "Eu", "prof@teste.local"))
				.isInstanceOf(RegraNegocioException.class);
	}

	// ---------- Solicitações ----------

	@Test
	void aprovarDaAcessoDeAlunoSemNovoLogin() throws Exception {
		Usuario ana = aluno("Ana", "ana@teste.local");
		Matricula m = matriculas.solicitar(turma.getId(), ana.getId(), OrigemIngresso.CONVITE);
		var sessao = entrar("ana@teste.local", SENHA);
		mvc.perform(get("/aluno/turmas/" + turma.getId()).session(sessao)).andExpect(status().isForbidden());
		mvc.perform(get("/dashboard/aluno").session(sessao)).andExpect(status().is3xxRedirection());

		matriculas.aprovar(m.getId(), professor.getId());

		mvc.perform(get("/aluno/turmas/" + turma.getId()).session(sessao))
				.andExpect(status().isOk()).andExpect(content().string(containsString("Banco de Dados")));
		mvc.perform(get("/dashboard/aluno").session(sessao))
				.andExpect(status().isOk()).andExpect(content().string(containsString("Banco de Dados")));
		MatriculaDecidida evento = eventos.stream(MatriculaDecidida.class).findFirst().orElseThrow();
		assertThat(evento.aprovada()).isTrue();
		assertThat(evento.email()).isEqualTo("ana@teste.local");
	}

	@Test
	void recusarGuardaMotivoEAvisaPorEmail() {
		Usuario ana = aluno("Ana", "ana@teste.local");
		Matricula m = matriculas.solicitar(turma.getId(), ana.getId(), OrigemIngresso.LINK);
		matriculas.recusar(m.getId(), professor.getId(), "Não é desta turma");

		Matricula recusada = repositorio.findById(m.getId()).orElseThrow();
		assertThat(recusada.getSituacao()).isEqualTo(SituacaoMatricula.RECUSADA);
		assertThat(recusada.getMotivoRecusa()).isEqualTo("Não é desta turma");
		assertThat(eventos.stream(MatriculaDecidida.class).filter(e -> !e.aprovada()).count()).isEqualTo(1);
		assertThatThrownBy(() -> matriculas.aprovar(m.getId(), professor.getId())).isInstanceOf(RegraNegocioException.class);
	}

	@Test
	void aprovarTodasPelaTelaExigeConfirmacao() throws Exception {
		Usuario ana = aluno("Ana", "ana@teste.local");
		Usuario bia = aluno("Bia", "bia@teste.local");
		matriculas.solicitar(turma.getId(), ana.getId(), OrigemIngresso.CONVITE);
		matriculas.solicitar(turma.getId(), bia.getId(), OrigemIngresso.LINK);
		var sessao = entrar("prof@teste.local", SENHA);

		mvc.perform(post("/professor/turmas/" + turma.getId() + "/aprovar-todas").session(sessao).with(csrf()));
		assertThat(matriculas.contar(turma.getId(), SituacaoMatricula.PENDENTE)).isEqualTo(2);

		mvc.perform(post("/professor/turmas/" + turma.getId() + "/aprovar-todas").session(sessao).with(csrf())
				.param("confirmo", "true")).andExpect(status().is3xxRedirection());
		assertThat(matriculas.contar(turma.getId(), SituacaoMatricula.APROVADA)).isEqualTo(2);
		assertThat(eventos.stream(MatriculaDecidida.class).count()).isEqualTo(2);
	}

	@Test
	void outroProfessorNaoAprova() {
		Usuario outro = criarUsuario("Outro", "outro@teste.local");
		Usuario ana = aluno("Ana", "ana@teste.local");
		Matricula m = matriculas.solicitar(turma.getId(), ana.getId(), OrigemIngresso.CONVITE);
		assertThatThrownBy(() -> matriculas.aprovar(m.getId(), outro.getId()))
				.isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
	}

	// ---------- Saída, desligamento e reingresso ----------

	@Test
	void saidaVoluntariaExigeJustificativaEAvisaOProfessor() throws Exception {
		Usuario ana = aluno("Ana", "ana@teste.local");
		matriculaAprovada(ana);
		var sessao = entrar("ana@teste.local", SENHA);

		mvc.perform(post("/aluno/turmas/" + turma.getId() + "/sair").session(sessao).with(csrf())
				.param("justificativa", "curta")).andExpect(redirectedUrl("/aluno/turmas/" + turma.getId()));
		assertThat(matriculas.temAcesso(turma.getId(), ana.getId())).isTrue();

		mvc.perform(post("/aluno/turmas/" + turma.getId() + "/sair").session(sessao).with(csrf())
				.param("justificativa", "Mudei de horário no trabalho")).andExpect(redirectedUrl("/aluno/turmas"));
		assertThat(matriculas.temAcesso(turma.getId(), ana.getId())).isFalse();
		SaidaVoluntaria aviso = eventos.stream(SaidaVoluntaria.class).findFirst().orElseThrow();
		assertThat(aviso.emailProfessor()).isEqualTo("prof@teste.local");
		assertThat(aviso.justificativa()).isEqualTo("Mudei de horário no trabalho");
		mvc.perform(get("/aluno/turmas/" + turma.getId()).session(sessao)).andExpect(status().isForbidden());
	}

	@Test
	void desligarTiraOAcessoEReingressoGeraRegistroNovo() {
		Usuario ana = aluno("Ana", "ana@teste.local");
		Matricula m = matriculaAprovada(ana);

		assertThatThrownBy(() -> matriculas.desligar(m.getId(), professor.getId(), MotivoSaida.SAIDA_VOLUNTARIA, null))
				.isInstanceOf(RegraNegocioException.class);
		matriculas.desligar(m.getId(), professor.getId(), MotivoSaida.TRANCAMENTO_DESISTENCIA, "Trancou o curso");

		assertThat(matriculas.temAcesso(turma.getId(), ana.getId())).isFalse();
		Matricula desligada = repositorio.findById(m.getId()).orElseThrow();
		assertThat(desligada.getSituacao()).isEqualTo(SituacaoMatricula.DESLIGADA);
		assertThat(desligada.getComentario()).isEqualTo("Trancou o curso");

		Matricula nova = matriculas.solicitar(turma.getId(), ana.getId(), OrigemIngresso.LINK);
		assertThat(nova.getId()).isNotEqualTo(m.getId());
		assertThat(matriculas.historicoDaTurma(turma.getId())).hasSize(2);
	}

	@Test
	void professorNaoSeMatriculaNaPropriaTurma() {
		assertThatThrownBy(() -> matriculas.solicitar(turma.getId(), professor.getId(), OrigemIngresso.LINK))
				.isInstanceOf(RegraNegocioException.class);
		assertThat(professor.getPapeis()).contains(Papel.PROFESSOR);
	}

	@Test
	void paginaDaTurmaDoProfessorMostraPendentesELink() throws Exception {
		Usuario ana = aluno("Ana Pendente", "ana@teste.local");
		matriculas.solicitar(turma.getId(), ana.getId(), OrigemIngresso.LINK);
		LinkTurma link = links.gerar(turma.getId(), professor.getId(), 30);
		var sessao = entrar("prof@teste.local", SENHA);
		mvc.perform(get("/professor/turmas/" + turma.getId()).session(sessao))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Ana Pendente")))
				.andExpect(content().string(containsString("/t/" + link.getToken())));
		mvc.perform(get("/professor/solicitacoes").session(sessao))
				.andExpect(content().string(containsString("Ana Pendente")));
	}
}
