package volvet.educahub.identidade;

import java.util.Locale;
import java.util.regex.Pattern;

/** Regras de e-mail do cadastro: sempre gravado sem espaços e em minúsculas. */
public final class Email {

	public static final int TAMANHO_MAXIMO = 320;
	private static final Pattern FORMATO = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

	private Email() {
	}

	public static String normalizar(String email) {
		return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
	}

	public static boolean valido(String emailNormalizado) {
		return emailNormalizado != null && !emailNormalizado.isEmpty()
				&& emailNormalizado.length() <= TAMANHO_MAXIMO && FORMATO.matcher(emailNormalizado).matches();
	}
}
