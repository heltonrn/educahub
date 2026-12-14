package volvet.educahub.compartilhado.email;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import volvet.educahub.compartilhado.auditoria.EntidadeAuditavel;

/**
 * Registro de cada tentativa de envio de e-mail (especificação, seção 11.1).
 * Não guarda o corpo: ele pode conter links de convite e de redefinição de senha.
 */
@Getter
@Entity
@Table(name = "registro_envio_email")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RegistroEnvioEmail extends EntidadeAuditavel {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 320)
	private String destinatario;

	@Column(nullable = false)
	private String assunto;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private SituacaoEnvioEmail situacao;

	@Column(nullable = false)
	private int tentativas;

	private String erro;

	@Column(name = "enviado_em")
	private Instant enviadoEm;

	private static RegistroEnvioEmail novo(String destinatario, String assunto, SituacaoEnvioEmail situacao) {
		var registro = new RegistroEnvioEmail();
		registro.destinatario = destinatario;
		registro.assunto = assunto;
		registro.situacao = situacao;
		registro.tentativas = situacao == SituacaoEnvioEmail.DESABILITADO ? 0 : 1;
		return registro;
	}

	static RegistroEnvioEmail enviado(String destinatario, String assunto, Instant quando) {
		var registro = novo(destinatario, assunto, SituacaoEnvioEmail.ENVIADO);
		registro.enviadoEm = quando;
		return registro;
	}

	static RegistroEnvioEmail desabilitado(String destinatario, String assunto) {
		return novo(destinatario, assunto, SituacaoEnvioEmail.DESABILITADO);
	}

	static RegistroEnvioEmail falha(String destinatario, String assunto, String erro) {
		var registro = novo(destinatario, assunto, SituacaoEnvioEmail.FALHA);
		registro.erro = erro;
		return registro;
	}
}
