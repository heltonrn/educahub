package volvet.educahub.consolidacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;

import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.conteudo.ConteudoService;
import volvet.educahub.conteudo.DadosMaterial;
import volvet.educahub.conteudo.TipoMaterial;
import volvet.educahub.forum.ForumService;
import volvet.educahub.forum.TipoPublicacao;
import volvet.educahub.identidade.IdentidadeTesteBase;
import volvet.educahub.identidade.convite.OrigemIngresso;
import volvet.educahub.identidade.usuario.ContaService;
import volvet.educahub.identidade.usuario.MotivoDesativacao;
import volvet.educahub.identidade.usuario.Papel;
import volvet.educahub.identidade.usuario.Usuario;
import volvet.educahub.turma.CorTurma;
import volvet.educahub.turma.DadosTurma;
import volvet.educahub.turma.IngressoService;
import volvet.educahub.turma.Matricula;
import volvet.educahub.turma.MatriculaService;
import volvet.educahub.turma.MotivoSaida;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/** Fase 8: situação da conta, administração de usuários, materiais, desempenho e matriz de acesso. */
class ConsolidacaoTest extends IdentidadeTesteBase {

	@Autowired
	ContaService contas;

	@Autowired
	TurmaService turmas;

	@Autowired
	MatriculaService matriculas;

	@Autowired
	IngressoService ingresso;

	@Autowired
	ConteudoService conteudo;

	@Autowired
	ForumService forum;

	Usuario admin;
	Usuario professor;
	Usuario ana;
	Turma turma;

	@BeforeEach
	void preparar() {
		admin = criarUsuario("Admin", "admin@teste.local", Papel.ADMIN);
		jdbc.update("DELETE FROM usuario_papel WHERE usuario_id = ? AND papel = 'PROFESSOR'", admin.getId());
		professor = criarUsuario("Prof. Hélton", "prof@teste.local");
		turma = turmas.criar(professor.getId(), DadosTurma.validar("Banco de Dados", "BD", null, null, CorTurma.VERDE));
		ana = aluno("Ana", "ana@teste.local");
	}

	private Usuario aluno(String nome, String email) {
		Usuario u = criarUsuario(nome, email);
		jdbc.update("DELETE FROM usuario_papel WHERE usuario_id = ?", u.getId());
		Matricula m = matriculas.solicitar(turma.getId(), u.getId(), OrigemIngresso.CONVITE);
		matriculas.aprovar(m.getId(), professor.getId());
		return u;
	}

	// ---------- Desativação voluntária e reativação por convite ----------

