package volvet.educahub.perfil;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;

import volvet.educahub.identidade.IdentidadeTesteBase;
import volvet.educahub.identidade.convite.OrigemIngresso;
import volvet.educahub.identidade.usuario.ContaService;
import volvet.educahub.identidade.usuario.Papel;
import volvet.educahub.identidade.usuario.Usuario;
import volvet.educahub.turma.CorTurma;
import volvet.educahub.turma.DadosTurma;
import volvet.educahub.turma.Matricula;
import volvet.educahub.turma.MatriculaService;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/** Perfil em abas, catálogo de tecnologias, apresentação rápida, cartão e perfil da turma. */
class PerfilTest extends IdentidadeTesteBase {

	@Autowired
	PerfilService perfis;

	@Autowired
	TecnologiaService tecnologias;

	@Autowired
	TurmaService turmas;

	@Autowired
	MatriculaService matriculas;

	@Autowired
	ContaService contas;

	Usuario professor;
	Usuario ana;
	Turma turma;

	@BeforeEach
	void preparar() {
		professor = criarUsuario("Prof. Hélton", "prof@teste.local");
		turma = turmas.criar(professor.getId(), DadosTurma.validar("Programação Web", "PW", null, null, CorTurma.VERDE));
		ana = aluno("Ana Souza", "ana@teste.local");
	}

	private Usuario aluno(String nome, String email) {
		Usuario u = criarUsuario(nome, email);
		jdbc.update("DELETE FROM usuario_papel WHERE usuario_id = ?", u.getId());
		Matricula m = matriculas.solicitar(turma.getId(), u.getId(), OrigemIngresso.CONVITE);
		matriculas.aprovar(m.getId(), professor.getId());
		return u;
	}

	private Long tec(String nome) {
		return jdbc.queryForObject("SELECT id FROM tecnologia WHERE lower(nome) = lower(?)", Long.class, nome);
	}

	// ---------- abas de Meu Perfil ----------

	@Test
	void todasAsAbasAbremEDadosPessoaisSaoValidados() throws Exception {
		MockHttpSession sessao = entrar("ana@teste.local", SENHA);
		for (String aba : List.of("pessoais", "profissional", "academico", "cartao", "seguranca")) {
			mvc.perform(get("/meu-perfil").param("aba", aba).session(sessao)).andExpect(status().isOk());
		}
		mvc.perform(get("/meu-perfil").session(sessao))
				.andExpect(content().string(containsString("Dados Pessoais")))
				.andExpect(content().string(not(containsString("Quem Pode Ver"))));

		mvc.perform(post("/meu-perfil/pessoais").session(sessao).with(csrf())
				.param("cidade", "Tubarão - SC").param("telefone", "(48) 99999-0000")
				.param("linkedin", "linkedin.com/in/ana-souza").param("github", "https://github.com/ana"))
				.andExpect(redirectedUrl("/meu-perfil?aba=pessoais")).andExpect(flash().attributeExists("sucesso"));
		Perfil p = perfis.buscar(ana.getId()).orElseThrow();
		assertThat(p.getLinkedin()).isEqualTo("https://linkedin.com/in/ana-souza");
		assertThat(p.getCidade()).isEqualTo("Tubarão - SC");

		// LinkedIn de outro domínio, link sem https e telefone com letras são recusados.
		mvc.perform(post("/meu-perfil/pessoais").session(sessao).with(csrf()).param("linkedin", "https://evil.com/in/ana"))
				.andExpect(flash().attributeExists("erro"));
		mvc.perform(post("/meu-perfil/pessoais").session(sessao).with(csrf()).param("portfolio", "http://ana.dev"))
				.andExpect(flash().attributeExists("erro"));
		mvc.perform(post("/meu-perfil/pessoais").session(sessao).with(csrf()).param("telefone", "liga pra mim"))
				.andExpect(flash().attributeExists("erro"));
		assertThat(perfis.buscar(ana.getId()).orElseThrow().getLinkedin()).isEqualTo("https://linkedin.com/in/ana-souza");
	}

	@Test
	void momentoAtualLimpaAreaENivelDeQuemNaoAtuaEmTi() {
		perfis.salvarMomentoAtual(ana.getId(), new PerfilService.MomentoAtual(SituacaoProfissional.TRABALHO_TI,
				TempoExperiencia.values()[1], "Desenvolvedora", "Acme", AreaAtuacao.BACK_END, NivelCarreira.values()[1], null));
		assertThat(perfis.buscar(ana.getId()).orElseThrow().getArea()).isEqualTo(AreaAtuacao.BACK_END);

		perfis.salvarMomentoAtual(ana.getId(), new PerfilService.MomentoAtual(SituacaoProfissional.ESTUDANTE,
				null, null, null, AreaAtuacao.BACK_END, NivelCarreira.values()[1], null));
		Perfil p = perfis.buscar(ana.getId()).orElseThrow();
		assertThat(p.getArea()).isNull();
		assertThat(p.getNivel()).isNull();
	}

