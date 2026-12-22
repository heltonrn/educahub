package volvet.educahub.conteudo;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

/**
 * Limpa o HTML do editor de texto. Só passam formatação simples e links http/https/mailto; todo o
 * resto (scripts, estilos, eventos, iframes, imagens) é descartado. Links abrem em outra aba, sem
 * passar a página de origem.
 */
@Component
public class SanitizadorHtml {

	private static final Safelist PERMITIDOS = Safelist.none()
			.addTags("p", "br", "strong", "b", "em", "i", "u", "h3", "h4", "ul", "ol", "li", "blockquote", "a")
			.addAttributes("a", "href")
			.addProtocols("a", "href", "http", "https", "mailto")
			.addEnforcedAttribute("a", "rel", "noopener noreferrer nofollow")
			.addEnforcedAttribute("a", "target", "_blank");

	private static final Document.OutputSettings SAIDA = new Document.OutputSettings().prettyPrint(false);

	public String limpar(String html) {
		if (html == null) {
			return "";
		}
		Document limpo = Jsoup.parseBodyFragment(Jsoup.clean(html, "", PERMITIDOS, SAIDA));
		// Parágrafos vazios que o editor deixa para trás (Enter no fim, por exemplo)
		limpo.body().select("p, h3, h4, li").stream()
				.filter(e -> e.text().isBlank() && e.select("br").size() == e.childrenSize() && e.childrenSize() <= 1)
				.forEach(org.jsoup.nodes.Element::remove);
		limpo.outputSettings(SAIDA);
		return limpo.body().html().strip();
	}

	/** Verdadeiro se, depois de limpo, sobra algum texto visível. */
	public boolean temTexto(String htmlLimpo) {
		return !Jsoup.parse(htmlLimpo).text().isBlank();
	}
}
