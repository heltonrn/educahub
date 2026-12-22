package volvet.educahub.identidade.convite;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Situação calculada (não é coluna): depende das datas de uso, revogação e validade. */
@Getter
@RequiredArgsConstructor
public enum SituacaoConvite {
	PENDENTE("Pendente"), ACEITO("Aceito"), VENCIDO("Vencido"), REVOGADO("Revogado");

	private final String rotulo;
}
