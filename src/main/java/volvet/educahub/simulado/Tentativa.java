package volvet.educahub.simulado;

import java.math.BigDecimal;
import java.math.RoundingMode;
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

/** Tentativa do aluno num simulado. As questões apresentadas ficam em TentativaQuestao (cópia). */
@Getter
@Entity
@Table(name = "tentativa")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Tentativa extends EntidadeAuditavel {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "simulado_id", nullable = false, updatable = false)
	private Long simuladoId;

	@Column(name = "aluno_id", nullable = false, updatable = false)
	private Long alunoId;

	@Column(nullable = false, updatable = false)
	private int numero;

	@Column(name = "iniciada_em", nullable = false, updatable = false)
	private Instant iniciadaEm;

	@Column(name = "finalizada_em")
	private Instant finalizadaEm;

	@Column(nullable = false)
	private int total;

	private Integer acertos;

	@Column(precision = 3, scale = 1)
	private BigDecimal nota;

	static Tentativa nova(Long simuladoId, Long alunoId, int numero, int total, Instant agora) {
		var tentativa = new Tentativa();
		tentativa.simuladoId = simuladoId;
		tentativa.alunoId = alunoId;
		tentativa.numero = numero;
		tentativa.total = total;
		tentativa.iniciadaEm = agora;
		return tentativa;
	}

	public boolean isFinalizada() {
		return finalizadaEm != null;
	}

	void finalizar(int acertos, Instant agora) {
		this.acertos = acertos;
		this.nota = calcularNota(acertos, total);
		this.finalizadaEm = agora;
	}

	/** Nota de 0 a 10 com uma casa decimal (meio para cima). */
	static BigDecimal calcularNota(int acertos, int total) {
		if (total <= 0) {
			return BigDecimal.ZERO.setScale(1);
		}
		return BigDecimal.valueOf(acertos).multiply(BigDecimal.TEN).divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
	}
}
