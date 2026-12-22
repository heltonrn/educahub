package volvet.educahub.simulado;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jsoup.Jsoup;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

/** Resultados de um simulado para o professor: nota por aluno e percentual de acerto por questão. */
@Service
@RequiredArgsConstructor
public class ResultadoService {

	private static final int RESUMO = 140;

	private final JdbcTemplate jdbc;

	/** Um aluno da turma (ou que fez tentativa) e o seu desempenho. Vale a maior nota. */
	public record LinhaAluno(Long alunoId, String nome, String email, int finalizadas, boolean emAndamento,
			BigDecimal melhor, BigDecimal ultima, Instant ultimaEm) {
	}

	/** Uma questão e quantos acertaram, considerando as tentativas finalizadas. */
	public record LinhaQuestao(Long questaoId, String resumo, String categoria, Dificuldade dificuldade, int respostas,
			int acertos) {
		public int getPercentual() {
			return respostas == 0 ? 0 : Math.round(acertos * 100f / respostas);
		}
	}

	public record Resumo(int alunos, int fizeram, BigDecimal media) {
	}

	@Transactional(readOnly = true)
	public List<LinhaAluno> porAluno(Long turmaId, Long simuladoId) {
		return jdbc.query("""
				SELECT u.id, u.nome, u.email,
				       count(t.id) FILTER (WHERE t.finalizada_em IS NOT NULL) AS finalizadas,
				       coalesce(bool_or(t.id IS NOT NULL AND t.finalizada_em IS NULL), false) AS em_andamento,
				       max(t.nota) AS melhor,
				       (SELECT t2.nota FROM tentativa t2 WHERE t2.simulado_id = ? AND t2.aluno_id = u.id
				          AND t2.finalizada_em IS NOT NULL ORDER BY t2.finalizada_em DESC LIMIT 1) AS ultima,
				       max(t.finalizada_em) AS ultima_em
				  FROM usuario u
				  LEFT JOIN tentativa t ON t.aluno_id = u.id AND t.simulado_id = ?
				 WHERE u.id IN (SELECT usuario_id FROM matricula WHERE turma_id = ? AND situacao IN ('APROVADA', 'ENCERRADA'))
				    OR u.id IN (SELECT aluno_id FROM tentativa WHERE simulado_id = ?)
				 GROUP BY u.id, u.nome, u.email
				 ORDER BY lower(u.nome)""",
				(rs, i) -> {
					Timestamp em = rs.getTimestamp("ultima_em");
					return new LinhaAluno(rs.getLong("id"), rs.getString("nome"), rs.getString("email"),
							rs.getInt("finalizadas"), rs.getBoolean("em_andamento"), rs.getBigDecimal("melhor"),
							rs.getBigDecimal("ultima"), em == null ? null : em.toInstant());
				}, simuladoId, simuladoId, turmaId, simuladoId);
	}

	@Transactional(readOnly = true)
	public List<LinhaQuestao> porQuestao(Long simuladoId) {
		return jdbc.query("""
				SELECT tq.questao_id,
				       (array_agg(tq.enunciado_html ORDER BY tq.id DESC))[1] AS enunciado,
				       (array_agg(tq.categoria ORDER BY tq.id DESC))[1] AS categoria,
				       (array_agg(tq.dificuldade ORDER BY tq.id DESC))[1] AS dificuldade,
				       count(*) AS respostas,
				       count(*) FILTER (WHERE tq.resposta = tq.correta) AS acertos
				  FROM tentativa_questao tq
				  JOIN tentativa t ON t.id = tq.tentativa_id
				 WHERE t.simulado_id = ? AND t.finalizada_em IS NOT NULL
				 GROUP BY tq.questao_id
				 ORDER BY count(*) FILTER (WHERE tq.resposta = tq.correta)::numeric / count(*), tq.questao_id""",
				(rs, i) -> new LinhaQuestao((Long) rs.getObject("questao_id"), resumir(rs.getString("enunciado")),
						rs.getString("categoria"), Dificuldade.valueOf(rs.getString("dificuldade")),
						rs.getInt("respostas"), rs.getInt("acertos")),
				simuladoId);
	}

	/** Tentativas finalizadas por simulado (para as listas do professor). */
	@Transactional(readOnly = true)
	public Map<Long, Integer> tentativasPorSimulado(Collection<Long> simuladoIds) {
		Map<Long, Integer> mapa = new HashMap<>();
		simuladoIds.forEach(id -> mapa.put(id, 0));
		if (simuladoIds.isEmpty()) {
			return mapa;
		}
		String marcadores = String.join(",", simuladoIds.stream().map(id -> "?").toList());
		jdbc.query("SELECT simulado_id, count(*) FROM tentativa WHERE finalizada_em IS NOT NULL AND simulado_id IN ("
				+ marcadores + ") GROUP BY simulado_id",
				rs -> { mapa.put(rs.getLong(1), rs.getInt(2)); }, simuladoIds.toArray());
		return mapa;
	}

	/** Média das maiores notas de quem finalizou ao menos uma tentativa. */
	public static Resumo resumo(List<LinhaAluno> linhas) {
		List<BigDecimal> notas = linhas.stream().map(LinhaAluno::melhor).filter(Objects::nonNull).toList();
		BigDecimal media = notas.isEmpty() ? null
				: notas.stream().reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(notas.size()), 1, RoundingMode.HALF_UP);
		return new Resumo(linhas.size(), notas.size(), media);
	}

	static String resumir(String html) {
		String texto = html == null ? "" : Jsoup.parse(html).text().strip();
		return texto.length() <= RESUMO ? texto : texto.substring(0, RESUMO - 1).strip() + "…";
	}
}
