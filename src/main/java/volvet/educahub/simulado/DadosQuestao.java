package volvet.educahub.simulado;

import java.util.ArrayList;
import java.util.List;

import volvet.educahub.compartilhado.excecao.RegraNegocioException;

/**
 * Dados validados de uma questão. O enunciado chega já sanitizado (HTML simples).
 * Alternativas em branco são ignoradas; "correta" é o índice na lista já sem as brancas.
 */
public record DadosQuestao(Long categoriaId, Dificuldade dificuldade, String enunciadoHtml, String justificativa,
		List<String> alternativas, int correta) {

	public static final int MIN_ALTERNATIVAS = 2;
	public static final int MAX_ALTERNATIVAS = 6;
	static final int MAX_ALTERNATIVA = 1000;
	static final int MAX_JUSTIFICATIVA = 4000;
	static final int MAX_ENUNCIADO = 20_000;

	/**
	 * @param alternativas textos na ordem do formulário (podem ter linhas em branco)
	 * @param corretaNoFormulario índice marcado no formulário (contando as linhas em branco), ou null
	 */
	public static DadosQuestao validar(Long categoriaId, Dificuldade dificuldade, String enunciadoLimpo,
			String justificativa, List<String> alternativas, Integer corretaNoFormulario) {
		if (categoriaId == null) {
			throw new RegraNegocioException("Escolha a categoria da questão.");
		}
		if (dificuldade == null) {
			throw new RegraNegocioException("Escolha a dificuldade da questão.");
		}
		String enunciado = enunciadoLimpo == null ? "" : enunciadoLimpo.strip();
		if (enunciado.replaceAll("<[^>]*>", "").isBlank()) {
			throw new RegraNegocioException("Escreva o enunciado da questão.");
		}
		if (enunciado.length() > MAX_ENUNCIADO) {
			throw new RegraNegocioException("O enunciado está grande demais.");
		}
		List<String> preenchidas = new ArrayList<>();
		int correta = -1;
		List<String> recebidas = alternativas == null ? List.of() : alternativas;
		for (int i = 0; i < recebidas.size(); i++) {
			String texto = recebidas.get(i) == null ? "" : recebidas.get(i).strip();
			if (texto.isEmpty()) {
				continue;
			}
			if (texto.length() > MAX_ALTERNATIVA) {
				throw new RegraNegocioException("Cada alternativa pode ter até " + MAX_ALTERNATIVA + " caracteres.");
			}
			if (corretaNoFormulario != null && corretaNoFormulario == i) {
				correta = preenchidas.size();
			}
			preenchidas.add(texto);
		}
		if (preenchidas.size() < MIN_ALTERNATIVAS || preenchidas.size() > MAX_ALTERNATIVAS) {
			throw new RegraNegocioException("A questão precisa ter de " + MIN_ALTERNATIVAS + " a " + MAX_ALTERNATIVAS + " alternativas preenchidas.");
		}
		if (preenchidas.stream().map(String::toLowerCase).distinct().count() < preenchidas.size()) {
			throw new RegraNegocioException("Há alternativas repetidas.");
		}
		if (correta < 0) {
			throw new RegraNegocioException("Marque qual alternativa está correta.");
		}
		String just = justificativa == null ? null : justificativa.strip();
		if (just != null && just.isEmpty()) {
			just = null;
		}
		if (just != null && just.length() > MAX_JUSTIFICATIVA) {
			throw new RegraNegocioException("A justificativa pode ter até " + MAX_JUSTIFICATIVA + " caracteres.");
		}
		return new DadosQuestao(categoriaId, dificuldade, enunciado, just, List.copyOf(preenchidas), correta);
	}
}
