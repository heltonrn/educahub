package volvet.educahub.perfil;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Nível na carreira. */
@Getter
@RequiredArgsConstructor
public enum NivelCarreira {

	ESTAGIO("Estágio ou trainee"),
	JUNIOR("Júnior"),
	PLENO("Pleno"),
	SENIOR("Sênior"),
	ESPECIALISTA("Especialista ou liderança");

	private final String rotulo;
}
