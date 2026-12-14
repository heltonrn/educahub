package volvet.educahub.compartilhado.seguranca;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

import volvet.educahub.compartilhado.config.EducahubProperties;

/**
 * PROVISÓRIO (Fase 0): usuário em memória, somente no perfil dev, com os quatro papéis
 * para navegar no layout e testar o seletor "Visualizando como".
 * Será substituído pelo UserDetailsService baseado na tabela usuario na Fase 1.
 */
@Configuration(proxyBeanMethods = false)
@Profile("dev")
public class UsuarioDevConfig {

	@Bean
	UserDetailsService usuariosDev(EducahubProperties props, PasswordEncoder encoder) {
		var dev = props.dev();
		return new InMemoryUserDetailsManager(User.withUsername(dev.usuario())
				.password(encoder.encode(dev.senha()))
				.roles("ADMIN", "PROFESSOR", "ASSISTENTE", "ALUNO")
				.build());
	}
}
