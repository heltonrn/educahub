package volvet.educahub.conteudo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;

import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.conteudo.armazenamento.ArquivoRepository;
import volvet.educahub.conteudo.armazenamento.ConfiguracaoArmazenamentoService;
import volvet.educahub.conteudo.armazenamento.FormatoArquivo;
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

/** Fase 3: tópicos, materiais, arquivos, limites e o que o aluno vê. */
class ConteudoTest extends IdentidadeTesteBase {

	static final byte[] PDF = "%PDF-1.4\n%teste\n1 0 obj<<>>endobj\ntrailer<<>>\n%%EOF".getBytes(StandardCharsets.US_ASCII);

	@Autowired
	TurmaService turmas;

	@Autowired
	MatriculaService matriculas;

	@Autowired
	ConteudoService conteudo;

	@Autowired
	ArquivoRepository arquivos;

	@Autowired
	ConfiguracaoArmazenamentoService configuracao;

	@Value("${educahub.arquivos.diretorio}")
	String diretorio;

	Usuario professor;
	Usuario aluno;
	Turma turma;
	MockHttpSession sessaoProfessor;

	@BeforeEach
	void preparar() throws Exception {
		professor = criarUsuario("Prof. Hélton", "prof@teste.local");
		turma = turmas.criar(professor.getId(), DadosTurma.validar("Banco de Dados", "BD", null, null, CorTurma.VERDE));
		aluno = criarUsuario("Ana", "ana@teste.local");
		jdbc.update("DELETE FROM usuario_papel WHERE usuario_id = ?", aluno.getId());
		Matricula m = matriculas.solicitar(turma.getId(), aluno.getId(), OrigemIngresso.CONVITE);
		matriculas.aprovar(m.getId(), professor.getId());
		sessaoProfessor = entrar("prof@teste.local", SENHA);
	}

	private String base() {
		return "/professor/turmas/" + turma.getId() + "/conteudo";
	}

	private Material enviarPdf(Topico topico, String nome, byte[] bytes, boolean publicar) throws Exception {
		mvc.perform(multipart(base() + "/topicos/" + topico.getId() + "/materiais")
				.file(new MockMultipartFile("arquivo", nome, "application/octet-stream", bytes))
				.param("tipo", "ARQUIVO").param("titulo", "Slides").param("acao", publicar ? "publicar" : "rascunho")
				.session(sessaoProfessor).with(csrf()))
				.andExpect(status().is3xxRedirection());
		return conteudo.doProfessor(turma.getId(), professor.getId()).stream()
				.flatMap(t -> t.materiais().stream()).reduce((a, b) -> b).orElse(null);
	}

	@Test
	void alunoSoVeOQueEstaPublicadoNoTopicoPublicado() throws Exception {
		mvc.perform(post(base() + "/topicos").session(sessaoProfessor).with(csrf()).param("titulo", "Aula 1 — SQL"))
				.andExpect(status().is3xxRedirection());
		Topico topico = conteudo.doProfessor(turma.getId(), professor.getId()).getFirst().topico();
		assertThat(topico.isPublicado()).isFalse();

		mvc.perform(post(base() + "/topicos/" + topico.getId() + "/materiais").session(sessaoProfessor).with(csrf())
				.param("tipo", "LINK").param("titulo", "Documentação do PostgreSQL")
				.param("url", "https://www.postgresql.org/docs/").param("acao", "publicar"));
		mvc.perform(post(base() + "/topicos/" + topico.getId() + "/materiais").session(sessaoProfessor).with(csrf())
				.param("tipo", "TEXTO").param("titulo", "Rascunho escondido").param("conteudo", "<p>oi</p>"));

		var sessaoAluno = entrar("ana@teste.local", SENHA);
		mvc.perform(get("/aluno/turmas/" + turma.getId()).session(sessaoAluno))
				.andExpect(content().string(not(containsString("Documentação do PostgreSQL"))));

		conteudo.publicarTopico(turma.getId(), topico.getId(), professor.getId(), true);
		mvc.perform(get("/aluno/turmas/" + turma.getId()).session(sessaoAluno))
				.andExpect(content().string(containsString("Aula 1 — SQL")))
				.andExpect(content().string(containsString("Documentação do PostgreSQL")))
				.andExpect(content().string(not(containsString("Rascunho escondido"))));
	}

