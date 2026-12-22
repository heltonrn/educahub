package volvet.educahub.turma;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

/** Dados de turma para os dashboards (professor, assistente e aluno). */
@Service
@RequiredArgsConstructor
public class PainelTurmas {

	private final TurmaService turmas;
	private final MatriculaService matriculas;
	private final MatriculaRepository repositorio;

	public record TurmaResumo(Turma turma, long alunos, long pendentes) {
	}

	public record ResumoProfessor(List<TurmaResumo> turmas, long turmasAtivas, long totalAlunos, long totalPendentes) {
	}

	@Transactional(readOnly = true)
	public ResumoProfessor professor(Long professorId) {
		List<TurmaResumo> lista = turmas.doProfessor(professorId).stream()
				.map(t -> new TurmaResumo(t, matriculas.contar(t.getId(), SituacaoMatricula.APROVADA),
						matriculas.contar(t.getId(), SituacaoMatricula.PENDENTE)))
				.toList();
		List<TurmaResumo> ativas = lista.stream().filter(r -> r.turma().isAtiva()).toList();
		return new ResumoProfessor(ativas, ativas.size(), ativas.stream().mapToLong(TurmaResumo::alunos).sum(),
				ativas.stream().mapToLong(TurmaResumo::pendentes).sum());
	}

	/** Turmas em que o usuário é assistente ativo (ativas e encerradas). */
	@Transactional(readOnly = true)
	public List<TurmaResumo> assistente(Long usuarioId) {
		return turmas.comoAssistente(usuarioId).stream()
				.map(t -> new TurmaResumo(t, matriculas.contar(t.getId(), SituacaoMatricula.APROVADA),
						matriculas.contar(t.getId(), SituacaoMatricula.PENDENTE)))
				.toList();
	}

	/** Turmas a que o aluno tem acesso (aprovadas e de turmas encerradas). */
	@Transactional(readOnly = true)
	public List<Turma> doAluno(Long usuarioId) {
		return repositorio.findByUsuarioIdOrderBySolicitadaEmDesc(usuarioId).stream()
				.filter(m -> Matricula.COM_ACESSO.contains(m.getSituacao()))
				.map(m -> turmas.buscar(m.getTurmaId()))
				.distinct()
				.toList();
	}
}
