package volvet.educahub.forum;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.notificacao.AvisosTurma;
import volvet.educahub.notificacao.TipoNotificacao;
import volvet.educahub.turma.Matricula;
import volvet.educahub.turma.MatriculaRepository;
import volvet.educahub.turma.MatriculaService;
import volvet.educahub.turma.MotivoSaida;
import volvet.educahub.turma.Turma;

/**
 * Denúncias e moderação do fórum (especificação 10.7). Denúncias do mesmo conteúdo formam uma ocorrência;
 * nova denúncia reabre a ocorrência analisada. Decisão manual da equipe; o denunciado não é avisado da denúncia.
 */
@Service
@RequiredArgsConstructor
public class ModeracaoService {

	private final ForumService forum;
	private final PublicacaoRepository publicacoes;
	private final ComentarioRepository comentarios;
	private final OcorrenciaRepository ocorrencias;
	private final DenunciaRepository denuncias;
	private final AnaliseOcorrenciaRepository analises;
	private final MatriculaRepository matriculasRepo;
	private final MatriculaService matriculas;
	private final AvisosTurma avisos;
	private final Clock clock;

	public record LinhaDenuncia(Denuncia denuncia, String denunciante) {
	}

	public record LinhaAnalise(AnaliseOcorrencia analise, String por) {
	}

	/** O que a equipe vê de uma ocorrência. conteudoRemovido: já não aparece no fórum. */
	public record Detalhe(Ocorrencia ocorrencia, String autor, String titulo, String texto, Long publicacaoId,
			boolean conteudoRemovido, boolean autorEhAluno, List<LinhaDenuncia> denuncias, List<LinhaAnalise> analises) {
	}

	@Transactional
	public void denunciar(Long turmaId, TipoAlvo tipo, Long alvoId, Long usuarioId, MotivoDenuncia motivo, String descricao) {
		ForumService.Acesso acesso = forum.acesso(turmaId, usuarioId);
		if (!acesso.podeEscrever()) {
			throw new RegraNegocioException("A turma foi encerrada: o fórum fica só para leitura.");
		}
		if (acesso.equipe()) {
			throw new RegraNegocioException("A equipe modera direto: edite ou exclua o conteúdo, se for o caso.");
		}
		if (motivo == null) {
			throw new RegraNegocioException("Escolha o motivo da denúncia.");
		}
		String desc = descricao == null || descricao.isBlank() ? null : descricao.strip();
		if (desc != null && desc.length() > 1000) {
			throw new RegraNegocioException("A descrição pode ter até 1000 caracteres.");
		}
		Long autor = tipo == TipoAlvo.PUBLICACAO ? forum.publicacaoVisivel(turmaId, alvoId).getAutorId()
				: forum.comentarioDaTurma(turmaId, alvoId).getAutorId();
		if (autor.equals(usuarioId)) {
			throw new RegraNegocioException("Você não pode denunciar o próprio conteúdo.");
		}
		var agora = clock.instant();
		Ocorrencia ocorrencia = ocorrencias.findByAlvoTipoAndAlvoId(tipo, alvoId)
				.orElseGet(() -> ocorrencias.save(Ocorrencia.nova(turmaId, tipo, alvoId, autor, agora)));
		if (ocorrencia.isAberta()
				&& denuncias.existsByOcorrenciaIdAndDenuncianteIdAndCriadaEmGreaterThanEqual(ocorrencia.getId(), usuarioId, ocorrencia.getAbertaEm())) {
			throw new RegraNegocioException("Você já denunciou este conteúdo. A equipe da turma vai analisar.");
		}
		boolean eraNova = ocorrencia.isAberta() && denuncias.findByOcorrenciaIdOrderByCriadaEmAsc(ocorrencia.getId()).isEmpty();
		boolean reaberta = !ocorrencia.isAberta();
		ocorrencia.reabrir(agora);
		denuncias.save(Denuncia.nova(ocorrencia.getId(), usuarioId, motivo, desc, agora));
		if (eraNova || reaberta) {
			avisos.paraEquipe(acesso.turma(), TipoNotificacao.DENUNCIA,
					reaberta ? "Denúncia Reaberta no Fórum" : "Nova Denúncia no Fórum",
					"Motivo: " + motivo.getRotulo() + ". Analise na moderação da turma.",
					"/turmas/" + turmaId + "/forum/moderacao", null);
		}
	}

	@Transactional(readOnly = true)
	public List<Detalhe> ocorrencias(Long turmaId, Long usuarioId, boolean abertas) {
		ForumService.Acesso acesso = equipe(turmaId, usuarioId);
		List<Detalhe> lista = new ArrayList<>();
		for (Ocorrencia o : ocorrencias.findByTurmaIdOrderByAbertaEmDesc(turmaId)) {
			if (o.isAberta() == abertas) {
				lista.add(detalhar(acesso.turma(), o));
			}
		}
		return lista;
	}

	@Transactional(readOnly = true)
	public long abertas(Long turmaId) {
		return ocorrencias.countByTurmaIdAndSituacao(turmaId, Ocorrencia.ABERTA);
	}

