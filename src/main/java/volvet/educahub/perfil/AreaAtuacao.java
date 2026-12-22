package volvet.educahub.perfil;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Área de atuação em TI. */
@Getter
@RequiredArgsConstructor
public enum AreaAtuacao {

	BACK_END("Desenvolvimento back-end"),
	FRONT_END("Desenvolvimento front-end"),
	FULL_STACK("Desenvolvimento full stack"),
	MOBILE("Desenvolvimento mobile"),
	QA("QA e testes"),
	ANALISE("Análise de sistemas e requisitos"),
	DADOS("Dados e BI"),
	INFRA("Infraestrutura, DevOps e cloud"),
	SEGURANCA("Segurança da informação"),
	SUPORTE("Suporte e service desk"),
	UX("UX e UI design"),
	GESTAO("Gestão, produto e agilidade"),
	OUTRA("Outra");

	private final String rotulo;
}
