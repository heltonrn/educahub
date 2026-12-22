package volvet.educahub.turma;

import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.TokenSeguro;

/** Link compartilhado da turma: 7 dias, limite de usos opcional, revogável, regenerável. */
@Service
@RequiredArgsConstructor
public class LinkTurmaService {

	public static final Duration VALIDADE = Duration.ofDays(7);
	private static final int LIMITE_MAXIMO = 1000;

	private final LinkTurmaRepository links;
	private final TurmaService turmas;
	private final Clock clock;

	/** Link válido e turma ativa, para a página pública do link. */
	public record LinkValido(LinkTurma link, Turma turma) {
	}

	@Transactional(readOnly = true)
	public Optional<LinkTurma> vigente(Long turmaId) {
		return links.findByTurmaIdAndRevogadoEmIsNull(turmaId);
	}

	/** Gera um link novo; o anterior (se houver) deixa de valer. */
	@Transactional
	public LinkTurma gerar(Long turmaId, Long professorId, Integer limiteUsos) {
		turmas.ativaDaEquipe(turmaId, professorId);
		if (limiteUsos != null && (limiteUsos < 1 || limiteUsos > LIMITE_MAXIMO)) {
			throw new RegraNegocioException("O limite de usos deve ficar entre 1 e " + LIMITE_MAXIMO + ", ou em branco para sem limite.");
		}
		revogarVigente(turmaId);
		return links.save(LinkTurma.novo(turmaId, TokenSeguro.gerar(), clock.instant().plus(VALIDADE), limiteUsos));
	}

	@Transactional
	public void revogar(Long turmaId, Long professorId) {
		turmas.daEquipe(turmaId, professorId);
		revogarVigente(turmaId);
	}

	@Transactional(readOnly = true)
	public Optional<LinkValido> resolver(String token) {
		if (!TokenSeguro.formatoValido(token)) {
			return Optional.empty();
		}
		return links.findByToken(token)
				.filter(link -> link.valido(clock.instant()))
				.map(link -> new LinkValido(link, turmas.buscar(link.getTurmaId())))
				.filter(valido -> valido.turma().isAtiva());
	}

	/** Conta um uso do link vigente da turma (chamado quando o link gera uma solicitação). */
	@Transactional
	public void registrarUso(Long turmaId) {
		vigente(turmaId).ifPresent(link -> {
			link.registrarUso();
			links.save(link);
		});
	}

	private void revogarVigente(Long turmaId) {
		links.findByTurmaIdAndRevogadoEmIsNull(turmaId).ifPresent(link -> {
			link.revogar(clock.instant());
			links.saveAndFlush(link);
		});
	}
}
