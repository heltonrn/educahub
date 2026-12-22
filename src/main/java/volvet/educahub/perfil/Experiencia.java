package volvet.educahub.perfil;

import java.time.LocalDate;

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

/** Experiência profissional. Início e fim guardam só mês e ano (dia 1). Fim nulo = emprego atual. */
@Getter
@Entity
@Table(name = "experiencia_profissional")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Experiencia extends EntidadeAuditavel {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "usuario_id", nullable = false, updatable = false)
	private Long usuarioId;

	private String cargo;
	private String empresa;
	private LocalDate inicio;
	private LocalDate fim;
	private String descricao;

	static Experiencia nova(Long usuarioId) {
		var e = new Experiencia();
		e.usuarioId = usuarioId;
		return e;
	}

	void preencher(String cargo, String empresa, LocalDate inicio, LocalDate fim, String descricao) {
		this.cargo = cargo;
		this.empresa = empresa;
		this.inicio = inicio;
		this.fim = fim;
		this.descricao = descricao;
	}

	public boolean isAtual() {
		return fim == null;
	}
}
