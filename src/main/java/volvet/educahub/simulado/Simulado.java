package volvet.educahub.simulado;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import volvet.educahub.compartilhado.auditoria.EntidadeAuditavel;

/** Simulado de uma turma. Nasce como rascunho; o aluno só vê depois de publicado. */
@Getter
@Entity
@Table(name = "simulado")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Simulado extends EntidadeAuditavel {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "turma_id", nullable = false, updatable = false)
	private Long turmaId;

	@Column(nullable = false, length = 150)
	private String titulo;

	@Column(length = 2000)
	private String instrucoes;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private ModoSimulado modo;

	/** Nulo = ilimitadas. */
	@Column(name = "max_tentativas")
	private Integer maxTentativas;

	@Column(name = "embaralhar_questoes", nullable = false)
	private boolean embaralharQuestoes;

	@Column(name = "embaralhar_alternativas", nullable = false)
	private boolean embaralharAlternativas;

	/** Só no modo regra: o sorteio usa também o banco geral. */
	@Column(name = "usar_banco_geral", nullable = false)
	private boolean usarBancoGeral;

	@Column(name = "encerra_em")
	private Instant encerraEm;

	@Column(nullable = false)
	private boolean publicado;

	@Column(name = "publicado_em")
	private Instant publicadoEm;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "simulado_questao", joinColumns = @JoinColumn(name = "simulado_id"))
	@OrderColumn(name = "ordem")
	@Column(name = "questao_id", nullable = false)
	private List<Long> questaoIds = new ArrayList<>();

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "simulado_regra", joinColumns = @JoinColumn(name = "simulado_id"))
	@OrderColumn(name = "ordem")
	private List<ItemRegra> regras = new ArrayList<>();

	static Simulado novo(Long turmaId, DadosSimulado dados) {
		var simulado = new Simulado();
		simulado.turmaId = turmaId;
		simulado.modo = dados.modo();
		simulado.alterar(dados);
		return simulado;
	}

	void alterar(DadosSimulado dados) {
		this.titulo = dados.titulo();
		this.instrucoes = dados.instrucoes();
		this.maxTentativas = dados.maxTentativas();
		this.embaralharQuestoes = dados.embaralharQuestoes();
		this.embaralharAlternativas = dados.embaralharAlternativas();
		this.encerraEm = dados.encerraEm();
		this.usarBancoGeral = dados.usarBancoGeral();
	}

	void trocarModo(ModoSimulado modo) {
		this.modo = modo;
	}

	void publicar(boolean publicar, Instant quando) {
		if (publicar && !this.publicado) {
			this.publicadoEm = quando;
		}
		this.publicado = publicar;
	}

	public boolean isPrazoEncerrado(Instant agora) {
		return encerraEm != null && !agora.isBefore(encerraEm);
	}

	/** Rótulo da situação para as listas: Rascunho, Aberto ou Encerrado (prazo vencido). */
	public String situacao(Instant agora) {
		return !publicado ? "Rascunho" : isPrazoEncerrado(agora) ? "Encerrado" : "Aberto";
	}

	/** Classe visual da situação (mesmas cores das outras listas). */
	public String classeSituacao(Instant agora) {
		return !publicado ? "situacao-PENDENTE" : isPrazoEncerrado(agora) ? "situacao-VENCIDO" : "situacao-ACEITO";
	}

	/** Total de questões de cada tentativa. */
	public int getTotalQuestoes() {
		return modo == ModoSimulado.MANUAL ? questaoIds.size() : regras.stream().mapToInt(ItemRegra::getQuantidade).sum();
	}

	public String getTentativasTexto() {
		return maxTentativas == null ? "Ilimitadas" : maxTentativas == 1 ? "1 tentativa" : maxTentativas + " tentativas";
	}
}
