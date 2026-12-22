package volvet.educahub.identidade;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Tokens de uso único enviados por e-mail (convite e redefinição de senha).
 *
 * O token puro tem 32 bytes aleatórios (256 bits) e só existe no link do e-mail. O banco guarda
 * apenas o hash SHA-256: quem ler a tabela não consegue montar um link válido. Como o token já é
 * aleatório e longo, não é preciso sal nem um hash lento.
 */
public final class TokenSeguro {

	private static final SecureRandom ALEATORIO = new SecureRandom();
	private static final int BYTES = 32;

	private TokenSeguro() {
	}

	/** Novo token em Base64 URL-safe, sem padding (43 caracteres). */
	public static String gerar() {
		byte[] bytes = new byte[BYTES];
		ALEATORIO.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	/** Hash SHA-256 em hexadecimal (64 caracteres). */
	public static String hash(String token) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 indisponível", ex);
		}
	}

	/** Filtra entradas absurdas antes de ir ao banco (o token gerado sempre tem 43 caracteres). */
	public static boolean formatoValido(String token) {
		return token != null && token.length() == 43 && token.chars()
				.allMatch(c -> Character.isLetterOrDigit(c) || c == '-' || c == '_');
	}
}
