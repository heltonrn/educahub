package volvet.educahub.conteudo.armazenamento;

import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;

/** Leitura e ajuste dos limites de armazenamento (tela do ADMIN). */
@Service
@RequiredArgsConstructor
public class ConfiguracaoArmazenamentoService {

	/** Teto técnico por arquivo: igual ao spring.servlet.multipart.max-file-size. */
	public static final int TETO_ARQUIVO_MB = 50;
	/** Teto de sanidade para os limites agregados (100 GB). */
	static final int TETO_AGREGADO_MB = 100 * 1024;

	private final ConfiguracaoArmazenamentoRepository repositorio;

	@Transactional(readOnly = true)
	public ConfiguracaoArmazenamento atual() {
		return repositorio.findById(ConfiguracaoArmazenamento.ID).orElseThrow();
	}

	@Transactional
	public void alterar(Integer maxArquivoMb, Integer limiteTurmaMb, Integer limiteProfessorMb, Set<FormatoArquivo> formatos) {
		if (maxArquivoMb == null || limiteTurmaMb == null || limiteProfessorMb == null) {
			throw new RegraNegocioException("Preencha os três limites.");
		}
		if (maxArquivoMb < 1 || maxArquivoMb > TETO_ARQUIVO_MB) {
			throw new RegraNegocioException("O tamanho máximo por arquivo deve ficar entre 1 e " + TETO_ARQUIVO_MB + " MB.");
		}
		if (limiteTurmaMb < maxArquivoMb) {
			throw new RegraNegocioException("O limite por turma não pode ser menor que o tamanho máximo de um arquivo.");
		}
		if (limiteProfessorMb < limiteTurmaMb) {
			throw new RegraNegocioException("O limite por professor não pode ser menor que o limite por turma.");
		}
		if (limiteProfessorMb > TETO_AGREGADO_MB) {
			throw new RegraNegocioException("O limite por professor pode ser de no máximo " + TETO_AGREGADO_MB + " MB.");
		}
		if (formatos == null || formatos.isEmpty()) {
			throw new RegraNegocioException("Escolha pelo menos um formato permitido.");
		}
		ConfiguracaoArmazenamento config = atual();
		config.alterar(maxArquivoMb, limiteTurmaMb, limiteProfessorMb, formatos);
		repositorio.save(config);
	}
}
