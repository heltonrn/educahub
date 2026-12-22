package volvet.educahub.conteudo;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TopicoRepository extends JpaRepository<Topico, Long> {

	List<Topico> findByTurmaIdOrderByOrdemAscIdAsc(Long turmaId);

	List<Topico> findByTurmaIdAndPublicadoTrueOrderByOrdemAscIdAsc(Long turmaId);

	@Query("select coalesce(max(t.ordem), 0) from Topico t where t.turmaId = :turmaId")
	int maiorOrdem(Long turmaId);

	long countByTurmaId(Long turmaId);
}
