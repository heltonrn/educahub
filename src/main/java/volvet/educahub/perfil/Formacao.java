package volvet.educahub.perfil;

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

/** Formação acadêmica (técnico, graduação, pós...). Semestre atual só vale em andamento. */
@Getter
@Entity
@Table(name = "formacao_academica")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Formacao extends EntidadeAuditavel {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "usuario_id", nullable = false, updatable = false)
	private Long usuarioId;

	@Enumerated(EnumType.STRING)
	private NivelFormacao nivel;

	private String curso;
	private String instituicao;

	@Enumerated(EnumType.STRING)
	private SituacaoFormacao situacao;

	@Column(name = "ano_inicio")
	private Short anoInicio;

	@Column(name = "ano_conclusao")
	private Short anoConclusao;

	@Column(name = "semestre_atual")
	private Short semestreAtual;

	static Formacao nova(Long usuarioId) {
		var f = new Formacao();
		f.usuarioId = usuarioId;
		return f;
	}

	void preencher(NivelFormacao nivel, String curso, String instituicao, SituacaoFormacao situacao, Short anoInicio,
			Short anoConclusao, Short semestreAtual) {
		this.nivel = nivel;
		this.curso = curso;
		this.instituicao = instituicao;
		this.situacao = situacao;
		this.anoInicio = anoInicio;
		this.anoConclusao = anoConclusao;
		this.semestreAtual = situacao == SituacaoFormacao.EM_ANDAMENTO ? semestreAtual : null;
	}

	public boolean isEmAndamento() {
		return situacao == SituacaoFormacao.EM_ANDAMENTO;
	}
}
