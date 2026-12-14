package volvet.educahub.navegacao;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import volvet.educahub.BancoTesteConfig;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(BancoTesteConfig.class)
class SegurancaENavegacaoTest {

	@Autowired
	MockMvc mvc;

	@Test
	void anonimoEhRedirecionadoParaLogin() throws Exception {
		mvc.perform(get("/")).andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login"));
	}

	@Test
	void recursosEstaticosELoginSaoPublicos() throws Exception {
		mvc.perform(get("/css/educahub.css")).andExpect(status().isOk());
		mvc.perform(get("/js/educahub.js")).andExpect(status().isOk());
		mvc.perform(get("/img/educahub-icone.svg")).andExpect(status().isOk());
		mvc.perform(get("/login")).andExpect(status().isOk())
				.andExpect(content().string(containsString("Entrar")))
				.andExpect(content().string(containsString("name=\"email\"")))
				.andExpect(content().string(containsString("name=\"senha\"")))
				.andExpect(content().string(containsString("/img/educahub-icone.svg")));
	}

	@Test
	void loginMostraErroSoQuandoAutenticacaoFalha() throws Exception {
		mvc.perform(get("/login")).andExpect(content().string(not(containsString("alert-error"))));
		mvc.perform(get("/login").param("erro", "")).andExpect(content().string(containsString("alert alert-error show")));
		mvc.perform(get("/login").param("saiu", "")).andExpect(content().string(containsString("alert alert-success show")));
	}

	@Test
	void respostaTrazCabecalhosDeSeguranca() throws Exception {
		mvc.perform(get("/login"))
				.andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
				.andExpect(header().string("X-Content-Type-Options", "nosniff"))
				.andExpect(header().string("X-Frame-Options", "DENY"));
	}

	@Test
	@WithMockUser(username = "prof@teste.local", roles = { "PROFESSOR", "ALUNO" })
	void inicioAbreDashboardDeMaiorPrioridade() throws Exception {
		mvc.perform(get("/")).andExpect(redirectedUrl("/dashboard/professor"));
	}

	@Test
	@WithMockUser(username = "prof@teste.local", roles = { "PROFESSOR", "ALUNO" })
	void dashboardDoProfessorRenderizaComSeletor() throws Exception {
		mvc.perform(get("/dashboard/professor")).andExpect(status().isOk())
				.andExpect(content().string(containsString("Visualizando como")))
				.andExpect(content().string(containsString("Minhas Turmas")));
	}

	@Test
	@WithMockUser(username = "prof@teste.local", roles = { "PROFESSOR", "ALUNO" })
	void dashboardAbertoPelaUrlJaApareceSelecionadoNoSeletor() throws Exception {
		mvc.perform(get("/dashboard/aluno")).andExpect(status().isOk())
				.andExpect(content().string(containsString("<option value=\"ALUNO\" selected=\"selected\">Aluno")));
	}

	@Test
	@WithMockUser(username = "aluno@teste.local", roles = "ALUNO")
	void alunoNaoAcessaDashboardDoProfessor() throws Exception {
		mvc.perform(get("/dashboard/professor")).andExpect(status().isForbidden());
	}

	@Test
	@WithMockUser(username = "aluno@teste.local", roles = "ALUNO")
	void seletorRecusaPerfilQueUsuarioNaoTem() throws Exception {
		mvc.perform(post("/visualizacao").param("perfil", "ADMIN").with(csrf()))
				.andExpect(redirectedUrl("/"));
	}

	@Test
	@WithMockUser(username = "prof@teste.local", roles = { "PROFESSOR", "ALUNO" })
	void seletorTrocaParaPerfilPermitido() throws Exception {
		mvc.perform(post("/visualizacao").param("perfil", "ALUNO").with(csrf()))
				.andExpect(redirectedUrl("/dashboard/aluno"));
	}

	@Test
	@WithMockUser(username = "prof@teste.local", roles = "PROFESSOR")
	void postSemCsrfEhRecusado() throws Exception {
		mvc.perform(post("/visualizacao").param("perfil", "PROFESSOR")).andExpect(status().isForbidden());
	}
}
