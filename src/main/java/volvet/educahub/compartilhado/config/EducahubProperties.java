package volvet.educahub.compartilhado.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propriedades gerais (prefixo {@code educahub}). E-mail e URL pública têm classes próprias:
 * EmailProperties e AplicacaoProperties.
 */
@ConfigurationProperties(prefix = "educahub")
public record EducahubProperties(Admin admin, Dev dev) {

	/** Primeiro administrador: recebe o convite na partida enquanto não existe nenhum ADMIN. */
	public record Admin(String email) {
	}

	/** Ferramentas de desenvolvimento (tela de teste de e-mail, link no log). Nunca em produção. */
	public record Dev(boolean ferramentas) {
	}
}
