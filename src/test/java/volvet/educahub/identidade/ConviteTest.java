package volvet.educahub.identidade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.security.test.context.support.WithMockUser;

import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.convite.ConviteService;
import volvet.educahub.identidade.email.EventosIdentidade.ConviteEmitido;
import volvet.educahub.identidade.email.EventosIdentidade.PapelConcedido;
import volvet.educahub.identidade.usuario.Papel;

class ConviteTest extends IdentidadeTesteBase {

	@Test
	void conviteEnviaEmailComLinkEGuardaSoOHashDoToken() throws Exception {
		convites.convidarProfessor("Ana Souza", "Ana@Teste.local");
		String token = ultimoTokenDeConvite();

		assertThat(greenMail.waitForIncomingEmail(5000, 1)).isTrue();
		var email = greenMail.getReceivedMessages()[0];
		assertThat(email.getAllRecipients()[0].toString()).isEqualTo("ana@teste.local");
		assertThat(com.icegreen.greenmail.util.GreenMailUtil.getBody(email)).contains("/convite/" + token);

		assertThat(jdbc.queryForObject("SELECT count(*) FROM convite WHERE token_hash = ?", Integer.class, token))
				.isZero();
		assertThat(jdbc.queryForObject("SELECT token_hash FROM convite", String.class))
				.isEqualTo(TokenSeguro.hash(token));
	}

	@Test
	void aceiteCriaContaAtivaComPapelELinkNaoServeDuasVezes() throws Exception {
		convites.convidarProfessor("Ana", "ana@teste.local");
		String token = ultimoTokenDeConvite();

		mvc.perform(post("/convite/" + token).with(csrf())
				.param("nome", "Ana Souza").param("senha", SENHA).param("confirmacao", SENHA))
				.andExpect(redirectedUrl("/login"));

		var usuario = usuarios.findByEmail("ana@teste.local").orElseThrow();
		assertThat(usuario.getNome()).isEqualTo("Ana Souza");
		assertThat(usuario.isAtivo()).isTrue();
		assertThat(usuario.getPapeis()).containsExactly(Papel.PROFESSOR);

		mvc.perform(get("/convite/" + token)).andExpect(content().string(containsString("Link Inválido")));
		assertThatThrownBy(() -> convites.aceitar(token, "Outra", SENHA, SENHA))
				.isInstanceOf(ConviteService.LinkInvalidoException.class);
	}

	@Test
	void aceiteRecusaSenhaCurtaOuSemConfirmacao() throws Exception {
		convites.convidarProfessor("Ana", "ana@teste.local");
		String token = ultimoTokenDeConvite();

		mvc.perform(post("/convite/" + token).with(csrf())
				.param("nome", "Ana").param("senha", "curta").param("confirmacao", "curta"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("pelo menos 8 caracteres")));
		mvc.perform(post("/convite/" + token).with(csrf())
				.param("nome", "Ana").param("senha", SENHA).param("confirmacao", "outra-senha"))
				.andExpect(content().string(containsString("não confere")));
		assertThat(usuarios.count()).isZero();
	}

	@Test
	void conviteVenceEmSeteDias() throws Exception {
		convites.convidarProfessor("Ana", "ana@teste.local");
		String token = ultimoTokenDeConvite();

		relogio.avancar(Duration.ofDays(7).minusMinutes(1));
		assertThat(convites.buscarPendente(token)).isPresent();

		relogio.avancar(Duration.ofMinutes(2));
		assertThat(convites.buscarPendente(token)).isEmpty();
		mvc.perform(get("/convite/" + token)).andExpect(content().string(containsString("Link Inválido")));
	}

