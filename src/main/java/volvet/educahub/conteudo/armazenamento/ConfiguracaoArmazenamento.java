package volvet.educahub.conteudo.armazenamento;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import volvet.educahub.compartilhado.auditoria.EntidadeAuditavel;

/** Limites de armazenamento (linha única, id = 1), ajustáveis pelo ADMIN. */
@Getter
@Entity
@Table(name = "configuracao_armazenamento")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConfiguracaoArmazenamento extends EntidadeAuditavel {

	static final short ID = 1;
	public static final long MB = 1024L * 1024L;

	@Id
	private Short id;

	@Column(name = "max_arquivo_mb", nullable = false)
	private int maxArquivoMb;

	@Column(name = "limite_turma_mb", nullable = false)
	private int limiteTurmaMb;

	@Column(name = "limite_professor_mb", nullable = false)
	private int limiteProfessorMb;

	@Column(nullable = false, length = 200)
	private String formatos;

	public Set<FormatoArquivo> getFormatosPermitidos() {
		if (formatos == null || formatos.isBlank()) {
			return EnumSet.noneOf(FormatoArquivo.class);
		}
		return Arrays.stream(formatos.split(",")).map(String::strip).filter(s -> !s.isEmpty())
				.map(FormatoArquivo::valueOf).collect(Collectors.toCollection(() -> EnumSet.noneOf(FormatoArquivo.class)));
	}

	public long getMaxArquivoBytes() {
		return maxArquivoMb * MB;
	}

	public long getLimiteTurmaBytes() {
		return limiteTurmaMb * MB;
	}

	public long getLimiteProfessorBytes() {
		return limiteProfessorMb * MB;
	}

	void alterar(int maxArquivoMb, int limiteTurmaMb, int limiteProfessorMb, Set<FormatoArquivo> permitidos) {
		this.maxArquivoMb = maxArquivoMb;
		this.limiteTurmaMb = limiteTurmaMb;
		this.limiteProfessorMb = limiteProfessorMb;
		this.formatos = permitidos.stream().map(Enum::name).collect(Collectors.joining(","));
	}
}
