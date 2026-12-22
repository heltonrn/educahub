package volvet.educahub.turma;

import java.util.List;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum MotivoSaida {
	SAIDA_VOLUNTARIA("Saída Voluntária"),
	TRANCAMENTO_DESISTENCIA("Trancamento ou Desistência"),
	MATRICULA_POR_ENGANO("Matrícula por Engano"),
	DECISAO_PROFESSOR("Decisão do Professor"),
	TURMA_ENCERRADA("Turma Encerrada"),
	/** Bloqueado na turma complementar (Fase 5). */
	BLOQUEIO("Bloqueio na Turma");

	private final String rotulo;

	/** Motivos que o professor pode escolher ao desligar um aluno (especificação 7.5). */
	public static List<MotivoSaida> deDesligamento() {
		return List.of(TRANCAMENTO_DESISTENCIA, MATRICULA_POR_ENGANO, DECISAO_PROFESSOR);
	}
}