	@Test
	void arquivoEnviadoEhBaixadoPeloProfessorEPeloAlunoSoDepoisDePublicado() throws Exception {
		Topico topico = conteudo.criarTopico(turma.getId(), professor.getId(), "Aula 1", null);
		Material material = enviarPdf(topico, "Aula 1.pdf", PDF, false);
		assertThat(material.getArquivoId()).isNotNull();

		mvc.perform(get("/materiais/" + material.getId() + "/arquivo").session(sessaoProfessor))
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Type", "application/pdf"))
				.andExpect(header().string("Content-Disposition", containsString("inline")))
				.andExpect(content().bytes(PDF));

		var sessaoAluno = entrar("ana@teste.local", SENHA);
		mvc.perform(get("/materiais/" + material.getId() + "/arquivo").session(sessaoAluno)).andExpect(status().isNotFound());

		conteudo.publicarTopico(turma.getId(), topico.getId(), professor.getId(), true);
		conteudo.publicarMaterial(turma.getId(), material.getId(), professor.getId(), true);
		mvc.perform(get("/materiais/" + material.getId() + "/arquivo").session(sessaoAluno))
				.andExpect(status().isOk()).andExpect(content().bytes(PDF));

		criarUsuario("Intruso", "intruso@teste.local");
		var sessaoIntruso = entrar("intruso@teste.local", SENHA);
		mvc.perform(get("/materiais/" + material.getId() + "/arquivo").session(sessaoIntruso)).andExpect(status().isNotFound());
	}

	@Test
	void arquivoComConteudoQueNaoBateComAExtensaoOuFormatoProibidoEhRecusado() throws Exception {
		Topico topico = conteudo.criarTopico(turma.getId(), professor.getId(), "Aula 1", null);
		mvc.perform(multipart(base() + "/topicos/" + topico.getId() + "/materiais")
				.file(new MockMultipartFile("arquivo", "falso.pdf", "application/pdf", "MZ isto não é PDF".getBytes()))
				.param("tipo", "ARQUIVO").param("titulo", "Falso").session(sessaoProfessor).with(csrf()))
				.andExpect(flash().attribute("erro", containsString("não corresponde")));
		mvc.perform(multipart(base() + "/topicos/" + topico.getId() + "/materiais")
				.file(new MockMultipartFile("arquivo", "virus.exe", "application/octet-stream", "MZ".getBytes()))
				.param("tipo", "ARQUIVO").param("titulo", "Exe").session(sessaoProfessor).with(csrf()))
				.andExpect(flash().attribute("erro", containsString("Formato não permitido")));
		mvc.perform(multipart(base() + "/topicos/" + topico.getId() + "/materiais")
				.file(new MockMultipartFile("arquivo", "doc.docx", "application/octet-stream", "PK\u0003\u0004qualquer".getBytes()))
				.param("tipo", "ARQUIVO").param("titulo", "Docx falso").session(sessaoProfessor).with(csrf()))
				.andExpect(flash().attribute("erro", containsString("não corresponde")));
		assertThat(arquivos.count()).isZero();
	}

	@Test
	void limitesDoAdminSaoRespeitadosEExcluirLiberaEspaco() throws Exception {
		configuracao.alterar(1, 1, 1, EnumSet.of(FormatoArquivo.PDF));
		Topico topico = conteudo.criarTopico(turma.getId(), professor.getId(), "Aula 1", null);

		byte[] grande = new byte[1024 * 1024 + 10];
		System.arraycopy(PDF, 0, grande, 0, PDF.length);
		mvc.perform(multipart(base() + "/topicos/" + topico.getId() + "/materiais")
				.file(new MockMultipartFile("arquivo", "grande.pdf", "application/pdf", grande))
				.param("tipo", "ARQUIVO").param("titulo", "Grande").session(sessaoProfessor).with(csrf()))
				.andExpect(flash().attribute("erro", containsString("máximo é 1 MB")));

		byte[] metade = new byte[600 * 1024];
		System.arraycopy(PDF, 0, metade, 0, PDF.length);
		Material primeiro = enviarPdf(topico, "a.pdf", metade, true);
		mvc.perform(multipart(base() + "/topicos/" + topico.getId() + "/materiais")
				.file(new MockMultipartFile("arquivo", "b.pdf", "application/pdf", metade))
				.param("tipo", "ARQUIVO").param("titulo", "B").session(sessaoProfessor).with(csrf()))
				.andExpect(flash().attribute("erro", containsString("Esta turma já usa")));

		String chave = arquivos.findById(primeiro.getArquivoId()).orElseThrow().getChave();
		assertThat(Files.exists(Path.of(diretorio).resolve(chave))).isTrue();
		mvc.perform(post(base() + "/materiais/" + primeiro.getId() + "/excluir").session(sessaoProfessor).with(csrf()));
		assertThat(arquivos.count()).isZero();
		assertThat(Files.exists(Path.of(diretorio).resolve(chave))).isFalse();

		enviarPdf(topico, "b.pdf", metade, true);
		assertThat(arquivos.count()).isEqualTo(1);
	}

