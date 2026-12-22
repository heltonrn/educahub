package volvet.educahub.forum;

/** Providência sobre o autor do conteúdo denunciado (além de remover ou não o conteúdo). */
public enum AcaoAutor {
	NENHUMA("Nenhuma"),
	DESLIGAR("Desligar da Turma"),
	BLOQUEAR("Bloquear na Turma");

	private final String rotulo;

	AcaoAutor(String rotulo) {
		this.rotulo = rotulo;
	}

	public String getRotulo() {
		return rotulo;
	}
}
