package volvet.educahub.notificacao;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface NotificacaoRepository extends JpaRepository<Notificacao, Long> {

	List<Notificacao> findByUsuarioIdOrderByCriadaEmDescIdDesc(Long usuarioId, Pageable pagina);

	long countByUsuarioIdAndLidaEmIsNull(Long usuarioId);

	@Modifying
	@Query("update Notificacao n set n.lidaEm = ?2 where n.usuarioId = ?1 and n.lidaEm is null")
	int lerTodas(Long usuarioId, Instant agora);
}
