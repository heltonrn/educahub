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

/** Questão de múltipla escolha (uma alternativa correta), do banco de um professor ou do banco geral. */
@Getter
@Entity
@Table(name = "questao")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Questao extends EntidadeAuditavel {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** Dono da questão; nulo nas questões do banco geral. */
	@Column(name = "professor_id", updatable = false)
	private Long professorId;

	@Column(nullable = false, updatable = false)
	private boolean geral;

	@Column(name = "origem_questao_id", updatable = false)
	private Long origemQuestaoId;

	@Column(name = "origem_professor_id", updatable = false)
	private Long origemProfessorId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 15)
	private Curadoria curadoria = Curadoria.NAO_REVISADA;

	@Column(name = "curadoria_em")
	private Instant curadoriaEm;

	@Column(name = "curadoria_por")
	private Long curadoriaPor;

	@Column(name = "categoria_id", nullable = false)
	private Long categoriaId;

	@Column(name = "enunciado_html", nullable = false)
	private String enunciadoHtml;

	@Column(length = 4000)
	private String justificativa;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private Dificuldade dificuldade;

	@Column(nullable = false)
	private boolean arquivada;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "questao_alternativa", joinColumns = @JoinColumn(name = "questao_id"))
	@OrderColumn(name = "ordem")
	private List<Alternativa> alternativas = new ArrayList<>();

	static Questao nova(Long professorId, DadosQuestao dados) {
		var questao = new Questao();
		questao.professorId = professorId;
		questao.alterar(dados);
		return questao;
	}

	/** Questão criada direto no banco geral pelo ADMIN. */
	static Questao doBancoGeral(DadosQuestao dados) {
		var questao = new Questao();
		questao.geral = true;
		questao.alterar(dados);
		return questao;
	}

	/** Cópia independente desta questão para o banco geral, com a origem registrada. */
	Questao copiarParaGeral() {
		var copia = new Questao();
		copia.geral = true;
		copia.origemQuestaoId = id;
		copia.origemProfessorId = professorId;
		copia.categoriaId = categoriaId;
		copia.dificuldade = dificuldade;
		copia.enunciadoHtml = enunciadoHtml;
		copia.justificativa = justificativa;
		for (Alternativa a : alternativas) {
			copia.alternativas.add(new Alternativa(a.getTexto(), a.isCorreta()));
		}
		return copia;
	}

	void marcarCuradoria(Curadoria nova, Long adminId, Instant quando) {
		this.curadoria = nova;
		this.curadoriaPor = nova == Curadoria.NAO_REVISADA ? null : adminId;
		this.curadoriaEm = nova == Curadoria.NAO_REVISADA ? null : quando;
	}

	void alterar(DadosQuestao dados) {
		this.categoriaId = dados.categoriaId();
		this.dificuldade = dados.dificuldade();
		this.enunciadoHtml = dados.enunciadoHtml();
		this.justificativa = dados.justificativa();
		this.alternativas.clear();
		for (int i = 0; i < dados.alternativas().size(); i++) {
			this.alternativas.add(new Alternativa(dados.alternativas().get(i), i == dados.correta()));
		}
	}

	void arquivar(boolean arquivar) {
		this.arquivada = arquivar;
	}

	public int getIndiceCorreta() {
		for (int i = 0; i < alternativas.size(); i++) {
			if (alternativas.get(i).isCorreta()) {
				return i;
			}
		}
		return -1;
	}

	public String letra(int indice) {
		return String.valueOf((char) ('A' + indice));
	}
}
