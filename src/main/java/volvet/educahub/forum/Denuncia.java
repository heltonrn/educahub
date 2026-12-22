package volvet.educahub.forum;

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

/** Uma denúncia individual (o denunciante só é visível para a equipe da turma). */
@Getter
@Entity
@Table(name = "denuncia")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Denuncia {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "ocorrencia_id", nullable = false, updatable = false)
	private Long ocorrenciaId;

	@Column(name = "denunciante_id", nullable = false, updatable = false)
	private Long denuncianteId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20, updatable = false)
	private MotivoDenuncia motivo;

	@Column(length = 1000, updatable = false)
	private String descricao;

	@Column(name = "criada_em", nullable = false, updatable = false)
	private Instant criadaEm;

	static Denuncia nova(Long ocorrenciaId, Long denuncianteId, MotivoDenuncia motivo, String descricao, Instant agora) {
		var d = new Denuncia();
		d.ocorrenciaId = ocorrenciaId;
		d.denuncianteId = denuncianteId;
		d.motivo = motivo;
		d.descricao = descricao;
		d.criadaEm = agora;
		return d;
	}
}
