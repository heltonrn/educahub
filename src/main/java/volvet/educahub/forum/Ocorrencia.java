package volvet.educahub.forum;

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

/** Ocorrência de moderação: agrupa as denúncias de um mesmo conteúdo. */
@Getter
@Entity
@Table(name = "ocorrencia")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Ocorrencia {

	public static final String ABERTA = "ABERTA";
	public static final String ANALISADA = "ANALISADA";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "turma_id", nullable = false, updatable = false)
	private Long turmaId;

	@Enumerated(EnumType.STRING)
	@Column(name = "alvo_tipo", nullable = false, length = 15, updatable = false)
	private TipoAlvo alvoTipo;

	@Column(name = "alvo_id", nullable = false, updatable = false)
	private Long alvoId;

	@Column(name = "autor_conteudo_id", nullable = false, updatable = false)
	private Long autorConteudoId;

	@Column(nullable = false, length = 15)
	private String situacao;

	@Column(name = "aberta_em", nullable = false)
	private Instant abertaEm;

	static Ocorrencia nova(Long turmaId, TipoAlvo tipo, Long alvoId, Long autorId, Instant agora) {
		var o = new Ocorrencia();
		o.turmaId = turmaId;
		o.alvoTipo = tipo;
		o.alvoId = alvoId;
		o.autorConteudoId = autorId;
		o.situacao = ABERTA;
		o.abertaEm = agora;
		return o;
	}

	/** Nova denúncia em conteúdo já analisado: reabre, mantendo o histórico. */
	void reabrir(Instant agora) {
		if (!isAberta()) {
			situacao = ABERTA;
			abertaEm = agora;
		}
	}

	void concluir() {
		situacao = ANALISADA;
	}

	public boolean isAberta() {
		return ABERTA.equals(situacao);
	}
}
