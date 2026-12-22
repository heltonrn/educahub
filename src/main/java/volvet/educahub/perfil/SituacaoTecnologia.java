package volvet.educahub.perfil;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Situação de um item do catálogo. */
@Getter
@RequiredArgsConstructor
public enum SituacaoTecnologia {

	ATIVA("Ativa"),
	SUGERIDA("Sugerida"),
	INATIVA("Inativa");

	private final String rotulo;
}
