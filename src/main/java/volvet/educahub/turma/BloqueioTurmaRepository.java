package volvet.educahub.turma;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BloqueioTurmaRepository extends JpaRepository<BloqueioTurma, Long> {

	boolean existsByTurmaIdAndUsuarioIdAndRemovidoEmIsNull(Long turmaId, Long usuarioId);

	Optional<BloqueioTurma> findByIdAndTurmaIdAndRemovidoEmIsNull(Long id, Long turmaId);

	List<BloqueioTurma> findByTurmaIdAndRemovidoEmIsNullOrderByCriadoEmDesc(Long turmaId);
}
