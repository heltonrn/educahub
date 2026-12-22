package volvet.educahub.turma;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MatriculaRepository extends JpaRepository<Matricula, Long> {

	List<Matricula> findByTurmaIdAndSituacaoOrderBySolicitadaEmAsc(Long turmaId, SituacaoMatricula situacao);

	List<Matricula> findByTurmaIdOrderBySolicitadaEmDesc(Long turmaId);

	List<Matricula> findByTurmaIdAndSituacaoIn(Long turmaId, Collection<SituacaoMatricula> situacoes);

	List<Matricula> findByUsuarioIdOrderBySolicitadaEmDesc(Long usuarioId);

	@Query("select m from Matricula m where m.turmaId = :turmaId and m.usuarioId = :usuarioId"
			+ " and m.situacao in (volvet.educahub.turma.SituacaoMatricula.PENDENTE, volvet.educahub.turma.SituacaoMatricula.APROVADA)")
	Optional<Matricula> buscarEmAndamento(Long turmaId, Long usuarioId);

	boolean existsByUsuarioIdAndSituacaoIn(Long usuarioId, Collection<SituacaoMatricula> situacoes);

	boolean existsByTurmaIdAndUsuarioIdAndSituacaoIn(Long turmaId, Long usuarioId, Collection<SituacaoMatricula> situacoes);

	long countByTurmaIdAndSituacao(Long turmaId, SituacaoMatricula situacao);

	@Query("select m from Matricula m where m.situacao = volvet.educahub.turma.SituacaoMatricula.PENDENTE"
			+ " and m.turmaId in (select t.id from Turma t where t.professorId = :professorId) order by m.solicitadaEm")
	List<Matricula> pendentesDoProfessor(Long professorId);
}
