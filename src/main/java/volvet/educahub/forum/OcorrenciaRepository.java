package volvet.educahub.forum;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OcorrenciaRepository extends JpaRepository<Ocorrencia, Long> {

	Optional<Ocorrencia> findByAlvoTipoAndAlvoId(TipoAlvo tipo, Long alvoId);

	List<Ocorrencia> findByTurmaIdOrderByAbertaEmDesc(Long turmaId);

	long countByTurmaIdAndSituacao(Long turmaId, String situacao);
}
