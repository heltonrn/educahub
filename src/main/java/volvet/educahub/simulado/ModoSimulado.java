package volvet.educahub.simulado;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ModoSimulado {
	MANUAL("Questões Escolhidas", "Você escolhe as questões. Todos os alunos recebem as mesmas."),
	REGRA("Sorteio por Regra", "Você define quantas questões de cada categoria e dificuldade. O sorteio é feito a cada tentativa.");

	private final String rotulo;
	private final String explicacao;
}