	@Test
	void tecnologiasSoDoCatalogoComNivelEPossoAjudar() throws Exception {
		Long java = tec("Java");
		Long sql = tec("SQL");
		MockHttpSession sessao = entrar("ana@teste.local", SENHA);
		mvc.perform(post("/meu-perfil/tecnologias").session(sessao).with(csrf())
				.param("tecnologia", java.toString(), sql.toString(), "999999")
				.param("nivel-" + java, "AVANCADO").param("ajuda-" + java, "true"))
				.andExpect(redirectedUrl("/meu-perfil?aba=profissional"));

		Perfil p = perfis.buscar(ana.getId()).orElseThrow();
		assertThat(p.getTecnologias()).extracting(TecnologiaPerfil::getTecnologiaId).containsExactlyInAnyOrder(java, sql);
		TecnologiaPerfil tj = p.getTecnologias().stream().filter(t -> t.getTecnologiaId().equals(java)).findFirst().orElseThrow();
		assertThat(tj.getNivel()).isEqualTo(NivelHabilidade.AVANCADO);
		assertThat(tj.isPodeAjudar()).isTrue();

		mvc.perform(post("/meu-perfil/tecnologias").session(sessao).with(csrf()).param("remover", sql.toString()))
				.andExpect(flash().attribute("sucesso", "Tecnologia removida."));
		assertThat(perfis.buscar(ana.getId()).orElseThrow().getTecnologias()).hasSize(1);
	}

	@Test
	void experienciaFormacaoECursoTemDonoEValidacao() {
		perfis.salvarExperiencia(ana.getId(), null,
				new PerfilService.DadosExperiencia("Estagiária", "Acme", "2025-02", null, true, "Testes"));
		assertThatThrownBy(() -> perfis.salvarExperiencia(ana.getId(), null,
				new PerfilService.DadosExperiencia("Dev", "Acme", "2025-05", "2025-01", false, null)))
				.hasMessageContaining("fim");
		Experiencia e = perfis.experiencias(ana.getId()).getFirst();
		assertThat(e.isAtual()).isTrue();

		Usuario bia = aluno("Bia", "bia@teste.local");
		assertThatThrownBy(() -> perfis.removerExperiencia(bia.getId(), e.getId())).isInstanceOf(RuntimeException.class);
		perfis.removerExperiencia(ana.getId(), e.getId());
		assertThat(perfis.experiencias(ana.getId())).isEmpty();

		perfis.salvarFormacao(ana.getId(), null, new PerfilService.DadosFormacao(NivelFormacao.GRADUACAO,
				"Ciência da Computação", "Unisul", SituacaoFormacao.EM_ANDAMENTO, (short) 2024, null, (short) 5));
		perfis.salvarCurso(ana.getId(), null, new PerfilService.DadosCurso(TipoCurso.CERTIFICACAO,
				"Oracle Certified Associate", "Oracle", (short) 2025, null, null));
		assertThat(perfis.formacoes(ana.getId())).hasSize(1);
		assertThat(perfis.cursos(ana.getId())).hasSize(1);
		assertThat(perfis.completude(ana.getId())).isBetween(1, 100);
	}

