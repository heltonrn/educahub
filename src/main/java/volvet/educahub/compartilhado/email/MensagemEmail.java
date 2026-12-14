package volvet.educahub.compartilhado.email;

/**
 * Um e-mail pronto para envio. Sempre leva a versão em texto e a versão HTML: clientes de e-mail
 * que não exibem HTML (ou filtros de spam) usam o texto.
 *
 * @param destinatario  endereço de quem recebe (obrigatório)
 * @param assunto       assunto (obrigatório)
 * @param conteudoTexto corpo em texto simples (obrigatório)
 * @param conteudoHtml  corpo em HTML (obrigatório)
 * @param responderPara endereço do "responder para"; nulo = resposta vai ao remetente do sistema
 */
public record MensagemEmail(String destinatario, String assunto, String conteudoTexto, String conteudoHtml,
		String responderPara) {

	/** Sem "responder para": a resposta vai ao remetente do sistema. */
	public MensagemEmail(String destinatario, String assunto, String conteudoTexto, String conteudoHtml) {
		this(destinatario, assunto, conteudoTexto, conteudoHtml, null);
	}

	public MensagemEmail {
		exigir(destinatario, "O destinatário do e-mail é obrigatório.");
		exigir(assunto, "O assunto do e-mail é obrigatório.");
		exigir(conteudoTexto, "O conteúdo em texto é obrigatório.");
		exigir(conteudoHtml, "O conteúdo HTML é obrigatório.");
	}

	private static void exigir(String valor, String mensagem) {
		if (valor == null || valor.isBlank()) {
			throw new IllegalArgumentException(mensagem);
		}
	}

	/**
	 * Sem destinatário nem conteúdo: o toString pode acabar em log e o e-mail (dado pessoal) e o
	 * corpo (códigos, links) não devem aparecer lá.
	 */
	@Override
	public String toString() {
		return "MensagemEmail[assunto=" + assunto + "]";
	}
}
