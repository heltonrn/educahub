package volvet.educahub.forum;

/** Discussão (todos escrevem e comentam) ou comunicado (só a equipe; sem comentários). */
public enum TipoPublicacao {
	DISCUSSAO("Discussão"),
	COMUNICADO("Comunicado");

	private final String rotulo;

	TipoPublicacao(String rotulo) {
		this.rotulo = rotulo;
	}

	public String getRotulo() {
		return rotulo;
	}
}
