package volvet.educahub.compartilhado.config;

import java.net.URI;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

/**
 * Dados gerais da aplicação (prefixo educahub.aplicacao).
 *
 * url-publica: endereço pelo qual o usuário acessa o EducaHub. É a base dos links enviados por
 * e-mail (convites, recuperação de senha). Não dá para descobrir pela requisição porque muitos
 * e-mails saem fora dela.
 */
@Component
@Validated
@ConfigurationProperties(prefix = "educahub.aplicacao")
public class AplicacaoProperties {

	@NotNull
	private URI urlPublica = URI.create("http://localhost:8080");

	public URI getUrlPublica() {
		return urlPublica;
	}

	public void setUrlPublica(URI urlPublica) {
		this.urlPublica = urlPublica;
	}

	@AssertTrue(message = "A URL pública deve ser um endereço HTTP ou HTTPS absoluto.")
	public boolean isUrlPublicaValida() {
		if (urlPublica == null || urlPublica.getHost() == null) {
			return false;
		}
		return "http".equalsIgnoreCase(urlPublica.getScheme()) || "https".equalsIgnoreCase(urlPublica.getScheme());
	}
}
