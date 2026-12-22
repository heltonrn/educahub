package volvet.educahub.conteudo;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MaterialRepository extends JpaRepository<Material, Long> {

	List<Material> findByTurmaIdOrderByOrdemAscIdAsc(Long turmaId);

	List<Material> findByTopicoIdOrderByOrdemAscIdAsc(Long topicoId);

	@Query("select coalesce(max(m.ordem), 0) from Material m where m.topicoId = :topicoId")
	int maiorOrdem(Long topicoId);

	long countByTopicoId(Long topicoId);

	long countByTurmaIdAndPublicadoTrue(Long turmaId);

	/** Materiais das turmas, mais recentes primeiro. Para alunos, só o publicado em tópico publicado. */
	@Query("""
			select m from Material m
			where m.turmaId in :turmaIds
			  and (:todos = true or (m.publicado = true
			       and exists (select 1 from Topico t where t.id = m.topicoId and t.publicado = true)))
			order by coalesce(m.publicadoEm, m.criadoEm) desc, m.id desc""")
	List<Material> recentes(java.util.Collection<Long> turmaIds, boolean todos, org.springframework.data.domain.Pageable limite);
}
