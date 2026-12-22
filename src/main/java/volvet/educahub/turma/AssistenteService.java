package volvet.educahub.turma;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.notificacao.AvisosTurma;
import volvet.educahub.notificacao.TipoNotificacao;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.Email;
import volvet.educahub.identidade.usuario.Usuario;
import volvet.educahub.identidade.usuario.UsuarioRepository;

/**
 * Assistentes da turma (especificação 6.4 a 6.6). Só o professor responsável adiciona e remove. O
 * assistente pode ser outro professor, um aluno promovido (que continua aluno) ou qualquer pessoa com conta.
 */
@Service
@RequiredArgsConstructor
public class AssistenteService {

	private final AssistenteRepository assistentes;
	private final TurmaService turmas;
	private final MatriculaRepository matriculas;
	private final UsuarioRepository usuarios;
	private final AvisosTurma avisos;
	private final Clock clock;

	public record LinhaAssistente(Assistente assistente, String nome, String email, String inicioPor, String fimPor) {
	}

	/** Adiciona pelo e-mail de uma conta que já existe. */
	@Transactional
	public Assistente adicionarPorEmail(Long turmaId, Long professorId, String email) {
		turmas.ativaDoProfessor(turmaId, professorId);
		String normalizado = Email.normalizar(email);
		if (!Email.valido(normalizado)) {
			throw new RegraNegocioException("Informe um e-mail válido.");
		}
		Usuario usuario = usuarios.findByEmail(normalizado).orElseThrow(() -> new RegraNegocioException(
				"Não há conta com este e-mail. Por enquanto, o assistente precisa já ter conta no EducaHub."));
		return adicionar(turmaId, professorId, usuario.getId());
	}

	/** Promove um aluno matriculado da turma. Ele continua aluno (especificação 6.6). */
	@Transactional
	public Assistente promover(Long turmaId, Long professorId, Long matriculaId) {
		turmas.ativaDoProfessor(turmaId, professorId);
		Matricula matricula = matriculas.findById(matriculaId)
				.filter(m -> m.getTurmaId().equals(turmaId) && m.getSituacao() == SituacaoMatricula.APROVADA)
				.orElseThrow(() -> new RegraNegocioException("Este aluno não está matriculado na turma."));
		return adicionar(turmaId, professorId, matricula.getUsuarioId());
	}

	private Assistente adicionar(Long turmaId, Long professorId, Long usuarioId) {
		if (usuarioId.equals(professorId)) {
			throw new RegraNegocioException("Você já é o professor responsável desta turma.");
		}
		if (assistentes.existsByTurmaIdAndUsuarioIdAndFimEmIsNull(turmaId, usuarioId)) {
			throw new RegraNegocioException("Esta pessoa já é assistente da turma.");
		}
		Assistente novo = assistentes.save(Assistente.novo(turmaId, usuarioId, professorId, clock.instant()));
		Turma turma = turmas.buscar(turmaId);
		// Convite de assistente é comunicação obrigatória: vai por e-mail também.
		avisos.paraUsuario(usuarioId, turma, TipoNotificacao.NOVO_ASSISTENTE, "Você Agora É Assistente",
				"Você passou a ajudar o professor na turma " + turma.getNome() + ". Escolha o perfil \"Assistente\" no topo da tela para ver as turmas.",
				"/professor/turmas/" + turmaId, true);
		return novo;
	}

	/** Remove o papel de assistente (reversão). Se a pessoa também é aluna, continua aluna. */
	@Transactional
	public void remover(Long turmaId, Long professorId, Long assistenteId) {
		turmas.doProfessor(turmaId, professorId);
		Assistente assistente = assistentes.findById(assistenteId)
				.filter(a -> a.getTurmaId().equals(turmaId) && a.isAtivo())
				.orElseThrow(() -> new RegraNegocioException("Assistente não encontrado."));
		assistente.encerrar(professorId, clock.instant());
		assistentes.save(assistente);
	}

	@Transactional(readOnly = true)
	public List<LinhaAssistente> ativos(Long turmaId) {
		return comNomes(assistentes.findByTurmaIdAndFimEmIsNullOrderByInicioEmAsc(turmaId));
	}

	/** Todos os vínculos, inclusive encerrados (histórico de papéis). */
	@Transactional(readOnly = true)
	public List<LinhaAssistente> historico(Long turmaId) {
		return comNomes(assistentes.findByTurmaIdOrderByInicioEmDesc(turmaId));
	}

	private List<LinhaAssistente> comNomes(List<Assistente> lista) {
		var ids = lista.stream().flatMap(a -> Stream.of(a.getUsuarioId(), a.getInicioPor(), a.getFimPor()))
				.filter(Objects::nonNull).distinct().toList();
		Map<Long, Usuario> porId = usuarios.findAllById(ids).stream()
				.collect(Collectors.toMap(Usuario::getId, Function.identity()));
		return lista.stream().map(a -> new LinhaAssistente(a, nome(porId, a.getUsuarioId()),
				porId.containsKey(a.getUsuarioId()) ? porId.get(a.getUsuarioId()).getEmail() : "?",
				nome(porId, a.getInicioPor()), a.getFimPor() == null ? null : nome(porId, a.getFimPor()))).toList();
	}

	private static String nome(Map<Long, Usuario> porId, Long id) {
		Usuario u = porId.get(id);
		return u == null ? "?" : u.getNome();
	}
}
