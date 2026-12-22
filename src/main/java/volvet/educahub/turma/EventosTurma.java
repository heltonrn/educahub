package volvet.educahub.turma;

/** Eventos de turma que geram e-mail (tratados depois do commit, em EmailsTurma). */
public final class EventosTurma {

	private EventosTurma() {
	}

	public record MatriculaDecidida(String email, String nome, String turma, boolean aprovada, String motivo) {
	}

	public record SaidaVoluntaria(String emailProfessor, String nomeProfessor, String nomeAluno, String turma,
			String justificativa) {
	}

	/** Alguém com conta pediu, pelo link e sem estar logado, para entrar na turma. */
	public record LinkUsadoPorQuemTemConta(String email, String nome, String turma, String token) {
		@Override
		public String toString() {
			return "LinkUsadoPorQuemTemConta[turma=" + turma + "]";
		}
	}
}
