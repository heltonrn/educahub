package volvet.educahub.identidade.convite;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ConviteRepository extends JpaRepository<Convite, Long> {

	Optional<Convite> findByTokenHash(String tokenHash);

	@Query("select c from Convite c where c.email = :email and c.tipo = :tipo and c.turmaId is null"
			+ " and c.usadoEm is null and c.revogadoEm is null")
	Optional<Convite> buscarEmAberto(String email, TipoConvite tipo);

	@Query("select c from Convite c where c.email = :email and c.tipo = volvet.educahub.identidade.convite.TipoConvite.ALUNO and c.turmaId = :turmaId"
			+ " and c.usadoEm is null and c.revogadoEm is null")
	Optional<Convite> buscarAbertoDeAluno(String email, Long turmaId);

	/** Convites de professor e do primeiro ADMIN (os de aluno aparecem na turma). */
	@Query("select c from Convite c where c.tipo <> volvet.educahub.identidade.convite.TipoConvite.ALUNO order by c.criadoEm desc limit 200")
	List<Convite> listarDaPlataforma();

	@Query("select c from Convite c where c.tipo = volvet.educahub.identidade.convite.TipoConvite.ALUNO and c.turmaId = :turmaId order by c.criadoEm desc")
	List<Convite> listarDaTurma(Long turmaId);

	/** Nome da turma do convite (consulta direta, sem depender do módulo de turmas). */
	@Query(value = "select nome from turma where id = :turmaId", nativeQuery = true)
	Optional<String> nomeDaTurma(Long turmaId);

	@Modifying
	@Query("update Convite c set c.revogadoEm = :quando where c.turmaId = :turmaId and c.usadoEm is null and c.revogadoEm is null")
	int revogarAbertosDaTurma(Long turmaId, Instant quando);
}
