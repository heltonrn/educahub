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

/** Decisão da equipe sobre uma ocorrência (cada análise fica no histórico). */
@Getter
@Entity
@Table(name = "analise_ocorrencia")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AnaliseOcorrencia {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "ocorrencia_id", nullable = false, updatable = false)
	private Long ocorrenciaId;

	@Column(name = "removeu_conteudo", nullable = false, updatable = false)
	private boolean removeuConteudo;

	@Enumerated(EnumType.STRING)
	@Column(name = "acao_autor", nullable = false, length = 15, updatable = false)
	private AcaoAutor acaoAutor;

	@Column(length = 1000, updatable = false)
	private String comentario;

	@Column(name = "analisada_em", nullable = false, updatable = false)
	private Instant analisadaEm;

	@Column(name = "analisada_por", nullable = false, updatable = false)
	private Long analisadaPor;

	static AnaliseOcorrencia nova(Long ocorrenciaId, boolean removeu, AcaoAutor acao, String comentario, Long por, Instant agora) {
		var a = new AnaliseOcorrencia();
		a.ocorrenciaId = ocorrenciaId;
		a.removeuConteudo = removeu;
		a.acaoAutor = acao;
		a.comentario = comentario;
		a.analisadaPor = por;
		a.analisadaEm = agora;
		return a;
	}
}
