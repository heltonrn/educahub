package volvet.educahub.perfil;

import java.net.URI;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import volvet.educahub.compartilhado.excecao.RegraNegocioException;

/** Limpeza e validação dos campos livres do perfil. Texto vazio vira nulo. */
final class Campos {

	private static final Pattern TELEFONE = Pattern.compile("[0-9()+\\- ]{8,20}");

	private Campos() {
	}

	static String texto(String valor, int maximo, String rotulo) {
		if (valor == null) {
			return null;
		}
		String v = valor.strip().replaceAll("[\\t ]+", " ");
		if (v.isEmpty()) {
			return null;
		}
		if (v.length() > maximo) {
			throw new RegraNegocioException(rotulo + ": até " + maximo + " caracteres.");
		}
		return v;
	}

	static String obrigatorio(String valor, int maximo, String rotulo) {
		String v = texto(valor, maximo, rotulo);
		if (v == null) {
			throw new RegraNegocioException("Informe " + rotulo.toLowerCase(Locale.ROOT) + ".");
		}
		return v;
	}

	static String telefone(String valor) {
		String v = texto(valor, 20, "Telefone");
		if (v != null && !TELEFONE.matcher(v).matches()) {
			throw new RegraNegocioException("Telefone: use só números, espaços, parênteses, + e -.");
		}
		return v;
	}

	/**
	 * Endereço web: só https. Sem esquema, completa com https://. Com hosts, o domínio precisa ser um deles
	 * (ou subdomínio), para que o link do LinkedIn seja mesmo do LinkedIn.
	 */
	static String url(String valor, String rotulo, Set<String> hosts) {
		String v = texto(valor, 300, rotulo);
		if (v == null) {
			return null;
		}
		if (!v.contains("://")) {
			v = "https://" + v;
		}
		String host;
		try {
			URI uri = URI.create(v);
			if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
				throw new IllegalArgumentException();
			}
			host = uri.getHost().toLowerCase(Locale.ROOT);
		} catch (IllegalArgumentException ex) {
			throw new RegraNegocioException(rotulo + ": informe um endereço https válido.");
		}
		if (!hosts.isEmpty() && hosts.stream().noneMatch(h -> host.equals(h) || host.endsWith("." + h))) {
			throw new RegraNegocioException(rotulo + ": o endereço precisa ser do " + String.join(" ou ", hosts) + ".");
		}
		return v;
	}

	/** Mês e ano no formato do campo type="month" (2026-03). */
	static LocalDate mes(String valor, String rotulo, boolean obrigatorio) {
		if (valor == null || valor.isBlank()) {
			if (obrigatorio) {
				throw new RegraNegocioException("Informe " + rotulo.toLowerCase(Locale.ROOT) + ".");
			}
			return null;
		}
		try {
			return YearMonth.parse(valor.strip()).atDay(1);
		} catch (DateTimeParseException ex) {
			throw new RegraNegocioException(rotulo + ": use mês e ano.");
		}
	}

	static Short ano(Short valor, String rotulo, int anoAtual) {
		if (valor != null && (valor < 1950 || valor > anoAtual + 10)) {
			throw new RegraNegocioException(rotulo + ": informe um ano entre 1950 e " + (anoAtual + 10) + ".");
		}
		return valor;
	}
}
