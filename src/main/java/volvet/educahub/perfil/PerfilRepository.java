package volvet.educahub.perfil;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PerfilRepository extends JpaRepository<Perfil, Long> {

	List<Perfil> findByUsuarioIdIn(Collection<Long> ids);
}
