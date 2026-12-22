package volvet.educahub.turma;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LinkTurmaRepository extends JpaRepository<LinkTurma, Long> {

	Optional<LinkTurma> findByToken(String token);

	Optional<LinkTurma> findByTurmaIdAndRevogadoEmIsNull(Long turmaId);
}
