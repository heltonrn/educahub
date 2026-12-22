package volvet.educahub.identidade;

import java.nio.charset.StandardCharsets;

import volvet.educahub.compartilhado.excecao.RegraNegocioException;

/**
 * Política de senha (NIST SP 800-63B): pelo menos 8 caracteres e sem regras de composição.
 * O limite de 72 bytes vem do BCrypt; letras acentuadas ocupam 2 bytes.
 */
public final class PoliticaSenha {

	public static final int MINIMO = 8;
	public static final int MAXIMO_BYTES = 72;

	private PoliticaSenha() {
	}

	public static void validar(String senha, String confirmacao) {
		if (senha == null || senha.length() < MINIMO) {
			throw new RegraNegocioException("A senha deve ter pelo menos " + MINIMO + " caracteres.");
		}
		if (senha.getBytes(StandardCharsets.UTF_8).length > MAXIMO_BYTES) {
			throw new RegraNegocioException("A senha é longa demais. Use no máximo 72 caracteres sem acento.");
		}
		if (senha.isBlank()) {
			throw new RegraNegocioException("A senha não pode ser só espaços.");
		}
		if (!senha.equals(confirmacao)) {
			throw new RegraNegocioException("A confirmação não confere com a senha.");
		}
	}
}
