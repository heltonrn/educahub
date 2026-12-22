package volvet.educahub.conteudo;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import volvet.educahub.compartilhado.auditoria.EntidadeAuditavel;

/** Tópico ou aula da turma. Agrupa materiais. Nasce como rascunho. */
@Getter
@Entity
@Table(name = "topico")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Topico extends EntidadeAuditavel implements Ordenavel {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "turma_id", nullable = false, updatable = false)
	private Long turmaId;

	@Column(nullable = false, length = 150)
	private String titulo;

	@Column(length = 500)
	private String descricao;

	@Column(nullable = false)
	private int ordem;

	@Column(nullable = false)
	private boolean publicado;

	@Column(name = "publicado_em")
	private Instant publicadoEm;

	static Topico novo(Long turmaId, String titulo, String descricao, int ordem) {
		var topico = new Topico();
		topico.turmaId = turmaId;
		topico.ordem = ordem;
		topico.alterar(titulo, descricao);
		return topico;
	}

	void alterar(String titulo, String descricao) {
		this.titulo = titulo;
		this.descricao = descricao;
	}

	void publicar(boolean publicar, Instant quando) {
		if (publicar && !this.publicado) {
			this.publicadoEm = quando;
		}
		this.publicado = publicar;
	}

	@Override
	public void setOrdem(int ordem) {
		this.ordem = ordem;
	}
}
