package volvet.educahub.compartilhado.email;

/** Mascara o e-mail para log (dado pessoal - LGPD): "helton@exemplo.com" vira "h****n@exemplo.com". */
public final class MascaraEmail {

	private MascaraEmail() {
	}

	public static String mascarar(String email) {
		if (email == null || email.isBlank()) {
			return "(vazio)";
		}
		int arroba = email.indexOf('@');
		if (arroba <= 0) {
			return "***";
		}
		String usuario = email.substring(0, arroba);
		String dominio = email.substring(arroba);
		if (usuario.length() <= 2) {
			return usuario.charAt(0) + "***" + dominio;
		}
		return usuario.charAt(0) + "****" + usuario.charAt(usuario.length() - 1) + dominio;
	}
}
