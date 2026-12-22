package volvet.educahub.notificacao;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.identidade.usuario.Usuario;
import volvet.educahub.identidade.usuario.UsuarioRepository;
import volvet.educahub.turma.AssistenteRepository;
import volvet.educahub.turma.Matricula;
import volvet.educahub.turma.MatriculaRepository;
import volvet.educahub.turma.PreferenciasEmail;
import volvet.educahub.turma.SituacaoMatricula;
import volvet.educahub.turma.Turma;

/**
 * Avisos de turma (Fase 7): sempre no sino; por e-mail só quando a turma liga o evento (alunos) ou quando
 * a comunicação é obrigatória. Alunos são os de matrícula aprovada que não fazem parte da equipe.
 */
@Service
@RequiredArgsConstructor
public class AvisosTurma {

	private final NotificacaoService notificacoes;
	private final MatriculaRepository matriculas;
	private final AssistenteRepository assistentes;
	private final UsuarioRepository usuarios;
	private final ApplicationEventPublisher eventos;

	/** Destinatário de e-mail (nome para a saudação). */
	public record Destinatario(String email, String nome) {
		@Override
		public String toString() {
			return "Destinatario[oculto]";
		}
	}

	/** Pedido de e-mail de aviso, enviado depois do commit (EmailsAviso). */
	public record EmailAviso(List<Destinatario> destinatarios, String assunto, String texto, String link) {
		@Override
		public String toString() {
			return "EmailAviso[" + assunto + ", " + destinatarios.size() + " destinatário(s)]";
		}
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void paraAlunos(Turma turma, PreferenciasEmail.Evento evento, TipoNotificacao tipo, String titulo, String texto,
			String link, Long exceto) {
		Set<Long> equipe = equipe(turma);
		List<Long> alunos = new ArrayList<>();
		for (Matricula m : matriculas.findByTurmaIdAndSituacaoIn(turma.getId(), Set.of(SituacaoMatricula.APROVADA))) {
			if (!equipe.contains(m.getUsuarioId()) && !m.getUsuarioId().equals(exceto)) {
				alunos.add(m.getUsuarioId());
			}
		}
		notificacoes.registrar(alunos, tipo, turma.getId(), titulo, texto, link);
		if (evento != null && turma.getPreferenciasEmail().ligado(evento)) {
			email(alunos, titulo + " · " + turma.getNome(), texto, link);
		}
	}

	/** Professor responsável e assistentes ativos (só no sino). */
	@Transactional(propagation = Propagation.MANDATORY)
	public void paraEquipe(Turma turma, TipoNotificacao tipo, String titulo, String texto, String link, Long exceto) {
		List<Long> destino = equipe(turma).stream().filter(id -> !id.equals(exceto)).toList();
		notificacoes.registrar(destino, tipo, turma.getId(), titulo, texto, link);
	}

	/** Um usuário; com e-mail se pedido (comunicação obrigatória ou evento ligado pela turma). */
	@Transactional(propagation = Propagation.MANDATORY)
	public void paraUsuario(Long usuarioId, Turma turma, TipoNotificacao tipo, String titulo, String texto, String link,
			boolean comEmail) {
		notificacoes.registrar(List.of(usuarioId), tipo, turma == null ? null : turma.getId(), titulo, texto, link);
		if (comEmail) {
			email(List.of(usuarioId), titulo + (turma == null ? "" : " · " + turma.getNome()), texto, link);
		}
	}

	public boolean ehDaEquipe(Turma turma, Long usuarioId) {
		return equipe(turma).contains(usuarioId);
	}

	private Set<Long> equipe(Turma turma) {
		Set<Long> ids = new HashSet<>();
		ids.add(turma.getProfessorId());
		assistentes.findByTurmaIdAndFimEmIsNullOrderByInicioEmAsc(turma.getId()).forEach(a -> ids.add(a.getUsuarioId()));
		return ids;
	}

	private void email(Collection<Long> ids, String assunto, String texto, String link) {
		if (ids.isEmpty()) {
			return;
		}
		List<Destinatario> lista = usuarios.findAllById(ids).stream().filter(Usuario::isAtivo)
				.map(u -> new Destinatario(u.getEmail(), u.getNome())).toList();
		if (!lista.isEmpty()) {
			eventos.publishEvent(new EmailAviso(lista, assunto, texto, link));
		}
	}
}
