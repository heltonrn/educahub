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

/** Item do catálogo de tecnologias. Usado em "Tecnologias que Conheço" e em "Quero Aprender". */
@Getter
@Entity
@Table(name = "tecnologia")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Tecnologia extends EntidadeAuditavel {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 60)
	private String nome;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private GrupoTecnologia grupo;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 15)
	private SituacaoTecnologia situacao;

	@Column(name = "sugerida_por")
	private Long sugeridaPor;

	static Tecnologia ativa(String nome, GrupoTecnologia grupo) {
		var t = new Tecnologia();
		t.nome = nome;
		t.grupo = grupo;
		t.situacao = SituacaoTecnologia.ATIVA;
		return t;
	}

	static Tecnologia sugerida(String nome, GrupoTecnologia grupo, Long usuarioId) {
		var t = ativa(nome, grupo);
		t.situacao = SituacaoTecnologia.SUGERIDA;
		t.sugeridaPor = usuarioId;
		return t;
	}

	public boolean isAtiva() {
		return situacao == SituacaoTecnologia.ATIVA;
	}

	void alterar(String nome, GrupoTecnologia grupo) {
		this.nome = nome;
		this.grupo = grupo;
	}

	void mudarSituacao(SituacaoTecnologia situacao) {
		this.situacao = situacao;
	}
}