	@Test
	void alunoDesativaAPropriaContaPerdeOAcessoEVoltaPeloConviteDoProfessor() throws Exception {
		MockHttpSession sessao = entrar("ana@teste.local", SENHA);
		mvc.perform(get("/meu-perfil").param("aba", "seguranca").session(sessao)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Desativar Minha Conta")));

		assertThatThrownBy(() -> contas.desativarPropria(ana.getId(), "errada", "DESATIVAR"))
				.hasMessageContaining("senha não confere");
		assertThatThrownBy(() -> contas.desativarPropria(ana.getId(), SENHA, "sim"))
				.hasMessageContaining("digite DESATIVAR");
		assertThatThrownBy(() -> contas.desativarPropria(professor.getId(), SENHA, "DESATIVAR"))
				.hasMessageContaining("administração");

		mvc.perform(post("/meu-perfil/desativar").session(sessao).with(csrf())
				.param("senha", SENHA).param("confirmacao", "desativar"))
				.andExpect(redirectedUrl("/login?desativada"));
		Usuario desativada = usuarios.findById(ana.getId()).orElseThrow();
		assertThat(desativada.isAtivo()).isFalse();
		assertThat(desativada.getMotivoDesativacao()).isEqualTo(MotivoDesativacao.VOLUNTARIA);

		// A sessão aberta cai na próxima requisição; o login novo não entra.
		mvc.perform(get("/aluno/turmas").session(sessao)).andExpect(redirectedUrl("/login?desativada"));
		mvc.perform(get("/login?desativada")).andExpect(content().string(containsString("Sua conta está desativada")));
		MockHttpSession novaTentativa = entrar("ana@teste.local", SENHA);
		mvc.perform(get("/aluno/turmas").session(novaTentativa)).andExpect(redirectedUrl("/login"));

		// O ADMIN não reativa a voluntária; quem traz de volta é o convite do professor.
		assertThatThrownBy(() -> contas.reativarPeloAdmin(ana.getId(), admin.getId()))
				.hasMessageContaining("convite de um professor");
		matriculas.desligar(repositorioMatricula(ana), professor.getId(), MotivoSaida.DECISAO_PROFESSOR, "Saiu da plataforma");
		ingresso.convidar(turma.getId(), professor.getId(), "Ana", "ana@teste.local");
		String token = ultimoTokenDeConvite();
		mvc.perform(get("/convite/" + token)).andExpect(content().string(containsString("Reativar Conta e Aceitar")));
		mvc.perform(post("/convite/" + token + "/reativar").with(csrf()).param("senha", "errada"))
				.andExpect(content().string(containsString("senha não confere")));
		mvc.perform(post("/convite/" + token + "/reativar").with(csrf()).param("senha", SENHA))
				.andExpect(redirectedUrl("/login"));

		assertThat(usuarios.findById(ana.getId()).orElseThrow().isAtivo()).isTrue();
		assertThat(jdbc.queryForObject("SELECT count(*) FROM matricula WHERE usuario_id = ? AND situacao = 'PENDENTE'",
				Integer.class, ana.getId())).isEqualTo(1);
		assertThat(contas.historico(ana.getId())).extracting(h -> h.getAcao() + "/" + h.getMotivo())
				.containsExactly("REATIVADA/CONVITE", "DESATIVADA/VOLUNTARIA");
	}

	private Long repositorioMatricula(Usuario u) {
		return jdbc.queryForObject("SELECT id FROM matricula WHERE usuario_id = ? AND turma_id = ? AND situacao = 'APROVADA'",
				Long.class, u.getId(), turma.getId());
	}

	// ---------- ADMIN ----------

	@Test
	void adminDesativaEReativaComJustificativaEHistorico() throws Exception {
		assertThatThrownBy(() -> contas.desativarPeloAdmin(admin.getId(), admin.getId(), "Teste de motivo"))
				.isInstanceOf(RegraNegocioException.class);
		assertThatThrownBy(() -> contas.desativarPeloAdmin(professor.getId(), admin.getId(), "curto"))
				.hasMessageContaining("10 a 500");

		MockHttpSession sessaoProf = entrar("prof@teste.local", SENHA);
		var sessaoAdmin = entrar("admin@teste.local", SENHA);
		mvc.perform(post("/admin/usuarios/" + professor.getId() + "/desativar").session(sessaoAdmin).with(csrf())
				.param("justificativa", "Professor deixou a instituição."))
				.andExpect(redirectedUrl("/admin/usuarios/" + professor.getId()));
		assertThat(usuarios.findById(professor.getId()).orElseThrow().getMotivoDesativacao())
				.isEqualTo(MotivoDesativacao.ADMINISTRATIVA);
		mvc.perform(get("/dashboard/professor").session(sessaoProf)).andExpect(redirectedUrl("/login?desativada"));

		// Conta desativada pela administração não recebe convite de turma.
		Usuario outroProf = criarUsuario("Outra", "outra@teste.local");
		Turma t2 = turmas.criar(outroProf.getId(), DadosTurma.validar("Redes", "RD", null, null, CorTurma.VERDE));
		assertThatThrownBy(() -> ingresso.convidar(t2.getId(), outroProf.getId(), "Hélton", "prof@teste.local"))
				.hasMessageContaining("desativada pela administração");

		mvc.perform(get("/admin/usuarios/" + professor.getId()).session(sessaoAdmin)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Professor deixou a instituição.")))
				.andExpect(content().string(containsString("Reativar Conta")));
		mvc.perform(post("/admin/usuarios/" + professor.getId() + "/reativar").session(sessaoAdmin).with(csrf()))
				.andExpect(redirectedUrl("/admin/usuarios/" + professor.getId()));
		assertThat(usuarios.findById(professor.getId()).orElseThrow().isAtivo()).isTrue();

		mvc.perform(get("/admin/usuarios").session(sessaoAdmin).param("grupo", "ALUNO")).andExpect(status().isOk())
				.andExpect(content().string(containsString("ana@teste.local")))
				.andExpect(content().string(not(containsString("prof@teste.local"))));
		mvc.perform(get("/admin/usuarios").session(sessaoAdmin).param("busca", "HÉLTON")).andExpect(status().isOk())
				.andExpect(content().string(containsString("prof@teste.local")));
		mvc.perform(get("/admin/emails").session(sessaoAdmin)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Registro de E-mails")));
	}

	// ---------- Materiais e desempenho ----------

	@Test
	void materiaisRecentesRespeitamRascunhoEDesempenhoMostraParticipacao() throws Exception {
		var topico = conteudo.criarTopico(turma.getId(), professor.getId(), "Unidade 1", null);
		conteudo.publicarTopico(turma.getId(), topico.getId(), professor.getId(), true);
		conteudo.criarMaterial(turma.getId(), topico.getId(), professor.getId(), TipoMaterial.LINK,
				new DadosMaterial("Artigo Publicado", null, "https://example.com", null), null, true);
		conteudo.criarMaterial(turma.getId(), topico.getId(), professor.getId(), TipoMaterial.LINK,
				new DadosMaterial("Rascunho Secreto", null, "https://example.com/r", null), null, false);
		forum.publicar(turma.getId(), ana.getId(), TipoPublicacao.DISCUSSAO, "=HYPERLINK(\"x\")", "Oi");

		var sessaoAna = entrar("ana@teste.local", SENHA);
		mvc.perform(get("/materiais").session(sessaoAna).param("como", "aluno")).andExpect(status().isOk())
				.andExpect(content().string(containsString("Artigo Publicado")))
				.andExpect(content().string(not(containsString("Rascunho Secreto"))));
		var sessaoProf = entrar("prof@teste.local", SENHA);
		mvc.perform(get("/materiais").session(sessaoProf)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Rascunho Secreto")));

		mvc.perform(get("/professor/turmas/" + turma.getId() + "/desempenho").session(sessaoProf)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Ana")));
		mvc.perform(get("/professor/turmas/" + turma.getId() + "/desempenho.csv").session(sessaoProf))
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Disposition", containsString("desempenho-banco-de-dados.csv")))
				.andExpect(content().string(containsString("Ana;ana@teste.local;Aprovada;0;;1;")));
		mvc.perform(get("/professor/turmas/" + turma.getId() + "/desempenho").session(sessaoAna))
				.andExpect(status().isForbidden());
	}

	// ---------- Matriz de acesso ----------

	@Test
	void matrizDeAcessoPorPerfil() throws Exception {
		mvc.perform(get("/actuator/health")).andExpect(status().isOk())
				.andExpect(content().string(containsString("UP")));
		for (String rota : new String[] { "/admin/usuarios", "/admin/emails", "/materiais", "/notificacoes", "/forum",
				"/professor/turmas", "/aluno/turmas", "/meu-perfil" }) {
			mvc.perform(get(rota)).andExpect(redirectedUrl("/login"));
		}
		var sessaoAna = entrar("ana@teste.local", SENHA);
		for (String rota : new String[] { "/admin/usuarios", "/admin/emails", "/admin/convites", "/admin/questoes",
				"/admin/curadoria", "/admin/categorias", "/admin/armazenamento", "/professor/turmas", "/professor/questoes",
				"/professor/simulados", "/dashboard/professor", "/dashboard/admin" }) {
			mvc.perform(get(rota).session(sessaoAna)).andExpect(status().isForbidden());
		}
		mvc.perform(post("/admin/usuarios/" + professor.getId() + "/desativar").session(sessaoAna).with(csrf())
				.param("justificativa", "Tentativa indevida aqui")).andExpect(status().isForbidden());
		var sessaoProf = entrar("prof@teste.local", SENHA);
		for (String rota : new String[] { "/admin/usuarios", "/admin/emails", "/admin/questoes", "/dashboard/admin" }) {
			mvc.perform(get(rota).session(sessaoProf)).andExpect(status().isForbidden());
		}
		// Sem CSRF, nenhum POST passa.
		mvc.perform(post("/meu-perfil/desativar").session(sessaoAna).param("senha", SENHA).param("confirmacao", "DESATIVAR"))
				.andExpect(status().isForbidden());
		assertThat(usuarios.findById(ana.getId()).orElseThrow().isAtivo()).isTrue();
	}
}
