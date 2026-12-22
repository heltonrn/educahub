package volvet.educahub.forum;

public enum MotivoDenuncia {
	OFENSIVO("Conteúdo Ofensivo ou Desrespeitoso"),
	SPAM("Spam ou Propaganda"),
	FORA_DO_TEMA("Fora do Tema da Turma"),
	FRAUDE("Cola ou Fraude em Avaliação"),
	OUTRO("Outro Motivo");

	private final String rotulo;

	MotivoDenuncia(String rotulo) {
		this.rotulo = rotulo;
	}

	public String getRotulo() {
		return rotulo;
	}
}
