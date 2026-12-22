package volvet.educahub.forum;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DenunciaRepository extends JpaRepository<Denuncia, Long> {

	List<Denuncia> findByOcorrenciaIdOrderByCriadaEmAsc(Long ocorrenciaId);

	boolean existsByOcorrenciaIdAndDenuncianteIdAndCriadaEmGreaterThanEqual(Long ocorrenciaId, Long denuncianteId, Instant desde);
}
