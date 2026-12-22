package volvet.educahub.perfil;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Situação de uma formação. */
@Getter
@RequiredArgsConstructor
public enum SituacaoFormacao {

	EM_ANDAMENTO("Em andamento"),
	CONCLUIDO("Concluído"),
	TRANCADO("Trancado");

	private final String rotulo;
}
