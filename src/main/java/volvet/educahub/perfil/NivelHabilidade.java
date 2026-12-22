package volvet.educahub.perfil;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Nível declarado em uma tecnologia. */
@Getter
@RequiredArgsConstructor
public enum NivelHabilidade {

	BASICO("Básico"),
	INTERMEDIARIO("Intermediário"),
	AVANCADO("Avançado");

	private final String rotulo;
}
