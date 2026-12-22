package volvet.educahub.compartilhado.seguranca;

import java.time.Duration;

import javax.sql.DataSource;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.rememberme.RememberMeAuthenticationFilter;
import org.springframework.security.web.authentication.rememberme.JdbcTokenRepositoryImpl;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.util.matcher.AndRequestMatcher;
import org.springframework.security.web.util.matcher.RequestHeaderRequestMatcher;
import org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

import volvet.educahub.identidade.usuario.ContaAtivaFilter;
import volvet.educahub.identidade.usuario.ContaService;

/**
 * Regras de acesso. CSRF fica ligado (padrão): o Thymeleaf injeta o token nos formulários.
 * A autorização fina (vínculo com a turma) será feita nos serviços a partir da Fase 2.
 */
@Configuration(proxyBeanMethods = false)
public class SegurancaConfig {

	/** Validade do "Lembrar de mim" (decisão da Fase 1). */
	static final Duration LEMBRAR_DE_MIM = Duration.ofDays(14);

	private static final String CSP = String.join("; ",
			"default-src 'self'",
			"script-src 'self'",
			"style-src 'self'",
			"img-src 'self' data:",
			"font-src 'self'",
			// Vídeos do YouTube incorporados em modo sem cookies (materiais do tipo VIDEO)
			"frame-src https://www.youtube-nocookie.com",
			"form-action 'self'",
			"base-uri 'self'",
			"object-src 'none'",
			"frame-ancestors 'none'");

	@Bean
	SecurityFilterChain filtroSeguranca(HttpSecurity http, UserDetailsService usuarios,
			PersistentTokenRepository lembrarDeMim, ContaService contas) throws Exception {
		// Páginas com token na URL: nenhum Referer sai delas, nem para o próprio site.
		RequestMatcher paginasComToken = new OrRequestMatcher(
				PathPatternRequestMatcher.withDefaults().matcher("/convite/**"),
				PathPatternRequestMatcher.withDefaults().matcher("/senha/redefinir/**"),
				PathPatternRequestMatcher.withDefaults().matcher("/t/**"));

		http
			.requestCache(cache -> cache.requestCache(paginasParaVoltar()))
			.authorizeHttpRequests(auth -> auth
				.requestMatchers("/css/**", "/js/**", "/img/**", "/favicon.ico", "/error", "/login").permitAll()
				// Health check para o monitor (sem detalhes; ver application.properties)
				.requestMatchers("/actuator/health").permitAll()
				// Passos do convite e do link que exigem estar logado (o resto dessas páginas é público)
				.requestMatchers("/convite/*/entrar", "/convite/*/confirmar", "/t/*/entrar", "/t/*/solicitar").authenticated()
				.requestMatchers("/convite/**", "/senha/esqueci", "/senha/redefinir/**", "/t/**").permitAll()
				.requestMatchers("/admin/**", "/dashboard/admin/**").hasRole("ADMIN")
				// Dentro de uma turma, a equipe (professor responsável e assistentes) é conferida nos serviços.
				.requestMatchers("/professor/turmas/nova").hasRole("PROFESSOR")
				.requestMatchers("/professor/turmas/*/**").authenticated()
				.requestMatchers("/professor/**", "/dashboard/professor/**").hasRole("PROFESSOR")
				// Assistente não é papel global: vem dos vínculos com turmas (conferido no controller).
				// Aluno não é papel global: vem das matrículas. O acesso é conferido no controller.
				.anyRequest().authenticated())
			.formLogin(form -> form
				.loginPage("/login")
				.usernameParameter("email")
				.passwordParameter("senha")
				// false: depois do login volta para a página pedida (ex.: link da turma, convite)
				.defaultSuccessUrl("/", false)
				.failureUrl("/login?erro")
				.permitAll())
			.rememberMe(lembrar -> lembrar
				.rememberMeParameter("lembrar")
				.rememberMeCookieName("educahub-lembrar")
				.tokenRepository(lembrarDeMim)
				.userDetailsService(usuarios)
				.tokenValiditySeconds((int) LEMBRAR_DE_MIM.toSeconds()))
			.logout(logout -> logout
				.logoutUrl("/logout")
				.logoutSuccessUrl("/login?saiu")
				.permitAll())
			.sessionManagement(sessao -> sessao.sessionFixation(fixacao -> fixacao.changeSessionId()))
			// Conta desativada (pela pessoa ou pelo ADMIN) sai na próxima requisição.
			.addFilterAfter(new ContaAtivaFilter(contas, "educahub-lembrar"), RememberMeAuthenticationFilter.class)
			.headers(headers -> headers
				.contentSecurityPolicy(csp -> csp.policyDirectives(CSP))
				.addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(paginasComToken,
						new ReferrerPolicyHeaderWriter(ReferrerPolicy.NO_REFERRER)))
				.addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(new NegatedRequestMatcher(paginasComToken),
						new ReferrerPolicyHeaderWriter(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)))
				.frameOptions(frame -> frame.deny()));
		return http.build();
	}

	/**
	 * Página guardada para voltar depois do login: só endereços do EducaHub, pedidos GET de
	 * navegação. Sem isso, um endereço de outro sistema no mesmo host (ex.: /produtos-servicos de
	 * outra aplicação em localhost:8080) era guardado e o login terminava em 404.
	 */
	static RequestCache paginasParaVoltar() {
		PathPatternRequestMatcher.Builder get = PathPatternRequestMatcher.withDefaults().basePath("/");
		RequestMatcher paginasDoEducahub = new OrRequestMatcher(
				get.matcher(HttpMethod.GET, "/dashboard/**"),
				get.matcher(HttpMethod.GET, "/professor/**"),
				get.matcher(HttpMethod.GET, "/aluno/**"),
				get.matcher(HttpMethod.GET, "/admin/**"),
				get.matcher(HttpMethod.GET, "/meu-perfil"),
				get.matcher(HttpMethod.GET, "/pessoas/*"),
				get.matcher(HttpMethod.GET, "/assistente/**"),
				get.matcher(HttpMethod.GET, "/turmas/**"),
				get.matcher(HttpMethod.GET, "/forum"),
				get.matcher(HttpMethod.GET, "/notificacoes"),
				get.matcher(HttpMethod.GET, "/materiais"),
				get.matcher(HttpMethod.GET, "/materiais/**"),
				get.matcher(HttpMethod.GET, "/convite/*/entrar"),
				get.matcher(HttpMethod.GET, "/t/*/entrar"));
		var cache = new HttpSessionRequestCache();
		cache.setRequestMatcher(new AndRequestMatcher(paginasDoEducahub,
				new NegatedRequestMatcher(new RequestHeaderRequestMatcher("X-Requested-With", "XMLHttpRequest"))));
		return cache;
	}

	/** Codificador delegante: BCrypt por padrão, com prefixo {bcrypt} no hash. */
	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	/** Tokens do "Lembrar de mim" na tabela persistent_logins (V5). */
	@Bean
	PersistentTokenRepository lembrarDeMim(DataSource dataSource) {
		var repositorio = new JdbcTokenRepositoryImpl();
		repositorio.setDataSource(dataSource);
		return repositorio;
	}
}
