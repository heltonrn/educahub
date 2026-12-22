package volvet.educahub.turma;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.notificacao.AvisosTurma;
import volvet.educahub.notificacao.TipoNotificacao;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.convite.ConviteAlunoAceito;
import volvet.educahub.identidade.convite.OrigemIngresso;
import volvet.educahub.identidade.usuario.Usuario;
import volvet.educahub.identidade.usuario.UsuarioRepository;
import volvet.educahub.turma.EventosTurma.MatriculaDecidida;
import volvet.educahub.turma.EventosTurma.SaidaVoluntaria;

/**
 * Solicitações e matrículas (especificação 7.2 a 7.6). Turma regular: todo ingresso depende de
 * aprovação da equipe. Turma complementar: o ingresso é aprovado na hora, a saída é livre e a equipe
 * pode bloquear o aluno.
 */
@Service
@RequiredArgsConstructor
public class MatriculaService {

	static final int JUSTIFICATIVA_MINIMA = 10;

	private final MatriculaRepository matriculas;
	private final TurmaService turmas;
	private final LinkTurmaService links;
	private final BloqueioTurmaRepository bloqueios;
	private final UsuarioRepository usuarios;
	private final ApplicationEventPublisher eventos;
	private final AvisosTurma avisos;
	private final Clock clock;

	/** Cria a solicitação pendente. Reingresso é permitido: gera um registro novo. */
	@Transactional
	public Matricula solicitar(Long turmaId, Long usuarioId, OrigemIngresso origem) {
		Turma turma = turmas.buscar(turmaId);
		if (!turma.isAtiva()) {
			throw new RegraNegocioException("Esta turma foi encerrada e não aceita novas matrículas.");
		}
		if (turma.getProfessorId().equals(usuarioId)) {
			throw new RegraNegocioException("Você é o professor desta turma.");
		}
		if (turma.isComplementar() && bloqueios.existsByTurmaIdAndUsuarioIdAndRemovidoEmIsNull(turmaId, usuarioId)) {
			throw new RegraNegocioException("Você não pode ingressar nesta turma. Se achar que é um engano, fale com o professor.");
		}
		matriculas.buscarEmAndamento(turmaId, usuarioId).ifPresent(m -> {
			throw new RegraNegocioException(m.getSituacao() == SituacaoMatricula.PENDENTE
					? "Você já tem uma solicitação pendente nesta turma."
					: "Você já participa desta turma.");
		});
		Matricula nova = Matricula.solicitar(turmaId, usuarioId, origem, clock.instant());
		if (turma.isComplementar()) {
			// Turma complementar: ingresso automático (especificação 7.3). Quem decide é o próprio aluno.
			nova.aprovar(usuarioId, clock.instant());
		}
		Matricula matricula = matriculas.save(nova);
		if (origem == OrigemIngresso.LINK) {
			links.registrarUso(turmaId);
		}
		if (!turma.isComplementar()) {
			String nome = usuarios.findById(usuarioId).map(Usuario::getNome).orElse("Alguém");
			avisos.paraEquipe(turma, TipoNotificacao.SOLICITACAO_MATRICULA, "Nova Solicitação de Matrícula",
					nome + " pediu para entrar em " + turma.getNome() + ".", "/professor/turmas/" + turmaId + "#solicitacoes", null);
		}
		return matricula;
	}

	/** Aceite de convite de aluno (mesma transação: se falhar, o aceite é desfeito). */
	@EventListener
	public void aoAceitarConvite(ConviteAlunoAceito evento) {
		solicitar(evento.turmaId(), evento.usuarioId(), evento.origem());
	}

	@Transactional
	public void aprovar(Long matriculaId, Long professorId) {
		Matricula matricula = doProfessor(matriculaId, professorId);
		matricula.aprovar(professorId, clock.instant());
		matriculas.save(matricula);
		avisarDecisao(matricula, true, null);
	}

	@Transactional
	public void recusar(Long matriculaId, Long professorId, String motivo) {
		String motivoLimpo = motivo == null || motivo.isBlank() ? null : motivo.strip();
		if (motivoLimpo != null && motivoLimpo.length() > 500) {
			throw new RegraNegocioException("O motivo pode ter até 500 caracteres.");
		}
		Matricula matricula = doProfessor(matriculaId, professorId);
		matricula.recusar(professorId, clock.instant(), motivoLimpo);
		matriculas.save(matricula);
		avisarDecisao(matricula, false, motivoLimpo);
	}

