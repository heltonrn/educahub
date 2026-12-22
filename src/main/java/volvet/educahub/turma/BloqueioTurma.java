package volvet.educahub.turma;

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

/** Bloqueio de ingresso em turma complementar (especificação 6.1). Não afeta a conta nem outras turmas. */
@Getter
@Entity
@Table(name = "bloqueio_turma")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BloqueioTurma {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "turma_id", nullable = false, updatable = false)
	private Long turmaId;

	@Column(name = "usuario_id", nullable = false, updatable = false)
	private Long usuarioId;

	@Column(length = 500, updatable = false)
	private String motivo;

	@Column(name = "criado_em", nullable = false, updatable = false)
	private Instant criadoEm;

	@Column(name = "criado_por", nullable = false, updatable = false)
	private Long criadoPor;

	@Column(name = "removido_em")
	private Instant removidoEm;

	@Column(name = "removido_por")
	private Long removidoPor;

	static BloqueioTurma novo(Long turmaId, Long usuarioId, String motivo, Long autorId, Instant agora) {
		var b = new BloqueioTurma();
		b.turmaId = turmaId;
		b.usuarioId = usuarioId;
		b.motivo = motivo;
		b.criadoPor = autorId;
		b.criadoEm = agora;
		return b;
	}

	void remover(Long autorId, Instant agora) {
		this.removidoPor = autorId;
		this.removidoEm = agora;
	}
}
