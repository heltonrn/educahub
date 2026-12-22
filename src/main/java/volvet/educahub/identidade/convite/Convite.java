package volvet.educahub.identidade.convite;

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
import volvet.educahub.identidade.Email;
import volvet.educahub.identidade.TokenSeguro;

/** Convite de uso único. Só o hash do token é gravado. */
@Getter
@Entity
@Table(name = "convite")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Convite extends EntidadeAuditavel {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20, updatable = false)
	private TipoConvite tipo;

	@Column(nullable = false, length = 320, updatable = false)
	private String email;

	@Column(name = "nome_sugerido", length = 150, updatable = false)
	private String nomeSugerido;

	@Getter(AccessLevel.NONE)
	@Column(name = "token_hash", nullable = false, length = 64, updatable = false)
	private String tokenHash;

	@Column(name = "expira_em", nullable = false, updatable = false)
	private Instant expiraEm;

	@Column(name = "usado_em")
	private Instant usadoEm;

	@Column(name = "revogado_em")
	private Instant revogadoEm;

	@Column(name = "usuario_id")
	private Long usuarioId;

	/** Só para convites de aluno. */
	@Column(name = "turma_id", updatable = false)
	private Long turmaId;

	@Enumerated(EnumType.STRING)
	@Column(length = 20, updatable = false)
	private OrigemIngresso origem;

	static Convite novo(TipoConvite tipo, String email, String nomeSugerido, String token, Instant expiraEm) {
		var convite = new Convite();
		convite.tipo = tipo;
		convite.email = Email.normalizar(email);
		convite.nomeSugerido = nomeSugerido == null || nomeSugerido.isBlank() ? null : nomeSugerido.strip();
		convite.tokenHash = TokenSeguro.hash(token);
		convite.expiraEm = expiraEm;
		return convite;
	}

	static Convite deAluno(Long turmaId, OrigemIngresso origem, String email, String nomeSugerido, String token,
			Instant expiraEm) {
		var convite = novo(TipoConvite.ALUNO, email, nomeSugerido, token, expiraEm);
		convite.turmaId = turmaId;
		convite.origem = origem;
		return convite;
	}

	public SituacaoConvite situacao(Instant agora) {
		if (usadoEm != null) {
			return SituacaoConvite.ACEITO;
		}
		if (revogadoEm != null) {
			return SituacaoConvite.REVOGADO;
		}
		return agora.isBefore(expiraEm) ? SituacaoConvite.PENDENTE : SituacaoConvite.VENCIDO;
	}

	/** Em aberto: ainda não usado nem revogado (pode estar vencido). */
	public boolean emAberto() {
		return usadoEm == null && revogadoEm == null;
	}

	void revogar(Instant quando) {
		this.revogadoEm = quando;
	}

	void marcarUsado(Long usuarioId, Instant quando) {
		this.usuarioId = usuarioId;
		this.usadoEm = quando;
	}
}
