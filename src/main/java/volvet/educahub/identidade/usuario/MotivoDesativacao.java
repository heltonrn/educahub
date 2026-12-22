package volvet.educahub.identidade.usuario;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Por que a conta está inativa. Define quem pode reativá-la. */
@Getter
@RequiredArgsConstructor
public enum MotivoDesativacao {
	/** A própria pessoa pediu (especificação 4.3). Só volta por convite de professor (4.4). */
	VOLUNTARIA("Pela Própria Pessoa"),
	/** Decisão do ADMIN (especificação 12). Só o ADMIN reativa. */
	ADMINISTRATIVA("Pela Administração");

	private final String rotulo;
}