	/** Aprova todas as pendentes da turma. Devolve quantas foram aprovadas. */
	@Transactional
	public int aprovarTodas(Long turmaId, Long professorId) {
		turmas.ativaDaEquipe(turmaId, professorId);
		var pendentes = matriculas.findByTurmaIdAndSituacaoOrderBySolicitadaEmAsc(turmaId, SituacaoMatricula.PENDENTE);
		var agora = clock.instant();
		for (Matricula matricula : pendentes) {
			matricula.aprovar(professorId, agora);
			avisarDecisao(matricula, true, null);
		}
		matriculas.saveAll(pendentes);
		return pendentes.size();
	}

	@Transactional
	public void desligar(Long matriculaId, Long professorId, MotivoSaida motivo, String comentario) {
		if (motivo == null || !MotivoSaida.deDesligamento().contains(motivo)) {
			throw new RegraNegocioException("Escolha o motivo do desligamento.");
		}
		String texto = comentario == null || comentario.isBlank() ? null : comentario.strip();
		if (texto != null && texto.length() > 1000) {
			throw new RegraNegocioException("O comentário pode ter até 1000 caracteres.");
		}
		Matricula matricula = doProfessor(matriculaId, professorId);
		matricula.desligar(professorId, clock.instant(), motivo, texto);
		matriculas.save(matricula);
	}

	/**
	 * Saída voluntária, imediata. Turma regular: justificativa obrigatória e o professor é avisado por
	 * e-mail. Turma complementar: saída livre, justificativa opcional e sem e-mail.
	 */
	@Transactional
	public void sair(Long turmaId, Long usuarioId, String justificativa) {
		Turma turma = turmas.buscar(turmaId);
		String texto = justificativa == null ? "" : justificativa.strip();
		if (!turma.isComplementar() && texto.length() < JUSTIFICATIVA_MINIMA) {
			throw new RegraNegocioException("Escreva uma justificativa com pelo menos " + JUSTIFICATIVA_MINIMA + " caracteres.");
		}
		if (texto.length() > 1000) {
			throw new RegraNegocioException("A justificativa pode ter até 1000 caracteres.");
		}
		if (!turma.isAtiva()) {
			throw new RegraNegocioException("A turma foi encerrada.");
		}
		Matricula matricula = matriculas.buscarEmAndamento(turmaId, usuarioId)
				.orElseThrow(() -> new RegraNegocioException("Você não está matriculado nesta turma."));
		matricula.sair(usuarioId, clock.instant(), texto.isEmpty() ? null : texto);
		matriculas.save(matricula);
		if (turma.isComplementar()) {
			return;
		}
		Usuario professor = usuarios.findById(turma.getProfessorId()).orElseThrow();
		Usuario aluno = usuarios.findById(usuarioId).orElseThrow();
		eventos.publishEvent(new SaidaVoluntaria(professor.getEmail(), professor.getNome(), aluno.getNome(),
				turma.getNome(), texto));
	}

	// ---------- Bloqueio (só turma complementar) ----------

	/** Bloqueia o ingresso de um aluno na turma complementar. Se ele estiver matriculado, é desligado. */
	@Transactional
	public void bloquear(Long turmaId, Long alunoId, Long autorId, String motivo) {
		Turma turma = turmas.ativaDaEquipe(turmaId, autorId);
		if (!turma.isComplementar()) {
			throw new RegraNegocioException("Bloqueio só existe em turma complementar.");
		}
		if (alunoId.equals(turma.getProfessorId()) || turmas.ehAssistente(turmaId, alunoId)) {
			throw new RegraNegocioException("Não é possível bloquear alguém da equipe da turma.");
		}
		String texto = motivo == null || motivo.isBlank() ? null : motivo.strip();
		if (texto != null && texto.length() > 500) {
			throw new RegraNegocioException("O motivo pode ter até 500 caracteres.");
		}
		if (bloqueios.existsByTurmaIdAndUsuarioIdAndRemovidoEmIsNull(turmaId, alunoId)) {
			throw new RegraNegocioException("Este aluno já está bloqueado.");
		}
		var agora = clock.instant();
		matriculas.buscarEmAndamento(turmaId, alunoId).ifPresent(m -> {
			if (m.getSituacao() == SituacaoMatricula.APROVADA) {
				m.desligar(autorId, agora, MotivoSaida.BLOQUEIO, texto);
			} else {
				m.recusar(autorId, agora, texto);
			}
			matriculas.save(m);
		});
		bloqueios.save(BloqueioTurma.novo(turmaId, alunoId, texto, autorId, agora));
	}

	@Transactional
	public void desbloquear(Long turmaId, Long bloqueioId, Long autorId) {
		turmas.ativaDaEquipe(turmaId, autorId);
		BloqueioTurma bloqueio = bloqueios.findByIdAndTurmaIdAndRemovidoEmIsNull(bloqueioId, turmaId)
				.orElseThrow(() -> new RegraNegocioException("Bloqueio não encontrado."));
		bloqueio.remover(autorId, clock.instant());
		bloqueios.save(bloqueio);
	}

