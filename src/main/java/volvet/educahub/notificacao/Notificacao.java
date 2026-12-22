package volvet.educahub.notificacao;

import java.time.Instant;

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

/** Um aviso na caixa de notificações de um usuário. */
@Getter
@Entity
@Table(name = "notificacao")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notificacao {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "usuario_id", nullable = false, updatable = false)
	private Long usuarioId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30, updatable = false)
	private TipoNotificacao tipo;

	@Column(name = "turma_id", updatable = false)
	private Long turmaId;

	@Column(nullable = false, length = 200, updatable = false)
	private String titulo;

	@Column(length = 500, updatable = false)
	private String texto;

	@Column(length = 300, updatable = false)
	private String link;

	@Column(name = "criada_em", nullable = false, updatable = false)
	private Instant criadaEm;

	@Column(name = "lida_em")
	private Instant lidaEm;

	static Notificacao nova(Long usuarioId, TipoNotificacao tipo, Long turmaId, String titulo, String texto, String link,
			Instant agora) {
		var n = new Notificacao();
		n.usuarioId = usuarioId;
		n.tipo = tipo;
		n.turmaId = turmaId;
		n.titulo = corta(titulo, 200);
		n.texto = corta(texto, 500);
		n.link = link;
		n.criadaEm = agora;
		return n;
	}

	void ler(Instant agora) {
		if (lidaEm == null) {
			lidaEm = agora;
		}
	}

	public boolean isLida() {
		return lidaEm != null;
	}

	private static String corta(String valor, int max) {
		if (valor == null) {
			return null;
		}
		return valor.length() <= max ? valor : valor.substring(0, max - 1) + "…";
	}
}
