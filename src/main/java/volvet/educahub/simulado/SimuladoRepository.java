package volvet.educahub.simulado;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SimuladoRepository extends JpaRepository<Simulado, Long> {

	List<Simulado> findByTurmaIdOrderByIdDesc(Long turmaId);

	List<Simulado> findByTurmaIdAndPublicadoTrueOrderByIdDesc(Long turmaId);

	List<Simulado> findByTurmaIdInOrderByIdDesc(Collection<Long> turmaIds);
}
