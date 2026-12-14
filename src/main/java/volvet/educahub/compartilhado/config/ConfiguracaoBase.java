package volvet.educahub.compartilhado.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Configuração transversal: relógio único da aplicação. */
@Configuration(proxyBeanMethods = false)
public class ConfiguracaoBase {

	/** Relógio injetável: permite controlar o tempo nos testes. Sempre em UTC. */
	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}
}
