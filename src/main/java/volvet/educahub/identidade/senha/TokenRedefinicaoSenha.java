package volvet.educahub.identidade.senha;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import volvet.educahub.identidade.TokenSeguro;

/** Link de redefinição de senha: uso único, curta duração, só o hash no banco. */
@Getter
@Entity
@Table(name = "token_redefinicao_senha")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TokenRedefinicaoSenha {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "usuario_id", nullable = false, updatable = false)
	private Long usuarioId;

	@Getter(AccessLevel.NONE)
	@Column(name = "token_hash", nullable = false, length = 64, updatable = false)
	private String tokenHash;

	@Column(name = "expira_em", nullable = false, updatable = false)
	private Instant expiraEm;

	@Column(name = "usado_em")
	private Instant usadoEm;

	@Column(name = "criado_em", nullable = false, updatable = false)
	private Instant criadoEm;

	static TokenRedefinicaoSenha novo(Long usuarioId, String token, Instant agora, Instant expiraEm) {
		var registro = new TokenRedefinicaoSenha();
		registro.usuarioId = usuarioId;
		registro.tokenHash = TokenSeguro.hash(token);
		registro.criadoEm = agora;
		registro.expiraEm = expiraEm;
		return registro;
	}

	boolean valido(Instant agora) {
		return usadoEm == null && agora.isBefore(expiraEm);
	}

	void marcarUsado(Instant quando) {
		this.usadoEm = quando;
	}
}
