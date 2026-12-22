package volvet.educahub.conteudo.armazenamento;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ArquivoRepository extends JpaRepository<Arquivo, Long> {

	@Query("select coalesce(sum(a.tamanho), 0) from Arquivo a where a.turmaId = :turmaId")
	long usoDaTurma(Long turmaId);

	@Query("select coalesce(sum(a.tamanho), 0) from Arquivo a where a.professorId = :professorId")
	long usoDoProfessor(Long professorId);
}