	/** Bloqueios em vigor na turma, com nome e e-mail. */
	@Transactional(readOnly = true)
	public List<LinhaBloqueio> bloqueados(Long turmaId) {
		var lista = bloqueios.findByTurmaIdAndRemovidoEmIsNullOrderByCriadoEmDesc(turmaId);
		Map<Long, Usuario> porId = usuarios.findAllById(lista.stream().map(BloqueioTurma::getUsuarioId).toList())
				.stream().collect(Collectors.toMap(Usuario::getId, Function.identity()));
		return lista.stream().map(b -> new LinhaBloqueio(b, porId.get(b.getUsuarioId()).getNome(),
				porId.get(b.getUsuarioId()).getEmail())).toList();
	}

	public record LinhaBloqueio(BloqueioTurma bloqueio, String nome, String email) {
	}

	@Transactional(readOnly = true)
	public boolean bloqueado(Long turmaId, Long usuarioId) {
		return bloqueios.existsByTurmaIdAndUsuarioIdAndRemovidoEmIsNull(turmaId, usuarioId);
	}

	@Transactional(readOnly = true)
	public List<LinhaMatricula> daTurma(Long turmaId, SituacaoMatricula situacao) {
		return comAlunos(matriculas.findByTurmaIdAndSituacaoOrderBySolicitadaEmAsc(turmaId, situacao));
	}

	@Transactional(readOnly = true)
	public List<LinhaMatricula> historicoDaTurma(Long turmaId) {
		return comAlunos(matriculas.findByTurmaIdOrderBySolicitadaEmDesc(turmaId));
	}

	@Transactional(readOnly = true)
	public List<LinhaMatricula> pendentesDoProfessor(Long professorId) {
		return comAlunos(matriculas.pendentesDoProfessor(professorId));
	}

	@Transactional(readOnly = true)
	public long contar(Long turmaId, SituacaoMatricula situacao) {
		return matriculas.countByTurmaIdAndSituacao(turmaId, situacao);
	}

	@Transactional(readOnly = true)
	public List<Matricula> doAluno(Long usuarioId) {
		return matriculas.findByUsuarioIdOrderBySolicitadaEmDesc(usuarioId);
	}

	/** O usuário tem acesso de aluno a alguma turma? (perfil "Aluno" no seletor) */
	@Transactional(readOnly = true)
	public boolean temAcessoDeAluno(Long usuarioId) {
		return matriculas.existsByUsuarioIdAndSituacaoIn(usuarioId, Matricula.COM_ACESSO);
	}

	@Transactional(readOnly = true)
	public boolean temAcesso(Long turmaId, Long usuarioId) {
		return matriculas.existsByTurmaIdAndUsuarioIdAndSituacaoIn(turmaId, usuarioId, Matricula.COM_ACESSO);
	}

	@Transactional(readOnly = true)
	public boolean temMatriculaEmAndamento(Long turmaId, Long usuarioId) {
		return matriculas.buscarEmAndamento(turmaId, usuarioId).isPresent();
	}

	private Matricula doProfessor(Long matriculaId, Long professorId) {
		Matricula matricula = matriculas.findById(matriculaId)
				.orElseThrow(() -> new RegraNegocioException("Matrícula não encontrada."));
		turmas.ativaDaEquipe(matricula.getTurmaId(), professorId);
		return matricula;
	}

	private void avisarDecisao(Matricula matricula, boolean aprovada, String motivo) {
		Usuario aluno = usuarios.findById(matricula.getUsuarioId()).orElseThrow();
		Turma turma = turmas.buscar(matricula.getTurmaId());
		eventos.publishEvent(new MatriculaDecidida(aluno.getEmail(), aluno.getNome(), turma.getNome(), aprovada, motivo));
		// O e-mail acima é obrigatório; o sino só repete o aviso dentro da plataforma.
		avisos.paraUsuario(aluno.getId(), turma, TipoNotificacao.MATRICULA_DECIDIDA,
				aprovada ? "Matrícula Aprovada" : "Matrícula Recusada",
				aprovada ? "Você já pode acessar a turma." : (motivo == null ? "O professor não informou um motivo." : "Motivo: " + motivo),
				aprovada ? "/aluno/turmas/" + turma.getId() : "/aluno/turmas", false);
	}

	private List<LinhaMatricula> comAlunos(List<Matricula> lista) {
		Map<Long, Usuario> porId = usuarios.findAllById(lista.stream().map(Matricula::getUsuarioId).distinct().toList())
				.stream().collect(Collectors.toMap(Usuario::getId, Function.identity()));
		return lista.stream().map(m -> {
			Usuario u = porId.get(m.getUsuarioId());
			return new LinhaMatricula(m, u == null ? "?" : u.getNome(), u == null ? "?" : u.getEmail());
		}).toList();
	}
}
