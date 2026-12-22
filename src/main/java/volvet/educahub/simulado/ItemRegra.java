package volvet.educahub.simulado;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Item da regra de sorteio: "N questões da categoria X (e subcategorias), de dificuldade Y (ou qualquer)". */
@Getter
@Embeddable
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ItemRegra {

	@Column(name = "categoria_id", nullable = false)
	private Long categoriaId;

	@Enumerated(EnumType.STRING)
	@Column(length = 10)
	private Dificuldade dificuldade;

	@Column(nullable = false)
	private int quantidade;
}
