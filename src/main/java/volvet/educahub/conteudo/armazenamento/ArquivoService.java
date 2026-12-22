package volvet.educahub.conteudo.armazenamento;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;

/**
 * Recebe, confere e guarda arquivos, respeitando os limites configurados pelo ADMIN.
 * O arquivo só fica no armazenamento se a transação confirmar; se ela for desfeita, é apagado.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ArquivoService {

	private final ArquivoRepository arquivos;
	private final ArmazenamentoArquivos armazenamento;
	private final ConfiguracaoArmazenamentoService configuracao;
	private final Tamanhos tamanhos;
	private final JdbcTemplate jdbc;

	/** Uso e limites para mostrar ao professor. */
	public record Uso(long turma, long limiteTurma, long professor, long limiteProfessor, long maxArquivo,
			Set<FormatoArquivo> formatos) {
	}

	@Transactional(readOnly = true)
	public Uso uso(Long turmaId, Long professorId) {
		ConfiguracaoArmazenamento config = configuracao.atual();
		return new Uso(arquivos.usoDaTurma(turmaId), config.getLimiteTurmaBytes(), arquivos.usoDoProfessor(professorId),
				config.getLimiteProfessorBytes(), config.getMaxArquivoBytes(), config.getFormatosPermitidos());
	}

	/** Deve ser chamado dentro de uma transação (a do material). */
	@Transactional
	public Arquivo receber(Long turmaId, Long professorId, MultipartFile enviado) {
		if (enviado == null || enviado.isEmpty()) {
			throw new RegraNegocioException("Escolha um arquivo.");
		}
		String nome = nomeLimpo(enviado.getOriginalFilename());
		ConfiguracaoArmazenamento config = configuracao.atual();
		FormatoArquivo formato = FormatoArquivo.porNome(nome)
				.filter(config.getFormatosPermitidos()::contains)
				.orElseThrow(() -> new RegraNegocioException("Formato não permitido. Envie: " + formatosTexto(config) + "."));
		long tamanho = enviado.getSize();
		if (tamanho > config.getMaxArquivoBytes()) {
			throw new RegraNegocioException("O arquivo tem " + tamanhos.formatar(tamanho) + ". O máximo é "
					+ config.getMaxArquivoMb() + " MB por arquivo.");
		}
		try {
			if (!formato.confere(enviado::getInputStream)) {
				throw new RegraNegocioException("O conteúdo do arquivo não corresponde a um " + formato.getRotulo()
						+ ". Confira se ele não está corrompido ou com a extensão trocada.");
			}
		} catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}

		// Serializa os envios do mesmo professor: as cotas são conferidas sem corrida.
		jdbc.queryForObject("SELECT id FROM usuario WHERE id = ? FOR UPDATE", Long.class, professorId);
		long usoTurma = arquivos.usoDaTurma(turmaId);
		if (usoTurma + tamanho > config.getLimiteTurmaBytes()) {
			throw new RegraNegocioException("Esta turma já usa " + tamanhos.formatar(usoTurma) + " de "
					+ config.getLimiteTurmaMb() + " MB. Remova arquivos antigos ou envie um arquivo menor.");
		}
		long usoProfessor = arquivos.usoDoProfessor(professorId);
		if (usoProfessor + tamanho > config.getLimiteProfessorBytes()) {
			throw new RegraNegocioException("Suas turmas já usam " + tamanhos.formatar(usoProfessor) + " de "
					+ tamanhos.formatar(config.getLimiteProfessorBytes()) + ". Remova arquivos antigos para enviar novos.");
		}

		String chave = "turma-" + turmaId + "/" + UUID.randomUUID();
		try (InputStream conteudo = enviado.getInputStream()) {
			armazenamento.gravar(chave, conteudo);
		} catch (IOException ex) {
			throw new UncheckedIOException("Falha ao gravar o arquivo", ex);
		}
		aoDesfazer(chave);
		return arquivos.save(Arquivo.novo(turmaId, professorId, chave, nome, formato, tamanho));
	}

	/** Apaga o registro agora e o conteúdo depois que a transação confirmar. */
	@Transactional
	public void remover(Long arquivoId) {
		arquivos.findById(arquivoId).ifPresent(arquivo -> {
			arquivos.delete(arquivo);
			aoConfirmar(arquivo.getChave());
		});
	}

	@Transactional(readOnly = true)
	public Arquivo buscar(Long arquivoId) {
		return arquivos.findById(arquivoId).orElseThrow();
	}

	public InputStream abrir(Arquivo arquivo) throws IOException {
		return armazenamento.abrir(arquivo.getChave());
	}

	private void aoDesfazer(String chave) {
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCompletion(int status) {
				if (status != STATUS_COMMITTED) {
					apagarSemFalhar(chave);
				}
			}
		});
	}

	private void aoConfirmar(String chave) {
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				apagarSemFalhar(chave);
			}
		});
	}

	private void apagarSemFalhar(String chave) {
		try {
			armazenamento.remover(chave);
		} catch (IOException | RuntimeException ex) {
			log.warn("Não foi possível apagar o arquivo {} do armazenamento: {}", chave, ex.toString());
		}
	}

	private static String formatosTexto(ConfiguracaoArmazenamento config) {
		return String.join(", ", config.getFormatosPermitidos().stream().map(Enum::name).toList());
	}

	/** Só o nome (sem pasta), sem caracteres de controle, até 255 caracteres. */
	static String nomeLimpo(String original) {
		String nome = original == null ? "" : original.replace('\\', '/');
		nome = nome.substring(nome.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}\"]", "").strip();
		if (nome.isEmpty()) {
			nome = "arquivo";
		}
		if (nome.length() > 255) {
			int ponto = nome.lastIndexOf('.');
			String ext = ponto > 0 && nome.length() - ponto <= 10 ? nome.substring(ponto) : "";
			nome = nome.substring(0, 255 - ext.length()) + ext;
		}
		return nome;
	}
}
