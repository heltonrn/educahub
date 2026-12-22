package volvet.educahub.forum;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ComentarioRepository extends JpaRepository<Comentario, Long> {

	List<Comentario> findByPublicacaoIdOrderByCriadoEmAscIdAsc(Long publicacaoId);

	/** Comentários visíveis por publicação (para o contador da linha do tempo). */
	@Query("select c.publicacaoId, count(c) from Comentario c where c.publicacaoId in ?1 and c.excluidaEm is null group by c.publicacaoId")
	List<Object[]> contarPorPublicacao(Collection<Long> publicacoes);
}
