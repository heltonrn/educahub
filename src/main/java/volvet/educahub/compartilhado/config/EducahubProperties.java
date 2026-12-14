package volvet.educahub.compartilhado.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propriedades gerais (prefixo {@code educahub}). E-mail e URL pública têm classes próprias:
 * EmailProperties e AplicacaoProperties.
 */
@ConfigurationProperties(prefix = "educahub")
public record EducahubProperties(Admin admin, Dev dev) {

	/** Primeiro administrador da plataforma (usado a partir da Fase 1). */
	public record Admin(String email) {
	}

	/** Usuário provisório do perfil dev (somente Fase 0). */
	public record Dev(String usuario, String nome, String senha) {
	}
}
