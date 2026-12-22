package volvet.educahub.turma;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Estados da especificação (7.6). */
@Getter
@RequiredArgsConstructor
public enum SituacaoMatricula {
	PENDENTE("Pendente"),
	APROVADA("Aprovada"),
	RECUSADA("Recusada"),
	/** Saída voluntária do aluno, ou solicitação cancelada pelo encerramento da turma. */
	CANCELADA("Cancelada"),
	DESLIGADA("Desligada"),
	/** A turma foi encerrada: o aluno mantém acesso de consulta. */
	ENCERRADA("Encerrada");

	private final String rotulo;
}
