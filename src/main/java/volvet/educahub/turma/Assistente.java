package volvet.educahub.turma;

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

/**
 * Vínculo de assistente com uma turma (especificação 6.4 a 6.6). Cada vínculo guarda quem deu e quando;
 * ao remover, fica o fim (com autor). Assim a tabela é também o histórico de papéis.
 */
@Getter
@Entity
@Table(name = "turma_assistente")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Assistente {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "turma_id", nullable = false, updatable = false)
	private Long turmaId;

	@Column(name = "usuario_id", nullable = false, updatable = false)
	private Long usuarioId;

	@Column(name = "inicio_em", nullable = false, updatable = false)
	private Instant inicioEm;

	@Column(name = "inicio_por", nullable = false, updatable = false)
	private Long inicioPor;

	@Column(name = "fim_em")
	private Instant fimEm;

	@Column(name = "fim_por")
	private Long fimPor;

	static Assistente novo(Long turmaId, Long usuarioId, Long autorId, Instant agora) {
		var a = new Assistente();
		a.turmaId = turmaId;
		a.usuarioId = usuarioId;
		a.inicioPor = autorId;
		a.inicioEm = agora;
		return a;
	}

	void encerrar(Long autorId, Instant agora) {
		this.fimPor = autorId;
		this.fimEm = agora;
	}

	public boolean isAtivo() {
		return fimEm == null;
	}
}
