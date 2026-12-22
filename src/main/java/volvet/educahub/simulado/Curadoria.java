package volvet.educahub.simulado;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Situação de uma questão de professor na curadoria do ADMIN. */
@Getter
@RequiredArgsConstructor
public enum Curadoria {

	NAO_REVISADA("Não Revisada", "tone-mustard"),
	PROMOVIDA("Promovida", "tone-green"),
	DESCARTADA("Descartada", "tone-plum");

	private final String rotulo;
	private final String classe;
}
