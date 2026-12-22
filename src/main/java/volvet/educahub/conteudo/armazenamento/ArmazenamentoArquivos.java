package volvet.educahub.conteudo.armazenamento;

import java.io.IOException;
import java.io.InputStream;

/**
 * Onde o conteúdo dos arquivos fica guardado. Hoje: pasta local (ArmazenamentoLocal).
 * No futuro: FTP, implementando esta mesma interface, sem mudar o resto da aplicação.
 *
 * A chave é gerada pela aplicação (nunca vem do usuário) e tem o formato "turma-{id}/{uuid}".
 */
public interface ArmazenamentoArquivos {

	/** Grava o conteúdo na chave. Falha se a chave já existir. */
	void gravar(String chave, InputStream conteudo) throws IOException;

	/** Abre o conteúdo para leitura. Quem chama fecha o stream. */
	InputStream abrir(String chave) throws IOException;

	/** Remove o conteúdo. Não falha se a chave não existir. */
	void remover(String chave) throws IOException;
}