	@Test
	void textoEhSanitizado() {
		Topico topico = conteudo.criarTopico(turma.getId(), professor.getId(), "Aula 1", null);
		Material m = conteudo.criarMaterial(turma.getId(), topico.getId(), professor.getId(), TipoMaterial.TEXTO,
				new DadosMaterial("Resumo", null, null,
						"<h3>Título</h3><p onclick=\"x()\">Oi <strong>forte</strong><script>alert(1)</script>"
								+ "<a href=\"javascript:alert(1)\">mau</a> <a href=\"https://exemplo.com\">bom</a></p>"
								+ "<img src=x onerror=alert(1)><iframe src=\"https://mal.com\"></iframe><p></p><p><br></p>"),
				null, true);
		String html = m.getConteudoHtml();
		assertThat(html).contains("<h3>Título</h3>", "<strong>forte</strong>", "href=\"https://exemplo.com\"",
				"rel=\"noopener noreferrer nofollow\"", "target=\"_blank\"");
		assertThat(html).doesNotContain("script", "onclick", "javascript:", "<img", "iframe", "onerror", "<p></p>", "<p><br></p>");

		assertThatThrownBy(() -> conteudo.criarMaterial(turma.getId(), topico.getId(), professor.getId(),
				TipoMaterial.TEXTO, new DadosMaterial("Vazio", null, null, "<script>x</script>"), null, false))
				.isInstanceOf(RegraNegocioException.class);
	}

	@Test
	void videoDoYoutubeEhIncorporadoSemCookiesEOutrosViramLink() {
		assertThat(VideoYoutube.idDoVideo("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=10")).contains("dQw4w9WgXcQ");
		assertThat(VideoYoutube.idDoVideo("https://youtu.be/dQw4w9WgXcQ?si=abc")).contains("dQw4w9WgXcQ");
		assertThat(VideoYoutube.idDoVideo("https://youtube.com/shorts/dQw4w9WgXcQ")).contains("dQw4w9WgXcQ");
		assertThat(VideoYoutube.idDoVideo("https://www.youtube.com/embed/dQw4w9WgXcQ")).contains("dQw4w9WgXcQ");
		assertThat(VideoYoutube.idDoVideo("https://vimeo.com/123456")).isEmpty();
		assertThat(VideoYoutube.idDoVideo("https://youtube.com.evil.com/watch?v=dQw4w9WgXcQ")).isEmpty();

		Topico topico = conteudo.criarTopico(turma.getId(), professor.getId(), "Aula 1", null);
		Material yt = conteudo.criarMaterial(turma.getId(), topico.getId(), professor.getId(), TipoMaterial.VIDEO,
				new DadosMaterial("Vídeo", null, "https://youtu.be/dQw4w9WgXcQ", null), null, true);
		assertThat(yt.getUrlIncorporada()).isEqualTo("https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ");
		Material vimeo = conteudo.criarMaterial(turma.getId(), topico.getId(), professor.getId(), TipoMaterial.VIDEO,
				new DadosMaterial("Vimeo", null, "https://vimeo.com/123456", null), null, true);
		assertThat(vimeo.getVideoId()).isNull();
		assertThatThrownBy(() -> conteudo.criarMaterial(turma.getId(), topico.getId(), professor.getId(), TipoMaterial.LINK,
				new DadosMaterial("Ruim", null, "javascript:alert(1)", null), null, true)).isInstanceOf(RegraNegocioException.class);
	}

