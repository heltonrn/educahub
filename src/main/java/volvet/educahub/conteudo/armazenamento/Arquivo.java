package volvet.educahub.conteudo.armazenamento;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import volvet.educahub.compartilhado.auditoria.EntidadeAuditavel;

/** Metadados de um arquivo enviado. O conteúdo fica no ArmazenamentoArquivos, pela chave. */
@Getter
@Entity
@Table(name = "arquivo")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Arquivo extends EntidadeAuditavel {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "turma_id", nullable = false, updatable = false)
	private Long turmaId;

	/** Dono da cota: o professor responsável pela turma. */
	@Column(name = "professor_id", nullable = false, updatable = false)
	private Long professorId;

	@Column(nullable = false, length = 200, updatable = false)
	private String chave;

	@Column(name = "nome_original", nullable = false, length = 255, updatable = false)
	private String nomeOriginal;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10, updatable = false)
	private FormatoArquivo formato;

	@Column(nullable = false, updatable = false)
	private long tamanho;

	static Arquivo novo(Long turmaId, Long professorId, String chave, String nomeOriginal, FormatoArquivo formato, long tamanho) {
		var arquivo = new Arquivo();
		arquivo.turmaId = turmaId;
		arquivo.professorId = professorId;
		arquivo.chave = chave;
		arquivo.nomeOriginal = nomeOriginal;
		arquivo.formato = formato;
		arquivo.tamanho = tamanho;
		return arquivo;
	}
}
