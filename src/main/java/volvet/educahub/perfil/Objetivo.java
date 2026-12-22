package volvet.educahub.perfil;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Objetivos de carreira e estudo (até 3). */
@Getter
@RequiredArgsConstructor
public enum Objetivo {

	PRIMEIRO_EMPREGO("Conseguir o primeiro emprego ou estágio em TI"),
	CRESCER_CARGO("Crescer no cargo atual"),
	MUDAR_AREA_TI("Mudar de área dentro da TI"),
	MIGRAR_PARA_TI("Migrar de outra área para TI"),
	CERTIFICACAO("Tirar uma certificação"),
	CONCURSO("Passar em concurso público"),
	EMPREENDER("Empreender ou trabalhar como freelancer"),
	INTERESSE_PESSOAL("Aprender por interesse pessoal");

	private final String rotulo;
}
