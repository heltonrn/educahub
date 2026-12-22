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

/** Curso livre (Udemy, Alura...) ou certificação. */
@Getter
@Entity
@Table(name = "curso_livre")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CursoLivre extends EntidadeAuditavel {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "usuario_id", nullable = false, updatable = false)
	private Long usuarioId;

	@Enumerated(EnumType.STRING)
	private TipoCurso tipo;

	private String nome;
	private String instituicao;
	private Short ano;

	@Column(name = "carga_horaria")
	private Short cargaHoraria;

	@Column(name = "link_credencial")
	private String linkCredencial;

	static CursoLivre novo(Long usuarioId) {
		var c = new CursoLivre();
		c.usuarioId = usuarioId;
		return c;
	}

	void preencher(TipoCurso tipo, String nome, String instituicao, Short ano, Short cargaHoraria, String linkCredencial) {
		this.tipo = tipo;
		this.nome = nome;
		this.instituicao = instituicao;
		this.ano = ano;
		this.cargaHoraria = cargaHoraria;
		this.linkCredencial = linkCredencial;
	}
}
