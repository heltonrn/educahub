package volvet.educahub.identidade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers;

import volvet.educahub.identidade.usuario.Papel;
import volvet.educahub.navegacao.PerfilVisualizacao;

class LoginTest extends IdentidadeTesteBase {

	@Test
	void entraComEmailEmMaiusculasERegistraAcesso() throws Exception {
		criarUsuario("Ana", "ana@teste.local");

		mvc.perform(formLogin("/login").userParameter("email").passwordParam("senha")
				.user("ANA@Teste.local").password(SENHA))
				.andExpect(redirectedUrl("/"))
				.andExpect(SecurityMockMvcResultMatchers.authenticated().withRoles("PROFESSOR"));
		assertThat(usuarios.findByEmail("ana@teste.local").orElseThrow().getUltimoAcessoEm()).isNotNull();
	}

	@Test
	void senhaErradaVoltaComMensagemGenerica() throws Exception {
		criarUsuario("Bia", "bia@teste.local");
		mvc.perform(formLogin("/login").userParameter("email").passwordParam("senha")
				.user("bia@teste.local").password("senha-errada"))
				.andExpect(redirectedUrl("/login?erro"))
				.andExpect(SecurityMockMvcResultMatchers.unauthenticated());
	}

	@Test
	void cincoFalhasBloqueiamPorQuinzeMinutos() throws Exception {
		criarUsuario("Caio", "caio@teste.local");
		for (int i = 0; i < 5; i++) {
			mvc.perform(formLogin("/login").userParameter("email").passwordParam("senha")
					.user("caio@teste.local").password("errada-" + i));
		}
		mvc.perform(formLogin("/login").userParameter("email").passwordParam("senha")
				.user("caio@teste.local").password(SENHA))
				.andExpect(redirectedUrl("/login?erro"))
				.andExpect(SecurityMockMvcResultMatchers.unauthenticated());

		relogio.avancar(Duration.ofMinutes(16));
		mvc.perform(formLogin("/login").userParameter("email").passwordParam("senha")
				.user("caio@teste.local").password(SENHA))
				.andExpect(SecurityMockMvcResultMatchers.authenticated());
	}

	@Test
	void lembrarDeMimGravaTokenPersistente() throws Exception {
		criarUsuario("Duda", "duda@teste.local");
		mvc.perform(post("/login").with(csrf()).param("email", "duda@teste.local").param("senha", SENHA)
				.param("lembrar", "on"))
				.andExpect(redirectedUrl("/"))
				.andExpect(cookie().exists("educahub-lembrar"))
				.andExpect(cookie().maxAge("educahub-lembrar", (int) Duration.ofDays(14).toSeconds()));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM persistent_logins WHERE username = ?", Integer.class,
				"duda@teste.local")).isEqualTo(1);
	}

	@Test
	void ultimoPerfilEscolhidoValeNoProximoLogin() throws Exception {
		criarUsuario("Eva", "eva@teste.local", Papel.ADMIN);

		var sessao = entrar("eva@teste.local", SENHA);
		mvc.perform(get("/").session(sessao)).andExpect(redirectedUrl("/dashboard/admin"));
		mvc.perform(post("/visualizacao").session(sessao).with(csrf()).param("perfil", "PROFESSOR"))
				.andExpect(redirectedUrl("/dashboard/professor"));
		assertThat(usuarios.findByEmail("eva@teste.local").orElseThrow().getUltimoPerfil())
				.isEqualTo(PerfilVisualizacao.PROFESSOR);

		var novaSessao = entrar("eva@teste.local", SENHA);
		mvc.perform(get("/").session(novaSessao)).andExpect(redirectedUrl("/dashboard/professor"));
	}

	@Test
	void depoisDoLoginSoVoltaParaPaginasDoEducahub() throws Exception {
		criarUsuario("Prof", "prof@teste.local");

		// Endereço de outro sistema no mesmo host: não é guardado, o login vai para o início.
		var sessao = (MockHttpSession) mvc.perform(get("/produtos-servicos")).andReturn().getRequest().getSession();
		mvc.perform(post("/login").session(sessao).with(csrf())
				.param("email", "prof@teste.local").param("senha", SENHA))
				.andExpect(redirectedUrl("/"));

		// Página do EducaHub: depois do login, volta para ela.
		var outra = (MockHttpSession) mvc.perform(get("/professor/turmas")).andReturn().getRequest().getSession();
		mvc.perform(post("/login").session(outra).with(csrf())
				.param("email", "prof@teste.local").param("senha", SENHA))
				.andExpect(redirectedUrl("http://localhost/professor/turmas?continue"));
	}
}
