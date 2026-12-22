package volvet.educahub.identidade.usuario;

/**
 * Papéis globais do usuário. Os papéis por turma (aluno, assistente) vêm do vínculo com a turma
 * a partir da Fase 2.
 */
public enum Papel {
	ADMIN, PROFESSOR;

	/** Autoridade do Spring Security (ex.: ROLE_ADMIN). */
	public String autoridade() {
		return "ROLE_" + name();
	}
}
