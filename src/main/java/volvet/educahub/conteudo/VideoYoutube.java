package volvet.educahub.conteudo;

import java.net.URI;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Reconhece links do YouTube e devolve o id do vídeo. A página incorpora o vídeo pelo domínio
 * youtube-nocookie.com (modo de privacidade aprimorada).
 */
public final class VideoYoutube {

	private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{11}");
	private static final Set<String> HOSTS = Set.of("youtube.com", "www.youtube.com", "m.youtube.com",
			"youtube-nocookie.com", "www.youtube-nocookie.com");

	private VideoYoutube() {
	}

	public static Optional<String> idDoVideo(String url) {
		URI uri;
		try {
			uri = URI.create(url.strip());
		} catch (RuntimeException ex) {
			return Optional.empty();
		}
		String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
		String caminho = uri.getPath() == null ? "" : uri.getPath();
		String candidato = null;
		if (host.equals("youtu.be")) {
			candidato = primeiroSegmento(caminho);
		} else if (HOSTS.contains(host)) {
			if (caminho.equals("/watch")) {
				candidato = parametro(uri.getRawQuery(), "v");
			} else {
				for (String prefixo : new String[] { "/embed/", "/shorts/", "/live/", "/v/" }) {
					if (caminho.startsWith(prefixo)) {
						candidato = primeiroSegmento(caminho.substring(prefixo.length() - 1));
					}
				}
			}
		}
		return Optional.ofNullable(candidato).filter(c -> ID.matcher(c).matches());
	}

	public static String urlIncorporada(String videoId) {
		if (!ID.matcher(videoId).matches()) {
			throw new IllegalArgumentException("Id de vídeo inválido");
		}
		return "https://www.youtube-nocookie.com/embed/" + videoId;
	}

	private static String primeiroSegmento(String caminho) {
		String semBarra = caminho.startsWith("/") ? caminho.substring(1) : caminho;
		int fim = semBarra.indexOf('/');
		return fim < 0 ? semBarra : semBarra.substring(0, fim);
	}

	private static String parametro(String consulta, String nome) {
		if (consulta == null) {
			return null;
		}
		for (String par : consulta.split("&")) {
			int igual = par.indexOf('=');
			if (igual > 0 && par.substring(0, igual).equals(nome)) {
				return par.substring(igual + 1);
			}
		}
		return null;
	}
}