	/** Decide a ocorrência: remover (ou não) o conteúdo e, se for aluno, desligar ou bloquear. */
	@Transactional
	public void analisar(Long turmaId, Long ocorrenciaId, Long usuarioId, boolean removerConteudo, AcaoAutor acao,
			String comentario) {
		ForumService.Acesso acesso = equipe(turmaId, usuarioId);
		if (!acesso.podeEscrever()) {
			throw new RegraNegocioException("A turma foi encerrada.");
		}
		Ocorrencia o = ocorrencias.findById(ocorrenciaId).filter(x -> x.getTurmaId().equals(turmaId))
				.orElseThrow(() -> new RegraNegocioException("Ocorrência não encontrada."));
		if (!o.isAberta()) {
			throw new RegraNegocioException("Esta ocorrência já foi analisada.");
		}
		AcaoAutor a = acao == null ? AcaoAutor.NENHUMA : acao;
		String obs = comentario == null || comentario.isBlank() ? null : comentario.strip();
		if (obs != null && obs.length() > 1000) {
			throw new RegraNegocioException("O comentário pode ter até 1000 caracteres.");
		}
		Turma turma = acesso.turma();
		if (a != AcaoAutor.NENHUMA) {
			if (avisos.ehDaEquipe(turma, o.getAutorConteudoId())) {
				throw new RegraNegocioException("O autor faz parte da equipe da turma: não dá para desligar nem bloquear.");
			}
			if (a == AcaoAutor.BLOQUEAR && !turma.isComplementar()) {
				throw new RegraNegocioException("Bloqueio só existe em turma complementar. Em turma regular, use desligar.");
			}
		}
		boolean removeu = false;
		if (removerConteudo) {
			removeu = remover(turma, o, usuarioId);
		}
		if (a == AcaoAutor.DESLIGAR) {
			Matricula m = matriculasRepo.buscarEmAndamento(turmaId, o.getAutorConteudoId())
					.orElseThrow(() -> new RegraNegocioException("O autor não está mais matriculado na turma."));
			matriculas.desligar(m.getId(), usuarioId, MotivoSaida.DECISAO_PROFESSOR,
					"Moderação do fórum" + (obs == null ? "." : ": " + obs));
		} else if (a == AcaoAutor.BLOQUEAR) {
			matriculas.bloquear(turmaId, o.getAutorConteudoId(), usuarioId, "Moderação do fórum" + (obs == null ? "." : ": " + obs));
		}
		analises.save(AnaliseOcorrencia.nova(o.getId(), removeu, a, obs, usuarioId, clock.instant()));
		o.concluir();
	}

	private boolean remover(Turma turma, Ocorrencia o, Long por) {
		if (o.getAlvoTipo() == TipoAlvo.PUBLICACAO) {
			Publicacao p = publicacoes.findById(o.getAlvoId()).orElseThrow();
			if (p.isExcluida()) {
				return false;
			}
			forum.removerPublicacao(turma, p, por);
		} else {
			Comentario c = comentarios.findById(o.getAlvoId()).orElseThrow();
			if (c.isExcluida()) {
				return false;
			}
			forum.removerComentario(turma, c, por);
		}
		return true;
	}

	private ForumService.Acesso equipe(Long turmaId, Long usuarioId) {
		ForumService.Acesso acesso = forum.acesso(turmaId, usuarioId);
		if (!acesso.equipe()) {
			throw new AccessDeniedException("Moderação é da equipe da turma");
		}
		return acesso;
	}

	private Detalhe detalhar(Turma turma, Ocorrencia o) {
		List<Denuncia> ds = denuncias.findByOcorrenciaIdOrderByCriadaEmAsc(o.getId());
		List<AnaliseOcorrencia> as = analises.findByOcorrenciaIdOrderByAnalisadaEmAsc(o.getId());
		Set<Long> ids = new HashSet<>();
		ids.add(o.getAutorConteudoId());
		ds.forEach(d -> ids.add(d.getDenuncianteId()));
		as.forEach(a -> ids.add(a.getAnalisadaPor()));
		Map<Long, String> nomes = forum.nomes(ids);
		String titulo;
		String texto;
		Long publicacaoId;
		boolean removido;
		if (o.getAlvoTipo() == TipoAlvo.PUBLICACAO) {
			Publicacao p = publicacoes.findById(o.getAlvoId()).orElseThrow();
			titulo = p.getTitulo();
			texto = p.getTexto();
			publicacaoId = p.getId();
			removido = p.isExcluida();
		} else {
			Comentario c = comentarios.findById(o.getAlvoId()).orElseThrow();
			Publicacao p = publicacoes.findById(c.getPublicacaoId()).orElseThrow();
			titulo = "Comentário em \"" + p.getTitulo() + "\"";
			texto = c.getTexto();
			publicacaoId = p.getId();
			removido = c.isExcluida() || p.isExcluida();
		}
		boolean aluno = !avisos.ehDaEquipe(turma, o.getAutorConteudoId());
		return new Detalhe(o, nomes.get(o.getAutorConteudoId()), titulo, texto, publicacaoId, removido, aluno,
				ds.stream().map(d -> new LinhaDenuncia(d, nomes.get(d.getDenuncianteId()))).toList(),
				as.stream().map(a -> new LinhaAnalise(a, nomes.get(a.getAnalisadaPor()))).toList());
	}
}
