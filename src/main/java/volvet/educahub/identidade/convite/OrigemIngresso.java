package volvet.educahub.identidade.convite;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Por onde o aluno chegou à turma regular (todas as formas geram solicitação pendente). */
@Getter
@RequiredArgsConstructor
public enum OrigemIngresso {
	/** Convite individual do professor (inclui o cadastro direto feito por ele). */
	CONVITE("Convite do Professor"),
	/** Link compartilhado da turma. */
	LINK("Link da Turma");

	private final String rotulo;
}
