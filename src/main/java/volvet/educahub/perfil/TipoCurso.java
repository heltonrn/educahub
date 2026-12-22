package volvet.educahub.perfil;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Curso livre ou certificação. */
@Getter
@RequiredArgsConstructor
public enum TipoCurso {

	CURSO("Curso livre"),
	CERTIFICACAO("Certificação");

	private final String rotulo;
}