	@Test
	void telasDeEdicaoEFiltrosRenderizam() throws Exception {
		perfis.salvarExperiencia(ana.getId(), null,
				new PerfilService.DadosExperiencia("Estagiária", "Acme", "2025-02", null, true, null));
		perfis.salvarFormacao(ana.getId(), null, new PerfilService.DadosFormacao(NivelFormacao.TECNICO,
				"Informática", null, SituacaoFormacao.CONCLUIDO, (short) 2020, (short) 2022, null));
		perfis.salvarCurso(ana.getId(), null, new PerfilService.DadosCurso(TipoCurso.CURSO, "Spring Boot", "Udemy",
				(short) 2025, (short) 40, "https://udemy.com/certificate/x"));
		MockHttpSession sessao = entrar("ana@teste.local", SENHA);
		mvc.perform(get("/meu-perfil").param("aba", "profissional")
				.param("experiencia", perfis.experiencias(ana.getId()).getFirst().getId().toString()).session(sessao))
				.andExpect(status().isOk()).andExpect(content().string(containsString("Estagiária")));
		mvc.perform(get("/meu-perfil").param("aba", "academico")
				.param("formacao", perfis.formacoes(ana.getId()).getFirst().getId().toString())
				.param("curso", perfis.cursos(ana.getId()).getFirst().getId().toString()).session(sessao))
				.andExpect(status().isOk()).andExpect(content().string(containsString("Spring Boot")));
		mvc.perform(get("/meu-perfil").param("aba", "cartao").session(sessao))
				.andExpect(status().isOk()).andExpect(content().string(containsString("Informática")));

		Usuario admin = criarUsuario("Admin", "admin@teste.local", Papel.ADMIN);
		mvc.perform(get("/admin/tecnologias").param("editar", tec("Java").toString()).session(entrar(admin.getEmail(), SENHA)))
				.andExpect(status().isOk());
		MockHttpSession prof = entrar("prof@teste.local", SENHA);
		mvc.perform(get("/professor/turmas/" + turma.getId() + "/perfil").param("sabe", tec("Java").toString())
				.param("aprender", tec("SQL").toString()).param("situacao", "ESTUDANTE").session(prof))
				.andExpect(status().isOk());
		mvc.perform(get("/professor/turmas/" + turma.getId()).session(prof)).andExpect(status().isOk())
				.andExpect(content().string(containsString("/pessoas/" + ana.getId())))
				.andExpect(content().string(containsString("Perfil da Turma")));
	}

	// ---------- catálogo e sugestões ----------

