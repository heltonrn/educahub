package volvet.educahub.compartilhado.seguranca;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

/**
 * Regras de acesso. CSRF fica ligado (padrão): o Thymeleaf injeta o token nos formulários.
 * A autorização fina (vínculo com a turma) será feita nos serviços a partir da Fase 2.
 */
@Configuration(proxyBeanMethods = false)
public class SegurancaConfig {

	private static final String CSP = String.join("; ",
			"default-src 'self'",
			"script-src 'self'",
			"style-src 'self'",
			"img-src 'self' data:",
			"font-src 'self'",
			"form-action 'self'",
			"base-uri 'self'",
			"object-src 'none'",
			"frame-ancestors 'none'");

	@Bean
	SecurityFilterChain filtroSeguranca(HttpSecurity http) throws Exception {
		http
			.authorizeHttpRequests(auth -> auth
				.requestMatchers("/css/**", "/js/**", "/img/**", "/favicon.ico", "/error", "/login").permitAll()
				.requestMatchers("/dashboard/admin/**").hasRole("ADMIN")
				.requestMatchers("/dashboard/professor/**").hasRole("PROFESSOR")
				.requestMatchers("/dashboard/assistente/**").hasRole("ASSISTENTE")
				.requestMatchers("/dashboard/aluno/**").hasRole("ALUNO")
				.anyRequest().authenticated())
			.formLogin(form -> form
				.loginPage("/login")
				.usernameParameter("email")
				.passwordParameter("senha")
				.defaultSuccessUrl("/", true)
				.failureUrl("/login?erro")
				.permitAll())
			.logout(logout -> logout
				.logoutUrl("/logout")
				.logoutSuccessUrl("/login?saiu")
				.permitAll())
			.sessionManagement(sessao -> sessao.sessionFixation(fixacao -> fixacao.changeSessionId()))
			.headers(headers -> headers
				.contentSecurityPolicy(csp -> csp.policyDirectives(CSP))
				.referrerPolicy(ref -> ref.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
				.frameOptions(frame -> frame.deny()));
		return http.build();
	}

	/** Codificador delegante: BCrypt por padrão, com prefixo {bcrypt} no hash. */
	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}
}
