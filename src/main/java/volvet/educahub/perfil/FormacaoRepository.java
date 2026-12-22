package volvet.educahub.perfil;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FormacaoRepository extends JpaRepository<Formacao, Long> {

	List<Formacao> findByUsuarioIdOrderByAnoInicioDescIdDesc(Long usuarioId);

	long countByUsuarioId(Long usuarioId);
}
