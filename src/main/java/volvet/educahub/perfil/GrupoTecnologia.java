package volvet.educahub.perfil;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Grupos do catálogo de tecnologias, na ordem de exibição. */
@Getter
@RequiredArgsConstructor
public enum GrupoTecnologia {

	LINGUAGENS("Linguagens"),
	FRONT_END("Front-end"),
	BACK_END("Back-end e APIs"),
	BANCO_DE_DADOS("Banco de dados"),
	TESTES("Testes e qualidade"),
	DEVOPS_CLOUD("DevOps e cloud"),
	MOBILE("Mobile"),
	ANALISE_GESTAO("Análise e gestão"),
	OUTROS("Outros");

	private final String rotulo;
}
