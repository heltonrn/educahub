package volvet.educahub.conteudo.web;

import java.net.URI;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Arquivo acima do teto técnico do servidor (50 MB): volta para a página de origem com uma
 * mensagem, em vez de uma página de erro. O limite configurado pelo ADMIN é conferido no serviço.
 */
@ControllerAdvice
public class UploadGrandeAdvice {

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public String arquivoGrandeDemais(HttpServletRequest request, RedirectAttributes redirect) {
		redirect.addFlashAttribute("erro", "O arquivo é grande demais para ser enviado.");
		return "redirect:" + origemSegura(request);
	}

	/** Só volta para um caminho do próprio site (o Referer pode vir de fora). */
	static String origemSegura(HttpServletRequest request) {
		String referer = request.getHeader("Referer");
		if (referer != null) {
			try {
				URI uri = URI.create(referer);
				if (request.getServerName().equalsIgnoreCase(uri.getHost()) && uri.getRawPath() != null
						&& uri.getRawPath().startsWith("/") && !uri.getRawPath().startsWith("//")) {
					return uri.getRawPath() + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
				}
			} catch (RuntimeException ex) {
				// cai no padrão
			}
		}
		return "/";
	}
}
