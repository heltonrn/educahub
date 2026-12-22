package volvet.educahub.conteudo.armazenamento;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/** Armazenamento em pasta local (educahub.arquivos.diretorio). */
@Slf4j
@Component
public class ArmazenamentoLocal implements ArmazenamentoArquivos {

	private final Path raiz;

	public ArmazenamentoLocal(@Value("${educahub.arquivos.diretorio}") String diretorio) throws IOException {
		this.raiz = Path.of(diretorio).toAbsolutePath().normalize();
		Files.createDirectories(raiz);
		log.info("Arquivos dos materiais em {}", raiz);
	}

	@Override
	public void gravar(String chave, InputStream conteudo) throws IOException {
		Path destino = resolver(chave);
		Files.createDirectories(destino.getParent());
		Files.copy(conteudo, destino);
	}

	@Override
	public InputStream abrir(String chave) throws IOException {
		return Files.newInputStream(resolver(chave));
	}

	@Override
	public void remover(String chave) throws IOException {
		Files.deleteIfExists(resolver(chave));
	}

	/** Impede que uma chave saia da pasta raiz (ex.: "../"). */
	private Path resolver(String chave) {
		if (chave == null || chave.isBlank()) {
			throw new IllegalArgumentException("Chave vazia");
		}
		Path caminho = raiz.resolve(chave).normalize();
		if (!caminho.startsWith(raiz) || caminho.equals(raiz)) {
			throw new IllegalArgumentException("Chave fora da pasta de arquivos");
		}
		return caminho;
	}
}
