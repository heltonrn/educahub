package volvet.educahub.dev;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.NoSuchFileException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import volvet.educahub.conteudo.armazenamento.ArmazenamentoArquivos;

/**
 * Completa a massa de dados do Flyway (db/dev/R__massa_dados_dev.sql), que só grava as linhas
 * da tabela arquivo: o conteúdo dos PDFs fica na pasta de arquivos, fora do banco.
 *
 * Na partida, em dev, grava um PDF simples para cada arquivo de professor fictício
 * (@educahub.local) que ainda não existe na pasta. Arquivos reais nunca são tocados.
 */
@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
public class ArquivosMassaDev {

	private static final String PREFIXO_TITULO = "Slides — ";

	private final JdbcTemplate jdbc;
	private final ArmazenamentoArquivos armazenamento;

	@EventListener(ApplicationReadyEvent.class)
	public void gravarPdfsQueFaltam() {
		List<ArquivoMassa> arquivos = jdbc.query("""
				SELECT a.id, a.chave, COALESCE(m.titulo, a.nome_original) AS titulo
				FROM arquivo a
				JOIN usuario u ON u.id = a.professor_id
				LEFT JOIN material m ON m.arquivo_id = a.id
				WHERE u.email LIKE '%@educahub.local'
				ORDER BY a.id
				""", (rs, i) -> new ArquivoMassa(rs.getLong("id"), rs.getString("chave"), rs.getString("titulo")));
		int gravados = 0;
		for (ArquivoMassa arquivo : arquivos) {
			if (existe(arquivo.chave())) {
				continue;
			}
			String titulo = arquivo.titulo().startsWith(PREFIXO_TITULO)
					? arquivo.titulo().substring(PREFIXO_TITULO.length())
					: arquivo.titulo();
			byte[] conteudo = pdf(titulo);
			try {
				armazenamento.gravar(arquivo.chave(), new ByteArrayInputStream(conteudo));
				jdbc.update("UPDATE arquivo SET tamanho = ? WHERE id = ?", conteudo.length, arquivo.id());
				gravados++;
			} catch (IOException e) {
				log.warn("[DEV] Não foi possível gravar o PDF da massa {}: {}", arquivo.chave(), e.getMessage());
			}
		}
		if (gravados > 0) {
			log.info("[DEV] Massa de dados: {} PDF(s) gravados na pasta de arquivos.", gravados);
		}
	}

	private boolean existe(String chave) {
		try (InputStream ignorado = armazenamento.abrir(chave)) {
			return true;
		} catch (NoSuchFileException e) {
			return false;
		} catch (IOException e) {
			return true; // existe, mas não abriu: não sobrescreve
		}
	}

	/** PDF mínimo válido, de uma página, com o título no texto. */
	static byte[] pdf(String titulo) {
		String texto = semAcento(titulo).replace("(", "").replace(")", "").replace("\\", "");
		String conteudoPagina = "BT /F1 18 Tf 50 750 Td (" + texto + ") Tj ET\n"
				+ "BT /F1 11 Tf 50 720 Td (Material ficticio gerado pela massa de dados do EducaHub.) Tj ET";
		List<String> objetos = List.of(
				"<< /Type /Catalog /Pages 2 0 R >>",
				"<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
				"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>",
				"<< /Length " + conteudoPagina.length() + " >>\nstream\n" + conteudoPagina + "\nendstream",
				"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>");
		StringBuilder sb = new StringBuilder("%PDF-1.4\n");
		List<Integer> posicoes = new ArrayList<>();
		for (int i = 0; i < objetos.size(); i++) {
			posicoes.add(sb.length());
			sb.append(i + 1).append(" 0 obj\n").append(objetos.get(i)).append("\nendobj\n");
		}
		int xref = sb.length();
		sb.append("xref\n0 ").append(objetos.size() + 1).append("\n0000000000 65535 f \n");
		for (int p : posicoes) {
			sb.append(String.format("%010d 00000 n \n", p));
		}
		sb.append("trailer\n<< /Size ").append(objetos.size() + 1).append(" /Root 1 0 R >>\nstartxref\n").append(xref).append("\n%%EOF\n");
		return sb.toString().getBytes(StandardCharsets.ISO_8859_1);
	}

	private static String semAcento(String texto) {
		return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
	}

	private record ArquivoMassa(long id, String chave, String titulo) {
	}
}
