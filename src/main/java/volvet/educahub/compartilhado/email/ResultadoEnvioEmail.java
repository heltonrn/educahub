package volvet.educahub.compartilhado.email;

/** O que aconteceu com um pedido de envio que não deu erro. */
public enum ResultadoEnvioEmail {
	/** Entregue ao servidor SMTP. */
	ENVIADO,
	/** Não enviado porque o envio está desligado (educahub.email.habilitado=false). */
	DESABILITADO
}
