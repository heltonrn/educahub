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
import volvet.educahub.compartilhado.auditoria.EntidadeAuditavel;

/**
 * Link compartilhado da turma: vale 7 dias, pode ter limite de usos e pode ser revogado. Cada uso
 * gera uma solicitação pendente, nunca matrícula direta.
 */
@Getter
@Entity
@Table(name = "link_turma")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LinkTurma extends EntidadeAuditavel {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "turma_id", nullable = false, updatable = false)
	private Long turmaId;

	@Column(nullable = false, length = 64, updatable = false)
	private String token;

	@Column(name = "expira_em", nullable = false, updatable = false)
	private Instant expiraEm;

	@Column(name = "limite_usos", updatable = false)
	private Integer limiteUsos;

	@Column(nullable = false)
	private int usos;

	@Column(name = "revogado_em")
	private Instant revogadoEm;

	static LinkTurma novo(Long turmaId, String token, Instant expiraEm, Integer limiteUsos) {
		var link = new LinkTurma();
		link.turmaId = turmaId;
		link.token = token;
		link.expiraEm = expiraEm;
		link.limiteUsos = limiteUsos;
		return link;
	}

	public boolean valido(Instant agora) {
		return revogadoEm == null && agora.isBefore(expiraEm) && (limiteUsos == null || usos < limiteUsos);
	}

	public boolean vencido(Instant agora) {
		return !agora.isBefore(expiraEm);
	}

	public boolean esgotado() {
		return limiteUsos != null && usos >= limiteUsos;
	}

	void registrarUso() {
		this.usos++;
	}

	void revogar(Instant quando) {
		this.revogadoEm = quando;
	}
}
