package volvet.educahub.simulado;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface QuestaoRepository extends JpaRepository<Questao, Long> {

	List<Questao> findByProfessorIdOrderByIdDesc(Long professorId);

	List<Questao> findByGeralTrueOrderByIdDesc();

	List<Questao> findByGeralFalseOrderByIdDesc();

	/** Questões ativas do professor (e, se pedido, do banco geral) nas categorias e dificuldade indicadas. */
	@Query("select q from Questao q where q.arquivada = false and q.categoriaId in ?2 "
			+ "and (q.professorId = ?1 or (?4 = true and q.geral = true)) "
			+ "and (?3 is null or q.dificuldade = ?3)")
	List<Questao> disponiveis(Long professorId, Collection<Long> categorias, Dificuldade dificuldade, boolean incluirGeral);

	long countByProfessorIdAndArquivadaFalse(Long professorId);

	long countByGeralFalseAndArquivadaFalseAndCuradoria(Curadoria curadoria);

	long countByGeralTrueAndArquivadaFalse();
}
