package volvet.educahub.identidade.usuario;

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

/** Uma desativação ou reativação de conta. Registro imutável. */
@Getter
@Entity
@Table(name = "historico_conta")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HistoricoConta {

	public static final String DESATIVADA = "DESATIVADA";
	public static final String REATIVADA = "REATIVADA";
	/** Motivo da reativação feita pelo aceite de um convite de professor. */
	public static final String CONVITE = "CONVITE";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "usuario_id", nullable = false, updatable = false)
	private Long usuarioId;

	@Column(nullable = false, length = 15, updatable = false)
	private String acao;

	@Column(nullable = false, length = 20, updatable = false)
	private String motivo;

	@Column(length = 500, updatable = false)
	private String justificativa;

	@Column(name = "feita_por", nullable = false, updatable = false)
	private Long feitaPor;

	@Column(name = "feita_em", nullable = false, updatable = false)
	private Instant feitaEm;

	static HistoricoConta de(Long usuarioId, String acao, String motivo, String justificativa, Long por, Instant em) {
		var h = new HistoricoConta();
		h.usuarioId = usuarioId;
		h.acao = acao;
		h.motivo = motivo;
		h.justificativa = justificativa;
		h.feitaPor = por;
		h.feitaEm = em;
		return h;
	}

	public boolean isDesativacao() {
		return DESATIVADA.equals(acao);
	}

	public String getRotuloMotivo() {
		return switch (motivo) {
			case "VOLUNTARIA" -> MotivoDesativacao.VOLUNTARIA.getRotulo();
			case "ADMINISTRATIVA" -> MotivoDesativacao.ADMINISTRATIVA.getRotulo();
			default -> "Por Convite de Professor";
		};
	}
}
