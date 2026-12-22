package volvet.educahub.perfil;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Momento profissional atual. "resumo" é o texto curto do cartão e do resumo da turma. */
@Getter
@RequiredArgsConstructor
public enum SituacaoProfissional {

	ESTUDANTE("Só estudo, ainda não trabalho", "Estudante"),
	ESTAGIO_TI("Faço estágio em TI", "Estágio em TI"),
	TRABALHO_TI("Trabalho em TI", "Trabalha em TI"),
	OUTRA_AREA("Trabalho em outra área", "Trabalha em outra área"),
	TRANSICAO("Estou em transição de carreira para TI", "Em transição para TI"),
	BUSCANDO("Estou buscando oportunidade em TI", "Buscando oportunidade em TI");

	private final String rotulo;
	private final String resumo;

	/** Estágio ou trabalho em TI: só nesses casos área e nível fazem sentido. */
	public boolean atuaEmTi() {
		return this == ESTAGIO_TI || this == TRABALHO_TI;
	}
}
