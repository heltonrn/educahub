package volvet.educahub.compartilhado.email;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Configuração do envio de e-mail (prefixo educahub.email). O servidor SMTP em si fica em
 * spring.mail.* (ver application.properties).
 */
@Component
@Validated
@ConfigurationProperties(prefix = "educahub.email")
public class EmailProperties {

	/** Desligado: nada é enviado e o envio retorna DESABILITADO (fica no log e no registro). */
	private boolean habilitado;

	@NotBlank
	@Email
	private String remetente = "naoresponda@volvet.com.br";

	@NotBlank
	private String nomeRemetente = "EducaHub";

	public boolean isHabilitado() {
		return habilitado;
	}

	public void setHabilitado(boolean habilitado) {
		this.habilitado = habilitado;
	}

	public String getRemetente() {
		return remetente;
	}

	public void setRemetente(String remetente) {
		this.remetente = remetente;
	}

	public String getNomeRemetente() {
		return nomeRemetente;
	}

	public void setNomeRemetente(String nomeRemetente) {
		this.nomeRemetente = nomeRemetente;
	}
}
