package volvet.educahub.simulado;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TentativaRepository extends JpaRepository<Tentativa, Long> {

	List<Tentativa> findBySimuladoIdAndAlunoIdOrderByNumeroAsc(Long simuladoId, Long alunoId);

	List<Tentativa> findBySimuladoIdOrderByAlunoIdAscNumeroAsc(Long simuladoId);

	Optional<Tentativa> findBySimuladoIdAndAlunoIdAndFinalizadaEmIsNull(Long simuladoId, Long alunoId);

	long countBySimuladoIdAndAlunoId(Long simuladoId, Long alunoId);

	boolean existsBySimuladoId(Long simuladoId);

	List<Tentativa> findByAlunoIdAndFinalizadaEmIsNotNullOrderByFinalizadaEmDesc(Long alunoId);
}
