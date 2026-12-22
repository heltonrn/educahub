package volvet.educahub.turma;

import java.time.Instant;
import java.util.Set;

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
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.convite.OrigemIngresso;

/**
 * Uma solicitação de matrícula e o que aconteceu com ela. Cada ingresso (inclusive reingresso) é
 * um registro novo; o histórico nunca é sobrescrito.
 */
@Getter
@Entity
@Table(name = "matricula")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Matricula extends EntidadeAuditavel {

	/** Situações que dão acesso à turma (ENCERRADA = só consulta). */
	public static final Set<SituacaoMatricula> COM_ACESSO = Set.of(SituacaoMatricula.APROVADA, SituacaoMatricula.ENCERRADA);

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "turma_id", nullable = false, updatable = false)
	private Long turmaId;

	@Column(name = "usuario_id", nullable = false, updatable = false)
	private Long usuarioId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private SituacaoMatricula situacao;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20, updatable = false)
	private OrigemIngresso origem;

	@Column(name = "solicitada_em", nullable = false, updatable = false)
	private Instant solicitadaEm;

	@Column(name = "decidida_em")
	private Instant decididaEm;

	@Column(name = "decidida_por")
	private Long decididaPor;

	@Column(name = "motivo_recusa", length = 500)
	private String motivoRecusa;

	@Column(name = "finalizada_em")
	private Instant finalizadaEm;

	@Column(name = "finalizada_por")
	private Long finalizadaPor;

	@Enumerated(EnumType.STRING)
	@Column(name = "motivo_saida", length = 30)
	private MotivoSaida motivoSaida;

	@Column(length = 1000)
	private String comentario;

	static Matricula solicitar(Long turmaId, Long usuarioId, OrigemIngresso origem, Instant quando) {
		var matricula = new Matricula();
		matricula.turmaId = turmaId;
		matricula.usuarioId = usuarioId;
		matricula.origem = origem;
		matricula.situacao = SituacaoMatricula.PENDENTE;
		matricula.solicitadaEm = quando;
		return matricula;
	}

	void aprovar(Long por, Instant quando) {
		exigir(SituacaoMatricula.PENDENTE, "Esta solicitação já foi analisada.");
		situacao = SituacaoMatricula.APROVADA;
		decididaPor = por;
		decididaEm = quando;
	}

	void recusar(Long por, Instant quando, String motivo) {
		exigir(SituacaoMatricula.PENDENTE, "Esta solicitação já foi analisada.");
		situacao = SituacaoMatricula.RECUSADA;
		decididaPor = por;
		decididaEm = quando;
		motivoRecusa = motivo;
	}

	void sair(Long por, Instant quando, String justificativa) {
		exigir(SituacaoMatricula.APROVADA, "Você não está matriculado nesta turma.");
		finalizar(SituacaoMatricula.CANCELADA, por, quando, MotivoSaida.SAIDA_VOLUNTARIA, justificativa);
	}

	void desligar(Long por, Instant quando, MotivoSaida motivo, String comentario) {
		exigir(SituacaoMatricula.APROVADA, "Este aluno não está matriculado na turma.");
		finalizar(SituacaoMatricula.DESLIGADA, por, quando, motivo, comentario);
	}

	/** Encerramento da turma: aprovadas viram ENCERRADA (consulta); pendentes são canceladas. */
	void encerrarComTurma(Long por, Instant quando) {
		if (situacao == SituacaoMatricula.APROVADA) {
			finalizar(SituacaoMatricula.ENCERRADA, por, quando, MotivoSaida.TURMA_ENCERRADA, null);
		} else if (situacao == SituacaoMatricula.PENDENTE) {
			finalizar(SituacaoMatricula.CANCELADA, por, quando, MotivoSaida.TURMA_ENCERRADA, null);
		}
	}

	private void finalizar(SituacaoMatricula nova, Long por, Instant quando, MotivoSaida motivo, String texto) {
		situacao = nova;
		finalizadaPor = por;
		finalizadaEm = quando;
		motivoSaida = motivo;
		comentario = texto;
	}

	private void exigir(SituacaoMatricula esperada, String mensagem) {
		if (situacao != esperada) {
			throw new RegraNegocioException(mensagem);
		}
	}
}
