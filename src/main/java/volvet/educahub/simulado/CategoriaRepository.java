package volvet.educahub.simulado;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

	boolean existsByPaiId(Long paiId);
}
