package volvet.educahub.turma;

import java.time.Clock;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.convite.ConviteService;

/**
 * Cadastro, edição e encerramento de turmas (só o professor responsável) e a checagem de equipe
 * (professor ou assistente), usada no dia a dia da turma.
 */
@Service
@RequiredArgsConstructor
public class TurmaService {

	private final TurmaRepository turmas;
	private final MatriculaRepository matriculas;
	private final LinkTurmaRepository links;
	private final AssistenteRepository assistentes;
	private final ConviteService convites;
	private final Clock clock;

	@Transactional
	public Turma criar(Long professorId, DadosTurma dados) {
		return criar(professorId, TipoTurma.REGULAR, dados);
	}

	@Transactional
	public Turma criar(Long professorId, TipoTurma tipo, DadosTurma dados) {
		return turmas.save(Turma.nova(tipo == null ? TipoTurma.REGULAR : tipo, dados, professorId));
	}

	@Transactional
	public void editar(Long turmaId, Long professorId, DadosTurma dados) {
		Turma turma = ativaDoProfessor(turmaId, professorId);
		turma.aplicar(dados);
		turmas.save(turma);
	}

	@Transactional(readOnly = true)
	public List<Turma> doProfessor(Long professorId) {
		return turmas.findByProfessorIdOrderBySituacaoAscNomeAsc(professorId);
	}

	/** Turma do professor responsável; 404 se não existe, 403 se é de outro professor. */
	@Transactional(readOnly = true)
	public Turma doProfessor(Long turmaId, Long professorId) {
		Turma turma = buscar(turmaId);
		if (!turma.getProfessorId().equals(professorId)) {
			throw new AccessDeniedException("Turma de outro professor");
		}
		return turma;
	}

	/** Como doProfessor, mas exige turma ativa (encerrada não muda mais). */
	@Transactional(readOnly = true)
	public Turma ativaDoProfessor(Long turmaId, Long professorId) {
		Turma turma = doProfessor(turmaId, professorId);
		if (!turma.isAtiva()) {
			throw new RegraNegocioException("A turma está encerrada e não pode mais ser alterada.");
		}
		return turma;
	}

	/**
	 * Turma em que o usuário faz parte da equipe (professor responsável ou assistente ativo): conteúdo,
	 * simulados, matrículas, link e convites. 404 se não existe, 403 se não é da equipe.
	 */
	@Transactional(readOnly = true)
	public Turma daEquipe(Long turmaId, Long usuarioId) {
		Turma turma = buscar(turmaId);
		if (!turma.getProfessorId().equals(usuarioId)
				&& !assistentes.existsByTurmaIdAndUsuarioIdAndFimEmIsNull(turmaId, usuarioId)) {
			throw new AccessDeniedException("Fora da equipe da turma");
		}
		return turma;
	}

	/** Como daEquipe, mas exige turma ativa. */
	@Transactional(readOnly = true)
	public Turma ativaDaEquipe(Long turmaId, Long usuarioId) {
		Turma turma = daEquipe(turmaId, usuarioId);
		if (!turma.isAtiva()) {
			throw new RegraNegocioException("A turma está encerrada e não pode mais ser alterada.");
		}
		return turma;
	}

	/** Usuários que são assistentes ativos da turma. */
	@Transactional(readOnly = true)
	public List<Long> idsAssistentes(Long turmaId) {
		return assistentes.findByTurmaIdAndFimEmIsNullOrderByInicioEmAsc(turmaId).stream().map(Assistente::getUsuarioId).toList();
	}

	@Transactional(readOnly = true)
	public boolean ehAssistente(Long turmaId, Long usuarioId) {
		return assistentes.existsByTurmaIdAndUsuarioIdAndFimEmIsNull(turmaId, usuarioId);
	}

	/** Turmas em que o usuário é assistente (ativas primeiro). */
	@Transactional(readOnly = true)
	public List<Turma> comoAssistente(Long usuarioId) {
		return assistentes.turmasDoAssistente(usuarioId);
	}

	@Transactional(readOnly = true)
	public boolean temAcessoDeAssistente(Long usuarioId) {
		return assistentes.existsByUsuarioIdAndFimEmIsNull(usuarioId);
	}

	/** Só o responsável escolhe quais eventos geram e-mail aos alunos. */
	@Transactional
	public void definirPreferencias(Long turmaId, Long professorId, PreferenciasEmail preferencias) {
		Turma turma = doProfessor(turmaId, professorId);
		turma.definirPreferencias(preferencias);
		turmas.save(turma);
	}

	@Transactional(readOnly = true)
	public Turma buscar(Long turmaId) {
		return turmas.findById(turmaId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}

	/**
	 * Encerramento definitivo (especificação 6.3). Para confirmar, o professor digita o nome da turma.
	 * Efeitos: matrículas aprovadas viram ENCERRADA (alunos mantêm consulta), pendentes são
	 * canceladas, o link e os convites em aberto deixam de valer.
	 */
	@Transactional
	public void encerrar(Long turmaId, Long professorId, String confirmacaoNome) {
		Turma turma = ativaDoProfessor(turmaId, professorId);
		if (!normalizar(turma.getNome()).equals(normalizar(confirmacaoNome))) {
			throw new RegraNegocioException("Para encerrar, digite o nome da turma exatamente como aparece.");
		}
		var agora = clock.instant();
		turma.encerrar(professorId, agora);
		turmas.save(turma);
		var afetadas = matriculas.findByTurmaIdAndSituacaoIn(turmaId,
				List.of(SituacaoMatricula.PENDENTE, SituacaoMatricula.APROVADA));
		afetadas.forEach(m -> m.encerrarComTurma(professorId, agora));
		matriculas.saveAll(afetadas);
		links.findByTurmaIdAndRevogadoEmIsNull(turmaId).ifPresent(link -> {
			link.revogar(agora);
			links.save(link);
		});
		convites.revogarConvitesDaTurma(turmaId);
	}

	private static String normalizar(String texto) {
		return texto == null ? "" : texto.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
	}
}
