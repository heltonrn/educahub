package volvet.educahub.perfil;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TecnologiaRepository extends JpaRepository<Tecnologia, Long> {

	List<Tecnologia> findBySituacaoOrderByNomeAsc(SituacaoTecnologia situacao);

	List<Tecnologia> findAllByOrderByNomeAsc();

	@Query("select t from Tecnologia t where lower(t.nome) = lower(?1)")
	Optional<Tecnologia> porNome(String nome);

	@Query(value = "SELECT (SELECT count(*) FROM perfil_tecnologia WHERE tecnologia_id = ?1)"
			+ " + (SELECT count(*) FROM perfil_interesse WHERE tecnologia_id = ?1)", nativeQuery = true)
	long usos(Long id);

	long countBySituacao(SituacaoTecnologia situacao);
}
