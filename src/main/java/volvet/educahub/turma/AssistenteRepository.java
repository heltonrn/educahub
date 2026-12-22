package volvet.educahub.turma;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AssistenteRepository extends JpaRepository<Assistente, Long> {

	boolean existsByTurmaIdAndUsuarioIdAndFimEmIsNull(Long turmaId, Long usuarioId);

	Optional<Assistente> findByTurmaIdAndUsuarioIdAndFimEmIsNull(Long turmaId, Long usuarioId);

	List<Assistente> findByTurmaIdOrderByInicioEmDesc(Long turmaId);

	List<Assistente> findByTurmaIdAndFimEmIsNullOrderByInicioEmAsc(Long turmaId);

	boolean existsByUsuarioIdAndFimEmIsNull(Long usuarioId);

	@Query("select t from Turma t where t.id in (select a.turmaId from Assistente a where a.usuarioId = ?1 and a.fimEm is null) "
			+ "order by t.situacao asc, t.nome asc")
	List<Turma> turmasDoAssistente(Long usuarioId);
}
