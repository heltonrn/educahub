package volvet.educahub.perfil;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ExperienciaRepository extends JpaRepository<Experiencia, Long> {

	/** Atuais primeiro, depois da mais recente para a mais antiga. */
	@Query("SELECT e FROM Experiencia e WHERE e.usuarioId = :usuarioId ORDER BY e.fim DESC NULLS FIRST, e.inicio DESC, e.id DESC")
	List<Experiencia> doUsuario(Long usuarioId);

	long countByUsuarioId(Long usuarioId);
}
