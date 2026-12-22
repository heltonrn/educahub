package volvet.educahub.turma;

/** Eventos que geram e-mail aos alunos da turma (Sim/Não por evento; especificação 11.3). */
public record PreferenciasEmail(boolean novoMaterial, boolean materialAlterado, boolean novoSimulado,
		boolean novoComunicado, boolean novaPublicacao, boolean novoComentario) {

	/** Padrão: avisa materiais, simulados e comunicados; fórum fica desligado para evitar excesso de e-mails. */
	public static PreferenciasEmail padrao() {
		return new PreferenciasEmail(true, false, true, true, false, false);
	}

	/** Os eventos, na ordem da tela. */
	public enum Evento {
		NOVO_MATERIAL("Novo Material"),
		MATERIAL_ALTERADO("Material Alterado"),
		NOVO_SIMULADO("Novo Simulado"),
		NOVO_COMUNICADO("Novo Comunicado"),
		NOVA_PUBLICACAO("Nova Discussão no Fórum"),
		NOVO_COMENTARIO("Resposta no Fórum");

		private final String rotulo;

		Evento(String rotulo) {
			this.rotulo = rotulo;
		}

		public String getRotulo() {
			return rotulo;
		}
	}

	public boolean ligado(Evento evento) {
		return switch (evento) {
			case NOVO_MATERIAL -> novoMaterial;
			case MATERIAL_ALTERADO -> materialAlterado;
			case NOVO_SIMULADO -> novoSimulado;
			case NOVO_COMUNICADO -> novoComunicado;
			case NOVA_PUBLICACAO -> novaPublicacao;
			case NOVO_COMENTARIO -> novoComentario;
		};
	}
}
