package volvet.educahub.simulado;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TentativaQuestaoRepository extends JpaRepository<TentativaQuestao, Long> {

	List<TentativaQuestao> findByTentativaIdOrderByOrdemAsc(Long tentativaId);
}
