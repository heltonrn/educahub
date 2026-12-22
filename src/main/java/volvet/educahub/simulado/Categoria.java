package volvet.educahub.simulado;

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

/** Categoria de questões. Árvore única para todo o sistema (pai nulo = raiz). */
@Getter
@Entity
@Table(name = "categoria")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Categoria extends EntidadeAuditavel {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 100)
	private String nome;

	@Column(name = "pai_id")
	private Long paiId;

	static Categoria nova(String nome, Long paiId) {
		var categoria = new Categoria();
		categoria.nome = nome;
		categoria.paiId = paiId;
		return categoria;
	}

	void renomear(String nome) {
		this.nome = nome;
	}

	void mover(Long paiId) {
		this.paiId = paiId;
	}
}
