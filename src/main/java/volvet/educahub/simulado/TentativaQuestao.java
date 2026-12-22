package volvet.educahub.simulado;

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

/**
 * Cópia da questão como foi apresentada na tentativa (especificação 9.4): enunciado, alternativas na
 * ordem mostrada, índice da correta e a resposta do aluno. Mudanças no banco não alteram esta cópia.
 */
@Getter
@Entity
@Table(name = "tentativa_questao")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TentativaQuestao {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "tentativa_id", nullable = false, updatable = false)
	private Long tentativaId;

	@Column(nullable = false, updatable = false)
	private int ordem;

	@Column(name = "questao_id", updatable = false)
	private Long questaoId;

	@Column(nullable = false, length = 500, updatable = false)
	private String categoria;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10, updatable = false)
	private Dificuldade dificuldade;

	@Column(name = "enunciado_html", nullable = false, updatable = false)
	private String enunciadoHtml;

	@Column(length = 4000, updatable = false)
	private String justificativa;

	@Column(nullable = false, updatable = false)
	private int correta;

	private Integer resposta;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "tentativa_alternativa", joinColumns = @JoinColumn(name = "tentativa_questao_id"))
	@OrderColumn(name = "ordem")
	@Column(name = "texto", nullable = false, length = 1000)
	private List<String> alternativas = new ArrayList<>();

	static TentativaQuestao copiar(Long tentativaId, int ordem, Questao questao, String categoria, List<Alternativa> naOrdem) {
		var tq = new TentativaQuestao();
		tq.tentativaId = tentativaId;
		tq.ordem = ordem;
		tq.questaoId = questao.getId();
		tq.categoria = categoria.length() > 500 ? categoria.substring(0, 500) : categoria;
		tq.dificuldade = questao.getDificuldade();
		tq.enunciadoHtml = questao.getEnunciadoHtml();
		tq.justificativa = questao.getJustificativa();
		for (int i = 0; i < naOrdem.size(); i++) {
			tq.alternativas.add(naOrdem.get(i).getTexto());
			if (naOrdem.get(i).isCorreta()) {
				tq.correta = i;
			}
		}
		return tq;
	}

	void responder(Integer resposta) {
		this.resposta = resposta;
	}

	public boolean isRespondida() {
		return resposta != null;
	}

	public boolean isAcertou() {
		return resposta != null && resposta == correta;
	}

	public String letra(int indice) {
		return String.valueOf((char) ('A' + indice));
	}
}
