package volvet.educahub.forum;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AnaliseOcorrenciaRepository extends JpaRepository<AnaliseOcorrencia, Long> {

	List<AnaliseOcorrencia> findByOcorrenciaIdOrderByAnalisadaEmAsc(Long ocorrenciaId);
}
