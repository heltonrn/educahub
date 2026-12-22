package volvet.educahub.compartilhado.excecao;

/**
 * Violação de uma regra de negócio. A mensagem é escrita para o usuário final e pode ser exibida
 * na tela como está.
 */
public class RegraNegocioException extends RuntimeException {

	public RegraNegocioException(String mensagem) {
		super(mensagem);
	}
}
