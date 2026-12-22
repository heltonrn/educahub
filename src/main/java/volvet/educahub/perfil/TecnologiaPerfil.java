package volvet.educahub.perfil;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Uma tecnologia que a pessoa conhece, com o nível e se topa ajudar colegas. */
@Getter
@Embeddable
@EqualsAndHashCode(of = "tecnologiaId")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TecnologiaPerfil {

	@Column(name = "tecnologia_id", nullable = false)
	private Long tecnologiaId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 15)
	private NivelHabilidade nivel;

	@Column(name = "pode_ajudar", nullable = false)
	private boolean podeAjudar;

	public TecnologiaPerfil(Long tecnologiaId, NivelHabilidade nivel, boolean podeAjudar) {
		this.tecnologiaId = tecnologiaId;
		this.nivel = nivel == null ? NivelHabilidade.BASICO : nivel;
		this.podeAjudar = podeAjudar;
	}
}
