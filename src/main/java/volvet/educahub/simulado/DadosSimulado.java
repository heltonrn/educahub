package volvet.educahub.simulado;

import java.time.Instant;

import volvet.educahub.compartilhado.excecao.RegraNegocioException;

/** Configuração validada do simulado. */
public record DadosSimulado(String titulo, String instrucoes, ModoSimulado modo, Integer maxTentativas,
		boolean embaralharQuestoes, boolean embaralharAlternativas, Instant encerraEm, boolean usarBancoGeral) {

	static final int MAX_TITULO = 150;
	static final int MAX_INSTRUCOES = 2000;
	public static final int LIMITE_TENTATIVAS = 50;

	/** Sem banco geral no sorteio. */
	public static DadosSimulado validar(String titulo, String instrucoes, ModoSimulado modo, Integer maxTentativas,
			boolean embaralharQuestoes, boolean embaralharAlternativas, Instant encerraEm) {
		return validar(titulo, instrucoes, modo, maxTentativas, embaralharQuestoes, embaralharAlternativas, encerraEm, false);
	}

	public static DadosSimulado validar(String titulo, String instrucoes, ModoSimulado modo, Integer maxTentativas,
			boolean embaralharQuestoes, boolean embaralharAlternativas, Instant encerraEm, boolean usarBancoGeral) {
		String t = titulo == null ? "" : titulo.strip();
		if (t.isEmpty()) {
			throw new RegraNegocioException("Informe o título do simulado.");
		}
		if (t.length() > MAX_TITULO) {
			throw new RegraNegocioException("O título pode ter até " + MAX_TITULO + " caracteres.");
		}
		String i = instrucoes == null || instrucoes.isBlank() ? null : instrucoes.strip();
		if (i != null && i.length() > MAX_INSTRUCOES) {
			throw new RegraNegocioException("As instruções podem ter até " + MAX_INSTRUCOES + " caracteres.");
		}
		if (modo == null) {
			throw new RegraNegocioException("Escolha como as questões serão definidas.");
		}
		if (maxTentativas != null && (maxTentativas < 1 || maxTentativas > LIMITE_TENTATIVAS)) {
			throw new RegraNegocioException("O número de tentativas deve ficar entre 1 e " + LIMITE_TENTATIVAS + " (ou deixe em branco para ilimitadas).");
		}
		return new DadosSimulado(t, i, modo, maxTentativas, embaralharQuestoes, embaralharAlternativas, encerraEm,
				modo == ModoSimulado.REGRA && usarBancoGeral);
	}
}
