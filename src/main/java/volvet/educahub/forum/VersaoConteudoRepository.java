package volvet.educahub.forum;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface VersaoConteudoRepository extends JpaRepository<VersaoConteudo, Long> {

	List<VersaoConteudo> findByAlvoTipoAndAlvoIdOrderBySubstituidaEmAsc(TipoAlvo tipo, Long alvoId);
}
