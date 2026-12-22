package volvet.educahub.turma;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Cor de destaque da turma, sempre dentro da paleta do EducaHub. */
@Getter
@RequiredArgsConstructor
public enum CorTurma {
	VERDE("Verde", "tone-green"),
	PETROLEO("Petróleo", "tone-petrol"),
	MOSTARDA("Mostarda", "tone-mustard"),
	AMEIXA("Ameixa", "tone-plum");

	private final String rotulo;
	/** Classe CSS do tom (ver educahub.css, "Tons reutilizáveis"). */
	private final String classe;
}
