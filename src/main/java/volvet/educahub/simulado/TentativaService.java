package volvet.educahub.simulado;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.turma.MatriculaService;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/**
 * Simulados do ponto de vista do aluno: iniciar, responder (salvo a cada clique), finalizar e ver o
 * resultado. Tentativa vencida (prazo ou turma encerrada) é finalizada com o que foi respondido.
 */
@Service
@RequiredArgsConstructor
public class TentativaService {

	private final SimuladoRepository simulados;
	private final TentativaRepository tentativas;
	private final TentativaQuestaoRepository questoesDaTentativa;
	private final QuestaoService questoes;
	private final CategoriaService categorias;
	private final TurmaService turmas;
	private final MatriculaService matriculas;
	private final Sorteio sorteio;
	private final Clock clock;

	/** Situação de um simulado publicado para o aluno. */
	public record SituacaoAluno(Simulado simulado, List<Tentativa> tentativas, Tentativa emAndamento,
			BigDecimal melhorNota, String impedimento) {
		public boolean isPodeIniciar() {
			return emAndamento == null && impedimento == null;
		}

		public long getFinalizadas() {
			return tentativas.stream().filter(Tentativa::isFinalizada).count();
		}
	}

	/** Tentativa com as suas questões (cópia), na ordem apresentada. */
	public record TentativaCompleta(Tentativa tentativa, Simulado simulado, Turma turma, List<TentativaQuestao> questoes) {
		public long getRespondidas() {
			return questoes.stream().filter(TentativaQuestao::isRespondida).count();
		}
	}

	// ---------- Leitura ----------

	/** Simulados publicados da turma, com a situação do aluno em cada um. */
	@Transactional
	public List<SituacaoAluno> daTurma(Long turmaId, Long alunoId) {
		exigirAcesso(turmaId, alunoId);
		Turma turma = turmas.buscar(turmaId);
		List<SituacaoAluno> lista = new ArrayList<>();
		for (Simulado simulado : simulados.findByTurmaIdAndPublicadoTrueOrderByIdDesc(turmaId)) {
			lista.add(situacao(simulado, turma, alunoId));
		}
		return lista;
	}

	@Transactional
	public SituacaoAluno situacao(Long turmaId, Long simuladoId, Long alunoId) {
		exigirAcesso(turmaId, alunoId);
		Simulado simulado = publicadoDaTurma(turmaId, simuladoId);
		return situacao(simulado, turmas.buscar(turmaId), alunoId);
	}

	private SituacaoAluno situacao(Simulado simulado, Turma turma, Long alunoId) {
		Optional<Tentativa> aberta = tentativas.findBySimuladoIdAndAlunoIdAndFinalizadaEmIsNull(simulado.getId(), alunoId);
		aberta.ifPresent(t -> fecharSeVencida(t, simulado, turma));
		List<Tentativa> todas = tentativas.findBySimuladoIdAndAlunoIdOrderByNumeroAsc(simulado.getId(), alunoId);
		Tentativa emAndamento = todas.stream().filter(t -> !t.isFinalizada()).findFirst().orElse(null);
		BigDecimal melhor = todas.stream().filter(Tentativa::isFinalizada).map(Tentativa::getNota)
				.max(Comparator.naturalOrder()).orElse(null);
		return new SituacaoAluno(simulado, todas, emAndamento, melhor, impedimento(simulado, turma, todas.size()));
	}

	private String impedimento(Simulado simulado, Turma turma, int feitas) {
		if (!turma.isAtiva()) {
			return "A turma foi encerrada. Você ainda pode consultar os resultados.";
		}
		if (simulado.isPrazoEncerrado(clock.instant())) {
			return "O prazo do simulado terminou.";
		}
		if (simulado.getMaxTentativas() != null && feitas >= simulado.getMaxTentativas()) {
			return "Você já usou todas as tentativas.";
		}
		return null;
	}

	@Transactional
	public TentativaCompleta tentativa(Long tentativaId, Long alunoId) {
		Tentativa tentativa = doAluno(tentativaId, alunoId);
		Simulado simulado = simulados.findById(tentativa.getSimuladoId()).orElseThrow();
		Turma turma = turmas.buscar(simulado.getTurmaId());
		fecharSeVencida(tentativa, simulado, turma);
		return new TentativaCompleta(tentativa, simulado, turma, questoesDaTentativa.findByTentativaIdOrderByOrdemAsc(tentativaId));
	}

	/** Uma tentativa finalizada do aluno, com o simulado e a turma (para "Meus Resultados"). */
	public record ResultadoAluno(Tentativa tentativa, Simulado simulado, Turma turma) {
	}

	@Transactional(readOnly = true)
	public List<ResultadoAluno> resultadosDoAluno(Long alunoId) {
		Map<Long, Simulado> cacheSimulados = new HashMap<>();
		Map<Long, Turma> cacheTurmas = new HashMap<>();
		List<ResultadoAluno> lista = new ArrayList<>();
		for (Tentativa t : tentativas.findByAlunoIdAndFinalizadaEmIsNotNullOrderByFinalizadaEmDesc(alunoId)) {
			Simulado simulado = cacheSimulados.computeIfAbsent(t.getSimuladoId(), id -> simulados.findById(id).orElseThrow());
			Turma turma = cacheTurmas.computeIfAbsent(simulado.getTurmaId(), turmas::buscar);
			lista.add(new ResultadoAluno(t, simulado, turma));
		}
		return lista;
	}

	// ---------- Ações ----------

