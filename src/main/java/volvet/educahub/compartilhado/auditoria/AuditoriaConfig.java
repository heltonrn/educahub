package volvet.educahub.compartilhado.auditoria;

import java.time.Clock;
import java.util.Optional;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@Configuration(proxyBeanMethods = false)
@EnableJpaAuditing(auditorAwareRef = "auditorAtual", dateTimeProviderRef = "dataHoraAuditoria")
public class AuditoriaConfig {

	/**
	 * Usuário responsável pela operação.
	 * Fase 0: ainda não há usuário persistido, então devolve vazio.
	 * Fase 1: ler o id do usuário autenticado no SecurityContext.
	 */
	@Bean
	AuditorAware<Long> auditorAtual() {
		return Optional::empty;
	}

	/** Datas de auditoria vêm do mesmo Clock da aplicação. */
	@Bean
	DateTimeProvider dataHoraAuditoria(Clock clock) {
		return () -> Optional.of(clock.instant());
	}
}
