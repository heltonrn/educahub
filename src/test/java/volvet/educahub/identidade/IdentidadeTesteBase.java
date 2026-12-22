package volvet.educahub.identidade;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;

import volvet.educahub.BancoTesteConfig;
import volvet.educahub.RelogioTeste;
import volvet.educahub.RelogioTesteConfig;
import volvet.educahub.identidade.convite.ConviteService;
import volvet.educahub.identidade.email.EventosIdentidade.ConviteEmitido;
import volvet.educahub.identidade.email.EventosIdentidade.RedefinicaoSolicitada;
import volvet.educahub.identidade.usuario.Papel;
import volvet.educahub.identidade.usuario.Usuario;
import volvet.educahub.identidade.usuario.UsuarioRepository;

/** Base dos testes de identidade: banco limpo, relógio controlável, SMTP em memória. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@RecordApplicationEvents
@Import({ BancoTesteConfig.class, RelogioTesteConfig.class })
public abstract class IdentidadeTesteBase {

	protected static final String SENHA = "senha-de-teste-1";

	@RegisterExtension
	protected static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP);

	@Autowired
	protected MockMvc mvc;

	@Autowired
	protected ApplicationEvents eventos;

	@Autowired
	protected RelogioTeste relogio;

	@Autowired
	protected ConviteService convites;

	@Autowired
	protected UsuarioRepository usuarios;

	@Autowired
	protected JdbcTemplate jdbc;

	@BeforeEach
	void prepararBase() {
		relogio.reiniciar();
		guardarCatalogoOriginal();
		jdbc.execute("TRUNCATE perfil_objetivo, perfil_interesse, perfil_tecnologia, perfil, experiencia_profissional, "
				+ "formacao_academica, curso_livre, tecnologia, historico_conta, notificacao, analise_ocorrencia, denuncia, ocorrencia, versao_conteudo, comentario, publicacao, tentativa_alternativa, tentativa_questao, tentativa, simulado_regra, simulado_questao, simulado, "
				+ "questao_alternativa, questao, categoria, bloqueio_turma, turma_assistente, material, arquivo, topico, matricula, link_turma, persistent_logins, token_redefinicao_senha, convite, turma, registro_envio_email, "
				+ "usuario_papel, usuario RESTART IDENTITY CASCADE");
		// O CASCADE também esvazia configuracao_armazenamento (FK de auditoria): volta o padrão da V8.
		jdbc.execute("TRUNCATE configuracao_armazenamento");
		jdbc.execute("INSERT INTO configuracao_armazenamento (id, max_arquivo_mb, limite_turma_mb, limite_professor_mb, "
				+ "formatos, criado_em, alterado_em) VALUES (1, 10, 100, 1024, 'PDF,DOCX,XLSX,PPTX,JPG,PNG,WEBP', now(), now())");
		restaurarCatalogo();
	}

	/** Catálogo semeado pela V14, guardado na primeira execução (o CASCADE de usuario também esvazia tecnologia). */
	private static java.util.List<Object[]> catalogoOriginal;

	private void guardarCatalogoOriginal() {
		if (catalogoOriginal == null) {
			catalogoOriginal = jdbc.query("SELECT id, nome, grupo FROM tecnologia WHERE sugerida_por IS NULL "
					+ "AND criado_por IS NULL ORDER BY id", (rs, i) -> new Object[] { rs.getLong(1), rs.getString(2), rs.getString(3) });
		}
	}

	private void restaurarCatalogo() {
		jdbc.batchUpdate("INSERT INTO tecnologia (id, nome, grupo, situacao, criado_em, alterado_em) "
				+ "OVERRIDING SYSTEM VALUE VALUES (?, ?, ?, 'ATIVA', now(), now())", catalogoOriginal);
		jdbc.execute("SELECT setval(pg_get_serial_sequence('tecnologia', 'id'), (SELECT max(id) FROM tecnologia))");
	}

	/** Token puro do último convite emitido (só existe no evento, nunca no banco). */
	protected String ultimoTokenDeConvite() {
		return eventos.stream(ConviteEmitido.class).reduce((a, b) -> b).orElseThrow().token();
	}

	protected String ultimoTokenDeRedefinicao() {
		return eventos.stream(RedefinicaoSolicitada.class).reduce((a, b) -> b).orElseThrow().token();
	}

	/** Cria um usuário pelo fluxo real: convite de professor + aceite (+ papéis extras). */
	protected Usuario criarUsuario(String nome, String email, Papel... extras) {
		convites.convidarProfessor(nome, email);
		Usuario usuario = convites.aceitar(ultimoTokenDeConvite(), nome, SENHA, SENHA);
		for (Papel papel : extras) {
			jdbc.update("INSERT INTO usuario_papel (usuario_id, papel) VALUES (?, ?) ON CONFLICT DO NOTHING",
					usuario.getId(), papel.name());
		}
		return usuario;
	}

	protected MockHttpSession entrar(String email, String senha) throws Exception {
		return (MockHttpSession) mvc.perform(formLogin("/login").userParameter("email").passwordParam("senha")
				.user(email).password(senha)).andReturn().getRequest().getSession(false);
	}
}
