package volvet.educahub.simulado;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Dificuldade {
	FACIL("Fácil", "tone-green"),
	MEDIO("Médio", "tone-mustard"),
	DIFICIL("Difícil", "tone-plum");

	private final String rotulo;
	/** Classe CSS da etiqueta. */
	private final String classe;
}
