package volvet.educahub.perfil;

import java.util.List;

/**
 * Cartão de apresentação: o resumo do perfil que professores e colegas veem ao clicar no nome.
 * Montado só com itens ativos do catálogo.
 */
public record CartaoPerfil(Long usuarioId, String nome, String iniciais, boolean professor, String titulo,
		String cidade, String sobre, List<ItemTecnologia> podeAjudar, List<ItemTecnologia> conhece,
		List<String> querAprender, List<Experiencia> experiencias, List<Formacao> formacoes,
		List<CursoLivre> certificacoes, List<CursoLivre> cursos, List<Objetivo> objetivos, String email,
		String telefone, String linkedin, String github, String portfolio) {

	public record ItemTecnologia(String nome, NivelHabilidade nivel) {

		/** Abreviação usada nos chips (Bás., Int., Av.). */
		public String getNivelCurto() {
			return switch (nivel) {
				case BASICO -> "Bás.";
				case INTERMEDIARIO -> "Int.";
				case AVANCADO -> "Av.";
			};
		}
	}

	public boolean temTrajetoria() {
		return !experiencias.isEmpty() || !formacoes.isEmpty() || !certificacoes.isEmpty() || !cursos.isEmpty()
				|| !objetivos.isEmpty();
	}

	public boolean temLinks() {
		return linkedin != null || github != null || portfolio != null;
	}

	/** Nada além de nome e e-mail: o cartão mostra um convite para completar o perfil. */
	public boolean isVazio() {
		return titulo == null && sobre == null && cidade == null && podeAjudar.isEmpty() && conhece.isEmpty()
				&& querAprender.isEmpty() && !temTrajetoria() && !temLinks() && telefone == null;
	}
}
