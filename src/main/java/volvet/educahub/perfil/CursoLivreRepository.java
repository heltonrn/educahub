package volvet.educahub.perfil;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CursoLivreRepository extends JpaRepository<CursoLivre, Long> {

	List<CursoLivre> findByUsuarioIdOrderByAnoDescIdDesc(Long usuarioId);

	long countByUsuarioId(Long usuarioId);
}
