package volvet.educahub.relatorio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

/**
 * Relatório de desempenho da turma (consolidação): por aluno, a maior nota em cada simulado
 * publicado, a média dessas notas, a participação no fórum e a matrícula. Só leitura.
 * A autorização (equipe da turma) é de quem chama.
 */
@Service
@RequiredArgsConstructor
public class DesempenhoService {

	private final JdbcTemplate jdbc;

	public record Coluna(Long simuladoId, String titulo) {
	}

	public record Linha(Long alunoId, String nome, String email, String situacao, Map<Long, BigDecimal> notas,
			int feitos, BigDecimal media, int participacoes, Instant ultimoAcesso) {

		/** Aluno da turma até o fim (aprovado; ou matrícula encerrada junto com a turma). */
		public boolean ativo() {
			return "APROVADA".equals(situacao) || "ENCERRADA".equals(situacao);
		}

		public String getRotuloSituacao() {
			return volvet.educahub.turma.SituacaoMatricula.valueOf(situacao).getRotulo();
		}
	}

	public record Relatorio(List<Coluna> simulados, List<Linha> alunos, BigDecimal mediaTurma, int alunosAtivos) {
	}

	@Transactional(readOnly = true)
	public Relatorio daTurma(Long turmaId) {
		List<Coluna> colunas = jdbc.query(
				"SELECT id, titulo FROM simulado WHERE turma_id = ? AND publicado ORDER BY id",
				(rs, i) -> new Coluna(rs.getLong("id"), rs.getString("titulo")), turmaId);

		Map<Long, Map<Long, BigDecimal>> notas = new HashMap<>();
		jdbc.query("""
				SELECT t.aluno_id, t.simulado_id, max(t.nota) AS melhor
				  FROM tentativa t JOIN simulado s ON s.id = t.simulado_id
				 WHERE s.turma_id = ? AND s.publicado AND t.finalizada_em IS NOT NULL
				 GROUP BY t.aluno_id, t.simulado_id""",
				rs -> {
					notas.computeIfAbsent(rs.getLong("aluno_id"), k -> new HashMap<>())
							.put(rs.getLong("simulado_id"), rs.getBigDecimal("melhor"));
				}, turmaId);

		Map<Long, Integer> participacoes = new HashMap<>();
		jdbc.query("""
				SELECT autor_id, count(*) AS n FROM (
				  SELECT autor_id FROM publicacao WHERE turma_id = ? AND excluida_em IS NULL
				  UNION ALL
				  SELECT c.autor_id FROM comentario c JOIN publicacao p ON p.id = c.publicacao_id
				   WHERE p.turma_id = ? AND c.excluida_em IS NULL) x
				 GROUP BY autor_id""",
				rs -> {
					participacoes.put(rs.getLong("autor_id"), rs.getInt("n"));
				}, turmaId, turmaId);

		// Alunos com a matrícula mais recente na turma (ativos e os que já saíram), equipe fora.
		Map<Long, Linha> linhas = new LinkedHashMap<>();
		jdbc.query("""
				SELECT DISTINCT ON (u.id) u.id, u.nome, u.email, m.situacao, u.ultimo_acesso_em
				  FROM matricula m JOIN usuario u ON u.id = m.usuario_id
				 WHERE m.turma_id = ? AND m.situacao IN ('APROVADA', 'DESLIGADA', 'ENCERRADA')
				   AND u.id NOT IN (SELECT usuario_id FROM turma_assistente WHERE turma_id = ? AND fim_em IS NULL)
				 ORDER BY u.id, m.id DESC""",
				rs -> {
					Long id = rs.getLong("id");
					Map<Long, BigDecimal> doAluno = notas.getOrDefault(id, Map.of());
					BigDecimal media = media(new ArrayList<>(doAluno.values()));
					Timestamp acesso = rs.getTimestamp("ultimo_acesso_em");
					linhas.put(id, new Linha(id, rs.getString("nome"), rs.getString("email"), rs.getString("situacao"),
							doAluno, doAluno.size(), media, participacoes.getOrDefault(id, 0),
							acesso == null ? null : acesso.toInstant()));
				}, turmaId, turmaId);

		List<Linha> ordenadas = linhas.values().stream()
				.sorted((a, b) -> {
					int ativo = Boolean.compare(!a.ativo(), !b.ativo());
					return ativo != 0 ? ativo : a.nome().compareToIgnoreCase(b.nome());
				}).toList();
		List<BigDecimal> medias = ordenadas.stream().filter(Linha::ativo).map(Linha::media)
				.filter(Objects::nonNull).toList();
		int ativos = (int) ordenadas.stream().filter(Linha::ativo).count();
		return new Relatorio(colunas, ordenadas, media(medias), ativos);
	}

	private static BigDecimal media(List<BigDecimal> valores) {
		if (valores.isEmpty()) {
			return null;
		}
		BigDecimal soma = valores.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
		return soma.divide(BigDecimal.valueOf(valores.size()), 1, RoundingMode.HALF_UP);
	}
}
