package volvet.educahub.identidade.usuario;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoricoContaRepository extends JpaRepository<HistoricoConta, Long> {

	List<HistoricoConta> findByUsuarioIdOrderByFeitaEmDescIdDesc(Long usuarioId);
}