	@Test
	void ordenarTopicosEExcluirSoTopicoVazio() {
		Topico a = conteudo.criarTopico(turma.getId(), professor.getId(), "A", null);
		Topico b = conteudo.criarTopico(turma.getId(), professor.getId(), "B", null);
		Topico c = conteudo.criarTopico(turma.getId(), professor.getId(), "C", null);
		conteudo.moverTopico(turma.getId(), c.getId(), professor.getId(), true);
		assertThat(conteudo.doProfessor(turma.getId(), professor.getId()).stream().map(t -> t.topico().getTitulo()))
				.containsExactly("A", "C", "B");
		conteudo.moverTopico(turma.getId(), a.getId(), professor.getId(), true); // já é o primeiro: nada muda
		assertThat(conteudo.doProfessor(turma.getId(), professor.getId()).getFirst().topico().getTitulo()).isEqualTo("A");

		conteudo.criarMaterial(turma.getId(), b.getId(), professor.getId(), TipoMaterial.LINK,
				new DadosMaterial("L", null, "https://exemplo.com", null), null, false);
		assertThatThrownBy(() -> conteudo.excluirTopico(turma.getId(), b.getId(), professor.getId()))
				.isInstanceOf(RegraNegocioException.class);
		conteudo.excluirTopico(turma.getId(), a.getId(), professor.getId());
		assertThat(conteudo.doProfessor(turma.getId(), professor.getId())).hasSize(2);
	}

	@Test
	void turmaEncerradaCongelaConteudoMasAlunoContinuaVendo() throws Exception {
		Topico topico = conteudo.criarTopico(turma.getId(), professor.getId(), "Aula final", null);
		conteudo.criarMaterial(turma.getId(), topico.getId(), professor.getId(), TipoMaterial.LINK,
				new DadosMaterial("Leitura final", null, "https://exemplo.com", null), null, true);
		conteudo.publicarTopico(turma.getId(), topico.getId(), professor.getId(), true);
		turmas.encerrar(turma.getId(), professor.getId(), "Banco de Dados");

		assertThatThrownBy(() -> conteudo.criarTopico(turma.getId(), professor.getId(), "Nova", null))
				.isInstanceOf(RegraNegocioException.class);
		var sessaoAluno = entrar("ana@teste.local", SENHA);
		mvc.perform(get("/aluno/turmas/" + turma.getId()).session(sessaoAluno))
				.andExpect(content().string(containsString("Leitura final")));
		mvc.perform(get(base()).session(sessaoProfessor))
				.andExpect(status().isOk()).andExpect(content().string(not(containsString("Novo tópico"))));
	}

	@Test
	void outroProfessorNaoMexeNoConteudo() throws Exception {
		Topico topico = conteudo.criarTopico(turma.getId(), professor.getId(), "Aula 1", null);
		criarUsuario("Outro", "outro@teste.local");
		var outro = entrar("outro@teste.local", SENHA);
		mvc.perform(get(base()).session(outro)).andExpect(status().isForbidden());
		mvc.perform(post(base() + "/topicos/" + topico.getId() + "/publicar").param("publicar", "true")
				.session(outro).with(csrf())).andExpect(status().isForbidden());
		assertThat(conteudo.topico(turma.getId(), topico.getId(), professor.getId()).isPublicado()).isFalse();
	}

	@Test
	void adminAjustaLimitesEQuemNaoEhAdminNaoEntra() throws Exception {
		criarUsuario("Admin", "admin@teste.local", Papel.ADMIN);
		var admin = entrar("admin@teste.local", SENHA);
		mvc.perform(get("/admin/armazenamento").session(admin)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Limite por Professor")));
		mvc.perform(post("/admin/armazenamento").session(admin).with(csrf())
				.param("maxArquivoMb", "20").param("limiteTurmaMb", "200").param("limiteProfessorMb", "2048")
				.param("formatos", "PDF", "PNG"));
		var config = configuracao.atual();
		assertThat(config.getMaxArquivoMb()).isEqualTo(20);
		assertThat(config.getFormatosPermitidos()).containsExactlyInAnyOrder(FormatoArquivo.PDF, FormatoArquivo.PNG);

		mvc.perform(post("/admin/armazenamento").session(admin).with(csrf())
				.param("maxArquivoMb", "80").param("limiteTurmaMb", "200").param("limiteProfessorMb", "2048")
				.param("formatos", "PDF"))
				.andExpect(flash().attribute("erro", containsString("entre 1 e 50 MB")));

		mvc.perform(get("/admin/armazenamento").session(sessaoProfessor)).andExpect(status().isForbidden());
	}
}
