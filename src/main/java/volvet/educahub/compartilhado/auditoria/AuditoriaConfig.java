package volvet.educahub.compartilhado.auditoria;

import java.time.Clock;
import java.util.Optional;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.core.context.SecurityContextHolder;

import volvet.educahub.identidade.usuario.UsuarioAutenticado;

@Configuration(proxyBeanMethods = false)
@EnableJpaAuditing(auditorAwareRef = "auditorAtual", dateTimeProviderRef = "dataHoraAuditoria")
public class AuditoriaConfig {

	/**
	 * Usuário responsável pela operação: o id de quem está logado. Ações do sistema (convite do
	 * primeiro ADMIN, aceite de convite por quem ainda não tem conta) ficam sem autor.
	 */
	@Bean
	AuditorAware<Long> auditorAtual() {
		return () -> Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
				.map(autenticacao -> autenticacao.getPrincipal())
				.filter(UsuarioAutenticado.class::isInstance)
				.map(principal -> ((UsuarioAutenticado) principal).getId());
	}

	/** Datas de auditoria vêm do mesmo Clock da aplicação. */
	@Bean
	DateTimeProvider dataHoraAuditoria(Clock clock) {
		return () -> Optional.of(clock.instant());
	}
}
