package volvet.educahub.identidade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers;

import volvet.educahub.identidade.email.EventosIdentidade.RedefinicaoSolicitada;
import volvet.educahub.identidade.email.EventosIdentidade.SenhaAlterada;

class SenhaTest extends IdentidadeTesteBase {

	private static final String NOVA = "nova-senha-segura";

	@Test
	void esqueciRespondeIgualParaEmailComESemConta() throws Exception {
		criarUsuario("Ana", "ana@teste.local");

		mvc.perform(post("/senha/esqueci").with(csrf()).param("email", "ninguem@teste.local"))
				.andExpect(redirectedUrl("/senha/esqueci")).andExpect(flash().attribute("enviado", true));
		assertThat(eventos.stream(RedefinicaoSolicitada.class).count()).isZero();

		mvc.perform(post("/senha/esqueci").with(csrf()).param("email", "ana@teste.local"))
				.andExpect(redirectedUrl("/senha/esqueci")).andExpect(flash().attribute("enviado", true));
		assertThat(eventos.stream(RedefinicaoSolicitada.class).count()).isEqualTo(1);
	}

	@Test
	void linkRedefineSenhaUmaVezEDerrubaLembrarDeMim() throws Exception {
		criarUsuario("Ana", "ana@teste.local");
		mvc.perform(post("/login").with(csrf()).param("email", "ana@teste.local").param("senha", SENHA)
				.param("lembrar", "on"));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM persistent_logins", Integer.class)).isEqualTo(1);

		mvc.perform(post("/senha/esqueci").with(csrf()).param("email", "ana@teste.local"));
		String token = ultimoTokenDeRedefinicao();

		mvc.perform(post("/senha/redefinir/" + token).with(csrf()).param("senha", NOVA).param("confirmacao", NOVA))
				.andExpect(redirectedUrl("/login"));

		assertThat(jdbc.queryForObject("SELECT count(*) FROM persistent_logins", Integer.class)).isZero();
		assertThat(eventos.stream(SenhaAlterada.class).count()).isEqualTo(1);
		mvc.perform(formLogin("/login").userParameter("email").passwordParam("senha").user("ana@teste.local")
				.password(SENHA)).andExpect(SecurityMockMvcResultMatchers.unauthenticated());
		mvc.perform(formLogin("/login").userParameter("email").passwordParam("senha").user("ana@teste.local")
				.password(NOVA)).andExpect(SecurityMockMvcResultMatchers.authenticated());

		mvc.perform(get("/senha/redefinir/" + token)).andExpect(content().string(containsString("Link Inválido")));
	}

	@Test
	void pedidoNovoInvalidaOLinkAnteriorELinkVenceEmUmaHora() throws Exception {
		criarUsuario("Ana", "ana@teste.local");
		mvc.perform(post("/senha/esqueci").with(csrf()).param("email", "ana@teste.local"));
		String primeiro = ultimoTokenDeRedefinicao();
		mvc.perform(post("/senha/esqueci").with(csrf()).param("email", "ana@teste.local"));
		String segundo = ultimoTokenDeRedefinicao();

		mvc.perform(get("/senha/redefinir/" + primeiro)).andExpect(content().string(containsString("Link Inválido")));
		mvc.perform(get("/senha/redefinir/" + segundo)).andExpect(content().string(containsString("Senha Nova")));

		relogio.avancar(Duration.ofMinutes(61));
		mvc.perform(get("/senha/redefinir/" + segundo)).andExpect(content().string(containsString("Link Inválido")));
	}

	@Test
	void trocaDeSenhaLogadoExigeSenhaAtual() throws Exception {
		criarUsuario("Ana", "ana@teste.local");
		var sessao = entrar("ana@teste.local", SENHA);

		mvc.perform(post("/meu-perfil/senha").session(sessao).with(csrf())
				.param("senhaAtual", "errada").param("senha", NOVA).param("confirmacao", NOVA))
				.andExpect(redirectedUrl("/meu-perfil?aba=seguranca")).andExpect(flash().attribute("erro", "A senha atual não confere."));

		mvc.perform(post("/meu-perfil/senha").session(sessao).with(csrf())
				.param("senhaAtual", SENHA).param("senha", NOVA).param("confirmacao", NOVA))
				.andExpect(redirectedUrl("/meu-perfil?aba=seguranca")).andExpect(flash().attributeExists("sucesso"));

		mvc.perform(get("/meu-perfil").session(sessao)).andExpect(content().string(containsString("ana@teste.local")));
		mvc.perform(formLogin("/login").userParameter("email").passwordParam("senha").user("ana@teste.local")
				.password(NOVA)).andExpect(SecurityMockMvcResultMatchers.authenticated());
	}
}