	/** Inicia uma tentativa (ou devolve a que está em andamento). */
	@Transactional
	public Tentativa iniciar(Long turmaId, Long simuladoId, Long alunoId) {
		exigirAcesso(turmaId, alunoId);
		Simulado simulado = publicadoDaTurma(turmaId, simuladoId);
		Turma turma = turmas.buscar(turmaId);
		SituacaoAluno situacao = situacao(simulado, turma, alunoId);
		if (situacao.emAndamento() != null) {
			return situacao.emAndamento();
		}
		if (situacao.impedimento() != null) {
			throw new RegraNegocioException(situacao.impedimento());
		}
		Random acaso = new Random();
		List<Questao> escolhidas = escolher(simulado, turma.getProfessorId(), acaso);
		if (simulado.isEmbaralharQuestoes()) {
			Collections.shuffle(escolhidas, acaso);
		}
		Tentativa tentativa = tentativas.save(Tentativa.nova(simulado.getId(), alunoId, situacao.tentativas().size() + 1,
				escolhidas.size(), clock.instant()));
		Map<Long, String> caminhos = categorias.caminhos();
		for (int i = 0; i < escolhidas.size(); i++) {
			Questao q = escolhidas.get(i);
			List<Alternativa> alternativas = new ArrayList<>(q.getAlternativas());
			if (simulado.isEmbaralharAlternativas()) {
				Collections.shuffle(alternativas, acaso);
			}
			questoesDaTentativa.save(TentativaQuestao.copiar(tentativa.getId(), i, q,
					caminhos.getOrDefault(q.getCategoriaId(), ""), alternativas));
		}
		return tentativa;
	}

	private List<Questao> escolher(Simulado simulado, Long professorId, Random acaso) {
		if (simulado.getModo() == ModoSimulado.MANUAL) {
			List<Questao> lista = new ArrayList<>();
			for (Long id : simulado.getQuestaoIds()) {
				lista.add(questoes.usavelPor(id, professorId));
			}
			if (lista.isEmpty()) {
				throw new RegraNegocioException("O simulado está sem questões. Avise o professor.");
			}
			return lista;
		}
		List<Questao> sorteadas = sorteio.sortear(professorId, simulado.getRegras(), simulado.isUsarBancoGeral(), acaso);
		if (sorteadas == null || sorteadas.isEmpty()) {
			throw new RegraNegocioException("Não há questões suficientes para montar a sua tentativa agora. Avise o professor.");
		}
		return new ArrayList<>(sorteadas);
	}

	/** Grava a resposta de uma questão (null limpa). Só com a tentativa em andamento. */
	@Transactional
	public void responder(Long tentativaId, Long alunoId, int ordem, Integer alternativa) {
		Tentativa tentativa = abertaDoAluno(tentativaId, alunoId);
		TentativaQuestao tq = questoesDaTentativa.findByTentativaIdOrderByOrdemAsc(tentativa.getId()).stream()
				.filter(q -> q.getOrdem() == ordem).findFirst()
				.orElseThrow(() -> new RegraNegocioException("Questão não encontrada na tentativa."));
		if (alternativa != null && (alternativa < 0 || alternativa >= tq.getAlternativas().size())) {
			throw new RegraNegocioException("Alternativa inválida.");
		}
		tq.responder(alternativa);
	}

	/** Grava várias respostas de uma vez (envio do formulário sem JavaScript). */
	@Transactional
	public void responderTodas(Long tentativaId, Long alunoId, Map<Integer, Integer> respostas) {
		respostas.forEach((ordem, alternativa) -> responder(tentativaId, alunoId, ordem, alternativa));
	}

	@Transactional
	public Tentativa finalizar(Long tentativaId, Long alunoId) {
		Tentativa tentativa = doAluno(tentativaId, alunoId);
		if (!tentativa.isFinalizada()) {
			corrigir(tentativa, clock.instant());
		}
		return tentativa;
	}

	// ---------- Apoio ----------

	private void fecharSeVencida(Tentativa tentativa, Simulado simulado, Turma turma) {
		if (tentativa.isFinalizada()) {
			return;
		}
		Instant agora = clock.instant();
		if (!turma.isAtiva() || simulado.isPrazoEncerrado(agora)) {
			Instant quando = simulado.getEncerraEm() != null && simulado.getEncerraEm().isBefore(agora) ? simulado.getEncerraEm() : agora;
			corrigir(tentativa, quando);
		}
	}

	private void corrigir(Tentativa tentativa, Instant quando) {
		int acertos = (int) questoesDaTentativa.findByTentativaIdOrderByOrdemAsc(tentativa.getId()).stream()
				.filter(TentativaQuestao::isAcertou).count();
		tentativa.finalizar(acertos, quando);
	}

	private Tentativa doAluno(Long tentativaId, Long alunoId) {
		Tentativa tentativa = tentativas.findById(tentativaId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (!tentativa.getAlunoId().equals(alunoId)) {
			throw new AccessDeniedException("Tentativa de outro aluno");
		}
		return tentativa;
	}

	private Tentativa abertaDoAluno(Long tentativaId, Long alunoId) {
		Tentativa tentativa = doAluno(tentativaId, alunoId);
		Simulado simulado = simulados.findById(tentativa.getSimuladoId()).orElseThrow();
		fecharSeVencida(tentativa, simulado, turmas.buscar(simulado.getTurmaId()));
		if (tentativa.isFinalizada()) {
			throw new RegraNegocioException("Esta tentativa já foi finalizada.");
		}
		return tentativa;
	}

	private Simulado publicadoDaTurma(Long turmaId, Long simuladoId) {
		Simulado simulado = simulados.findById(simuladoId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (!simulado.getTurmaId().equals(turmaId) || !simulado.isPublicado()) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		}
		return simulado;
	}

	private void exigirAcesso(Long turmaId, Long alunoId) {
		if (!matriculas.temAcesso(turmaId, alunoId)) {
			throw new AccessDeniedException("Sem matrícula na turma");
		}
	}
}
