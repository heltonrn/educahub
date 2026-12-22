package volvet.educahub.perfil;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Tempo de experiência em TI. */
@Getter
@RequiredArgsConstructor
public enum TempoExperiencia {

	NENHUMA("Nenhuma"),
	MENOS_1("Menos de 1 ano"),
	DE_1_A_3("De 1 a 3 anos"),
	DE_3_A_5("De 3 a 5 anos"),
	DE_5_A_10("De 5 a 10 anos"),
	MAIS_10("Mais de 10 anos");

	private final String rotulo;
}
