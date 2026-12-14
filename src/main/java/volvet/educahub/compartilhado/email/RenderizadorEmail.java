package volvet.educahub.compartilhado.email;

import java.time.Clock;
import java.time.Year;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

import volvet.educahub.compartilhado.config.AplicacaoProperties;

/**
 * Gera o HTML de um e-mail a partir de um template em templates/email/, sempre em pt-BR e com as
 * variáveis comuns do layout:
 *
 * - urlPublica: endereço do EducaHub (links e rodapé)
 * - ano: ano atual (rodapé)
 *
 * Os templates usam o fragmento email/layout :: layout(titulo, conteudo).
 */
@Component
public class RenderizadorEmail {

	static final Locale PT_BR = Locale.of("pt", "BR");

	private final ITemplateEngine templateEngine;
	private final AplicacaoProperties aplicacaoProperties;
	private final Clock clock;

	public RenderizadorEmail(ITemplateEngine templateEngine, AplicacaoProperties aplicacaoProperties, Clock clock) {
		this.templateEngine = templateEngine;
		this.aplicacaoProperties = aplicacaoProperties;
		this.clock = clock;
	}

	/**
	 * @param template  nome do template, ex.: "email/teste"
	 * @param variaveis variáveis específicas do e-mail
	 */
	public String html(String template, Map<String, Object> variaveis) {
		Context context = new Context(PT_BR);
		context.setVariable("urlPublica", aplicacaoProperties.getUrlPublica().toString());
		context.setVariable("ano", Year.now(clock).getValue());
		if (variaveis != null) {
			variaveis.forEach(context::setVariable);
		}
		return templateEngine.process(template, context);
	}
}
