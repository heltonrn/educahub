package volvet.educahub.conteudo.armazenamento;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import lombok.Getter;

/**
 * Formatos aceitos. A extensão diz o formato pretendido; o conteúdo é conferido pela assinatura
 * (primeiros bytes) e, nos formatos do Office, pela pasta interna do pacote ZIP. O tipo enviado pelo
 * navegador é ignorado.
 */
@Getter
public enum FormatoArquivo {

	PDF("PDF", "application/pdf", true, List.of("pdf")),
	DOCX("Word (DOCX)", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", false, List.of("docx")),
	XLSX("Excel (XLSX)", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", false, List.of("xlsx")),
	PPTX("PowerPoint (PPTX)", "application/vnd.openxmlformats-officedocument.presentationml.presentation", false, List.of("pptx")),
	JPG("Imagem JPG", "image/jpeg", true, List.of("jpg", "jpeg")),
	PNG("Imagem PNG", "image/png", true, List.of("png")),
	WEBP("Imagem WEBP", "image/webp", true, List.of("webp"));

	private final String rotulo;
	private final String tipoMime;
	/** Abre no navegador (PDF e imagens); os demais são baixados. */
	private final boolean abreNoNavegador;
	private final List<String> extensoes;

	FormatoArquivo(String rotulo, String tipoMime, boolean abreNoNavegador, List<String> extensoes) {
		this.rotulo = rotulo;
		this.tipoMime = tipoMime;
		this.abreNoNavegador = abreNoNavegador;
		this.extensoes = extensoes;
	}

	public static Optional<FormatoArquivo> porNome(String nomeArquivo) {
		if (nomeArquivo == null) {
			return Optional.empty();
		}
		int ponto = nomeArquivo.lastIndexOf('.');
		if (ponto < 0 || ponto == nomeArquivo.length() - 1) {
			return Optional.empty();
		}
		String extensao = nomeArquivo.substring(ponto + 1).toLowerCase(Locale.ROOT);
		return Arrays.stream(values()).filter(f -> f.extensoes.contains(extensao)).findFirst();
	}

	public String getExtensoesTexto() {
		return String.join(", ", extensoes.stream().map(e -> "." + e).toList());
	}

	/** Confere se o conteúdo corresponde ao formato. */
	public boolean confere(InputStreamFonte fonte) throws IOException {
		byte[] inicio;
		try (InputStream in = fonte.abrir()) {
			inicio = in.readNBytes(16);
		}
		return switch (this) {
			case PDF -> comeca(inicio, '%', 'P', 'D', 'F', '-');
			case PNG -> comeca(inicio, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A);
			case JPG -> comeca(inicio, 0xFF, 0xD8, 0xFF);
			case WEBP -> comeca(inicio, 'R', 'I', 'F', 'F') && inicio.length >= 12
					&& inicio[8] == 'W' && inicio[9] == 'E' && inicio[10] == 'B' && inicio[11] == 'P';
			case DOCX -> comeca(inicio, 'P', 'K', 3, 4) && temPasta(fonte, "word/");
			case XLSX -> comeca(inicio, 'P', 'K', 3, 4) && temPasta(fonte, "xl/");
			case PPTX -> comeca(inicio, 'P', 'K', 3, 4) && temPasta(fonte, "ppt/");
		};
	}

	private static boolean comeca(byte[] dados, int... assinatura) {
		if (dados.length < assinatura.length) {
			return false;
		}
		for (int i = 0; i < assinatura.length; i++) {
			if ((dados[i] & 0xFF) != assinatura[i]) {
				return false;
			}
		}
		return true;
	}

	private static boolean temPasta(InputStreamFonte fonte, String pasta) throws IOException {
		try (ZipInputStream zip = new ZipInputStream(fonte.abrir())) {
			ZipEntry entrada;
			int lidas = 0;
			while ((entrada = zip.getNextEntry()) != null && lidas++ < 2000) {
				if (entrada.getName().startsWith(pasta)) {
					return true;
				}
			}
			return false;
		} catch (java.util.zip.ZipException ex) {
			return false;
		}
	}

	/** Permite abrir o conteúdo mais de uma vez (o MultipartFile permite). */
	@FunctionalInterface
	public interface InputStreamFonte {
		InputStream abrir() throws IOException;
	}
}
