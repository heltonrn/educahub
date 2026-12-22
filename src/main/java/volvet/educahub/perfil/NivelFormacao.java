package volvet.educahub.perfil;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Nível de uma formação acadêmica. */
@Getter
@RequiredArgsConstructor
public enum NivelFormacao {

	MEDIO_TECNICO("Ensino médio técnico"),
	TECNICO("Técnico"),
	TECNOLOGO("Tecnólogo"),
	GRADUACAO("Graduação"),
	POS_GRADUACAO("Pós-graduação ou MBA"),
	MESTRADO("Mestrado"),
	DOUTORADO("Doutorado");

	private final String rotulo;
}