	@Test
	void sugestaoPassaPeloAdminEItemEmUsoNaoEExcluido() throws Exception {
		MockHttpSession sessao = entrar("ana@teste.local", SENHA);
		mvc.perform(post("/meu-perfil/sugerir-tecnologia").session(sessao).with(csrf())
				.param("nome", "Quarkus").param("grupo", "BACK_END").param("voltar", "profissional"))
				.andExpect(redirectedUrl("/meu-perfil?aba=profissional")).andExpect(flash().attributeExists("sucesso"));
		assertThatThrownBy(() -> tecnologias.sugerir(ana.getId(), "java", GrupoTecnologia.LINGUAGENS))
				.hasMessageContaining("já está no catálogo");

		Long quarkus = tec("Quarkus");
		// Sugerida ainda não pode ser marcada no perfil.
		perfis.salvarTecnologias(ana.getId(), List.of(quarkus), Map.of(), Set.of());
		assertThat(perfis.buscar(ana.getId()).orElseThrow().getTecnologias()).isEmpty();

		// O aluno não entra na administração do catálogo.
		mvc.perform(get("/admin/tecnologias").session(sessao)).andExpect(status().isForbidden());

		Usuario admin = criarUsuario("Admin", "admin@teste.local", Papel.ADMIN);
		MockHttpSession adm = entrar(admin.getEmail(), SENHA);
		mvc.perform(get("/admin/tecnologias").session(adm)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Quarkus")));
		mvc.perform(post("/admin/tecnologias/" + quarkus + "/aprovar").session(adm).with(csrf()))
				.andExpect(redirectedUrl("/admin/tecnologias"));

		perfis.salvarTecnologias(ana.getId(), List.of(quarkus), Map.of(), Set.of());
		assertThat(perfis.buscar(ana.getId()).orElseThrow().getTecnologias()).hasSize(1);
		mvc.perform(post("/admin/tecnologias/" + quarkus + "/excluir").session(adm).with(csrf()))
				.andExpect(flash().attributeExists("erro"));
		mvc.perform(post("/admin/tecnologias/" + quarkus + "/desativar").session(adm).with(csrf()))
				.andExpect(flash().attributeExists("sucesso"));
		// Desativada some do cartão, mas fica guardada no perfil.
		assertThat(perfis.cartao(ana.getId()).orElseThrow().conhece()).isEmpty();
		assertThat(perfis.buscar(ana.getId()).orElseThrow().getTecnologias()).hasSize(1);
	}

	// ---------- apresentação rápida ----------

	@Test
	void aceiteDeConvitePelaTelaLevaParaApresentacaoRapida() throws Exception {
		convites.convidarProfessor("Caio", "caio@teste.local");
		mvc.perform(post("/convite/" + ultimoTokenDeConvite()).with(csrf())
				.param("nome", "Caio Lima").param("senha", SENHA).param("confirmacao", SENHA))
				.andExpect(redirectedUrl("/login"));
		MockHttpSession sessao = entrar("caio@teste.local", SENHA);
		mvc.perform(get("/").session(sessao)).andExpect(redirectedUrl("/bem-vindo"));
		mvc.perform(get("/bem-vindo").session(sessao)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Pular por Agora")));

		mvc.perform(post("/bem-vindo").session(sessao).with(csrf()).param("situacao", "ESTUDANTE")
				.param("curso", "Sistemas de Informação").param("sobre", "Gosto de back-end.")
				.param("tecnologia", tec("Java").toString()))
				.andExpect(redirectedUrl("/"));
		Long caio = usuarios.findByEmail("caio@teste.local").orElseThrow().getId();
		assertThat(perfis.apresentacaoPendente(caio)).isFalse();
		assertThat(perfis.formacoes(caio)).extracting(Formacao::getCurso).containsExactly("Sistemas de Informação");
		mvc.perform(get("/").session(sessao)).andExpect(status().is3xxRedirection())
				.andExpect(result -> assertThat(result.getResponse().getRedirectedUrl()).isNotEqualTo("/bem-vindo"));
	}

	@Test
	void usuarioAntigoNaoEPerguntadoEPularEncerraAApresentacao() {
		assertThat(perfis.apresentacaoPendente(ana.getId())).isFalse();
		perfis.marcarApresentacaoPendente(ana.getId());
		assertThat(perfis.apresentacaoPendente(ana.getId())).isTrue();
		perfis.pularApresentacao(ana.getId());
		assertThat(perfis.apresentacaoPendente(ana.getId())).isFalse();
	}

	// ---------- cartão ----------

	@Test
	void qualquerLogadoVeOCartaoMasContaDesativadaNao() throws Exception {
		perfis.salvarDadosPessoais(ana.getId(), new PerfilService.DadosPessoais(null, "Curto banco de dados.",
				"Tubarão", null, "https://www.linkedin.com/in/ana", null, null));
		perfis.salvarTecnologias(ana.getId(), List.of(tec("PostgreSQL")), Map.of(tec("PostgreSQL"), NivelHabilidade.INTERMEDIARIO),
				Set.of(tec("PostgreSQL")));

		Usuario bia = aluno("Bia", "bia@teste.local");
		MockHttpSession sessao = entrar(bia.getEmail(), SENHA);
		mvc.perform(get("/pessoas/" + ana.getId() + "/cartao").session(sessao)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Ana Souza")))
				.andExpect(content().string(containsString("PostgreSQL")))
				.andExpect(content().string(containsString("Pode Ajudar com")))
				.andExpect(content().string(containsString("https://www.linkedin.com/in/ana")));
		mvc.perform(get("/pessoas/" + ana.getId()).session(sessao)).andExpect(status().isOk());
		mvc.perform(get("/pessoas/" + ana.getId() + "/cartao")).andExpect(status().is3xxRedirection());
		mvc.perform(get("/pessoas/999999/cartao").session(sessao)).andExpect(status().isNotFound());

		contas.desativarPropria(ana.getId(), SENHA, "DESATIVAR");
		mvc.perform(get("/pessoas/" + ana.getId() + "/cartao").session(sessao)).andExpect(status().isNotFound());
	}

	// ---------- perfil da turma ----------

	@Test
	void perfilDaTurmaSoParaAEquipeComFiltroECsv() throws Exception {
		Long java = tec("Java");
		perfis.salvarMomentoAtual(ana.getId(), new PerfilService.MomentoAtual(SituacaoProfissional.ESTAGIO_TI,
				null, "Estagiária", "Acme", null, null, null));
		perfis.salvarTecnologias(ana.getId(), List.of(java), Map.of(), Set.of());
		Usuario bia = aluno("Bia", "bia@teste.local");

		var resumo = perfis.resumoTurma(Map.of(ana.getId(), "Ana Souza", bia.getId(), "Bia"), java, null, null);
		assertThat(resumo.total()).isEqualTo(2);
		assertThat(resumo.alunos()).extracting(PerfilService.LinhaAluno::nome).containsExactly("Ana Souza");

		MockHttpSession aluna = entrar("ana@teste.local", SENHA);
		mvc.perform(get("/professor/turmas/" + turma.getId() + "/perfil").session(aluna)).andExpect(status().isForbidden());

		MockHttpSession prof = entrar("prof@teste.local", SENHA);
		mvc.perform(get("/professor/turmas/" + turma.getId() + "/perfil").session(prof)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Ana Souza")))
				.andExpect(content().string(containsString("Bia")));
		mvc.perform(get("/professor/turmas/" + turma.getId() + "/perfil.csv").session(prof)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Ana Souza;")));
	}
}