	@Test
	void reenviarInvalidaOLinkAnteriorERevogarInvalidaOAtual() {
		convites.convidarProfessor("Ana", "ana@teste.local");
		String primeiro = ultimoTokenDeConvite();
		Long id = jdbc.queryForObject("SELECT id FROM convite", Long.class);

		convites.reenviar(id);
		String segundo = ultimoTokenDeConvite();
		assertThat(convites.buscarPendente(primeiro)).isEmpty();
		assertThat(convites.buscarPendente(segundo)).isPresent();

		Long novoId = jdbc.queryForObject("SELECT id FROM convite WHERE revogado_em IS NULL", Long.class);
		convites.revogar(novoId);
		assertThat(convites.buscarPendente(segundo)).isEmpty();
	}

	@Test
	void conviteDuplicadoPendenteEhRecusado() {
		convites.convidarProfessor("Ana", "ana@teste.local");
		assertThatThrownBy(() -> convites.convidarProfessor("Ana", "ANA@teste.local"))
				.isInstanceOf(RegraNegocioException.class).hasMessageContaining("Reenviar");
	}

	@Test
	void emailComContaRecebePapelSemNovoConvite() {
		convites.garantirConviteAdminInicial("chefe@teste.local");
		var admin = convites.aceitar(ultimoTokenDeConvite(), "Chefe", SENHA, SENHA);
		assertThat(admin.getPapeis()).containsExactly(Papel.ADMIN);
		long convitesAntes = eventos.stream(ConviteEmitido.class).count();

		var resultado = convites.convidarProfessor("Chefe", "chefe@teste.local");

		assertThat(resultado).isEqualTo(ConviteService.Resultado.PAPEL_CONCEDIDO);
		assertThat(eventos.stream(ConviteEmitido.class).count()).isEqualTo(convitesAntes);
		assertThat(eventos.stream(PapelConcedido.class).count()).isEqualTo(1);
		assertThat(usuarios.findByEmail("chefe@teste.local").orElseThrow().getPapeis())
				.containsExactlyInAnyOrder(Papel.ADMIN, Papel.PROFESSOR);
		assertThatThrownBy(() -> convites.convidarProfessor("Chefe", "chefe@teste.local"))
				.isInstanceOf(RegraNegocioException.class).hasMessageContaining("já tem acesso");
	}

	@Test
	void conviteDoPrimeiroAdminEhIdempotente() {
		convites.garantirConviteAdminInicial("chefe@teste.local");
		convites.garantirConviteAdminInicial("chefe@teste.local");
		assertThat(eventos.stream(ConviteEmitido.class).count()).isEqualTo(1);

		relogio.avancar(Duration.ofDays(8));
		convites.garantirConviteAdminInicial("chefe@teste.local");
		assertThat(eventos.stream(ConviteEmitido.class).count()).isEqualTo(2);

		convites.aceitar(ultimoTokenDeConvite(), "Chefe", SENHA, SENHA);
		convites.garantirConviteAdminInicial("outro@teste.local");
		assertThat(eventos.stream(ConviteEmitido.class).count()).isEqualTo(2);
	}

	@Test
	@WithMockUser(roles = "PROFESSOR")
	void professorNaoAcessaConvites() throws Exception {
		mvc.perform(get("/admin/convites")).andExpect(status().isForbidden());
	}

	@Test
	@WithMockUser(username = "chefe@teste.local", roles = "ADMIN")
	void adminConvidaPelaTela() throws Exception {
		mvc.perform(post("/admin/convites").with(csrf()).param("nome", "Ana").param("email", "ana@teste.local"))
				.andExpect(redirectedUrl("/admin/convites"));
		mvc.perform(get("/admin/convites"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("ana@teste.local")))
				.andExpect(content().string(containsString("Pendente")));
	}

	@Test
	void paginaComTokenNaoEnviaReferer() throws Exception {
		convites.convidarProfessor("Ana", "ana@teste.local");
		mvc.perform(get("/convite/" + ultimoTokenDeConvite()))
				.andExpect(header().string("Referrer-Policy", "no-referrer"));
		mvc.perform(get("/login")).andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"));
	}
}
