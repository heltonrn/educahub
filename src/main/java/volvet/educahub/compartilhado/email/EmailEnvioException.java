package volvet.educahub.compartilhado.email;

/** O servidor de e-mail recusou ou não respondeu. */
public class EmailEnvioException extends RuntimeException {

	public EmailEnvioException(String message, Throwable cause) {
		super(message, cause);
	}
}
