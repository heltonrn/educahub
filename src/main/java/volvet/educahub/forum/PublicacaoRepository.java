package volvet.educahub.forum;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PublicacaoRepository extends JpaRepository<Publicacao, Long> {

	List<Publicacao> findByTurmaIdAndExcluidaEmIsNull(Long turmaId);

	long countByTurmaIdInAndExcluidaEmIsNullAndCriadoEmAfter(Collection<Long> turmas, Instant desde);
}
