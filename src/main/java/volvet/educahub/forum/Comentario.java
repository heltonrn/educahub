package volvet.educahub.forum;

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

/** Comentário numa discussão; com pai, é resposta a outro comentário (árvore). Exclusão lógica. */
@Getter
@Entity
@Table(name = "comentario")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Comentario extends EntidadeAuditavel {

	public static final int MAX_TEXTO = 4000;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "publicacao_id", nullable = false, updatable = false)
	private Long publicacaoId;

	@Column(name = "pai_id", updatable = false)
	private Long paiId;

	@Column(nullable = false, length = MAX_TEXTO)
	private String texto;

	@Column(name = "autor_id", nullable = false, updatable = false)
	private Long autorId;

	@Column(name = "editada_em")
	private Instant editadaEm;

	@Column(name = "editada_por")
	private Long editadaPor;

	@Column(name = "excluida_em")
	private Instant excluidaEm;

	@Column(name = "excluida_por")
	private Long excluidaPor;

	static Comentario novo(Long publicacaoId, Long paiId, String texto, Long autorId) {
		var c = new Comentario();
		c.publicacaoId = publicacaoId;
		c.paiId = paiId;
		c.texto = texto;
		c.autorId = autorId;
		return c;
	}

	void editar(String texto, Long por, Instant quando) {
		this.texto = texto;
		this.editadaPor = por;
		this.editadaEm = quando;
	}

	void excluir(Long por, Instant quando) {
		this.excluidaPor = por;
		this.excluidaEm = quando;
	}

	public boolean isEditada() {
		return editadaEm != null;
	}

	public boolean isExcluida() {
		return excluidaEm != null;
	}
}
