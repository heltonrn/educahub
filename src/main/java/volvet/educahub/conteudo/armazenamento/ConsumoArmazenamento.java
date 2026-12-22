package volvet.educahub.conteudo.armazenamento;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

/** Consulta de consumo para o ADMIN. */
@Service
@RequiredArgsConstructor
public class ConsumoArmazenamento {

	private final JdbcTemplate jdbc;

	public record Total(long bytes, long arquivos) {
	}

	public record PorProfessor(String nome, String email, long bytes, long arquivos) {
	}

	public record PorTurma(String turma, String professor, long bytes, long arquivos) {
	}

	@Transactional(readOnly = true)
	public Total total() {
		return jdbc.queryForObject("SELECT coalesce(sum(tamanho), 0), count(*) FROM arquivo",
				(rs, i) -> new Total(rs.getLong(1), rs.getLong(2)));
	}

	@Transactional(readOnly = true)
	public List<PorProfessor> porProfessor() {
		return jdbc.query("""
				SELECT u.nome, u.email, sum(a.tamanho) AS bytes, count(*) AS qtd
				FROM arquivo a JOIN usuario u ON u.id = a.professor_id
				GROUP BY u.id, u.nome, u.email ORDER BY bytes DESC LIMIT 50""",
				(rs, i) -> new PorProfessor(rs.getString(1), rs.getString(2), rs.getLong(3), rs.getLong(4)));
	}

	@Transactional(readOnly = true)
	public List<PorTurma> porTurma() {
		return jdbc.query("""
				SELECT t.nome, u.nome, sum(a.tamanho) AS bytes, count(*) AS qtd
				FROM arquivo a JOIN turma t ON t.id = a.turma_id JOIN usuario u ON u.id = t.professor_id
				GROUP BY t.id, t.nome, u.nome ORDER BY bytes DESC LIMIT 50""",
				(rs, i) -> new PorTurma(rs.getString(1), rs.getString(2), rs.getLong(3), rs.getLong(4)));
	}
}
