package volvet.educahub.conteudo.armazenamento;

import java.util.Locale;

import org.springframework.stereotype.Component;

/** Formata tamanhos para a tela: ${@tamanhos.formatar(bytes)}. */
@Component("tamanhos")
public class Tamanhos {

	private static final Locale BR = Locale.of("pt", "BR");

	public String formatar(long bytes) {
		if (bytes < 1024) {
			return bytes + " B";
		}
		if (bytes < ConfiguracaoArmazenamento.MB) {
			return String.format(BR, "%.0f KB", bytes / 1024.0);
		}
		if (bytes < 1024 * ConfiguracaoArmazenamento.MB) {
			return semZeros(String.format(BR, "%.1f", bytes / (double) ConfiguracaoArmazenamento.MB)) + " MB";
		}
		return semZeros(String.format(BR, "%.2f", bytes / (1024.0 * ConfiguracaoArmazenamento.MB))) + " GB";
	}

	/** "10,0" vira "10"; "1,50" vira "1,5". */
	private static String semZeros(String numero) {
		return numero.contains(",") ? numero.replaceAll(",?0+$", "") : numero;
	}

	/** Percentual de uso, de 0 a 100 (para a barra). */
	public int percentual(long usado, long limite) {
		if (limite <= 0) {
			return 100;
		}
		return (int) Math.min(100, Math.round(usado * 100.0 / limite));
	}
}
