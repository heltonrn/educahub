package volvet.educahub.turma;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Tipos de turma (especificação 6.1). */
@Getter
@RequiredArgsConstructor
public enum TipoTurma {
	/** Disciplina curricular: todo ingresso passa por aprovação. */
	REGULAR("Turma Regular"),
	/** Reforço ou aprofundamento: quem tem conta entra na hora, sai quando quiser e pode ser bloqueado. */
	COMPLEMENTAR("Turma Complementar");

	private final String rotulo;
}
