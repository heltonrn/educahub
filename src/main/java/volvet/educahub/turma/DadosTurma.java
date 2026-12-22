package volvet.educahub.turma;

import volvet.educahub.compartilhado.excecao.RegraNegocioException;

/** Campos editáveis da turma, já validados e sem espaços nas pontas. */
public record DadosTurma(String nome, String disciplina, String codigo, String descricao, CorTurma cor) {

	public static DadosTurma validar(String nome, String disciplina, String codigo, String descricao, CorTurma cor) {
		String n = limpar(nome);
		String d = limpar(disciplina);
		if (n == null || n.length() > 150) {
			throw new RegraNegocioException("Informe o nome da turma (até 150 caracteres).");
		}
		if (d == null || d.length() > 150) {
			throw new RegraNegocioException("Informe a disciplina (até 150 caracteres).");
		}
		String c = limpar(codigo);
		if (c != null && c.length() > 30) {
			throw new RegraNegocioException("O código ou semestre pode ter até 30 caracteres.");
		}
		String desc = limpar(descricao);
		if (desc != null && desc.length() > 2000) {
			throw new RegraNegocioException("A descrição pode ter até 2000 caracteres.");
		}
		return new DadosTurma(n, d, c, desc, cor == null ? CorTurma.VERDE : cor);
	}

	private static String limpar(String valor) {
		if (valor == null || valor.isBlank()) {
			return null;
		}
		return valor.strip();
	}
}
