package volvet.educahub.simulado;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import lombok.RequiredArgsConstructor;
import volvet.educahub.notificacao.AvisosTurma;
import volvet.educahub.notificacao.TipoNotificacao;
import volvet.educahub.turma.PreferenciasEmail;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/**
 * Simulados do ponto de vista do professor responsável: configuração, composição (questões
 * escolhidas ou regra de sorteio) e publicação. Só muda com a turma ativa.
 */
@Service
@RequiredArgsConstructor
public class SimuladoService {

	private final SimuladoRepository simulados;
	private final TentativaRepository tentativas;
	private final QuestaoService questoes;
	private final AvisosTurma avisos;
	private final CategoriaService categorias;
	private final TurmaService turmas;
	private final Sorteio sorteio;
	private final Clock clock;

	/** Item da regra com quantas questões existem hoje para ele. */
	public record ItemComOpcoes(int indice, ItemRegra item, String categoria, int disponiveis) {
		public boolean isFalta() {
			return disponiveis < item.getQuantidade();
		}
	}

	// ---------- Leitura ----------

	@Transactional(readOnly = true)
	public List<Simulado> daTurma(Long turmaId, Long professorId) {
		turmas.daEquipe(turmaId, professorId);
		return simulados.findByTurmaIdOrderByIdDesc(turmaId);
	}

	@Transactional(readOnly = true)
	public List<Simulado> doProfessor(Long professorId) {
		List<Long> ids = turmas.doProfessor(professorId).stream().map(Turma::getId).toList();
		return ids.isEmpty() ? List.of() : simulados.findByTurmaIdInOrderByIdDesc(ids);
	}

	/** Números do dashboard do professor: simulados abertos e em rascunho nas turmas ativas. */
	public record Contagem(long abertos, long rascunhos) {
	}

	@Transactional(readOnly = true)
	public Contagem contagem(Long professorId) {
		List<Long> ativas = turmas.doProfessor(professorId).stream().filter(Turma::isAtiva).map(Turma::getId).toList();
		if (ativas.isEmpty()) {
			return new Contagem(0, 0);
		}
		var agora = clock.instant();
		List<Simulado> lista = simulados.findByTurmaIdInOrderByIdDesc(ativas);
		return new Contagem(lista.stream().filter(s -> s.isPublicado() && !s.isPrazoEncerrado(agora)).count(),
				lista.stream().filter(s -> !s.isPublicado()).count());
	}

	@Transactional(readOnly = true)
	public Simulado doProfessor(Long turmaId, Long simuladoId, Long professorId) {
		turmas.daEquipe(turmaId, professorId);
		return naTurma(turmaId, simuladoId);
	}

	Simulado naTurma(Long turmaId, Long simuladoId) {
		Simulado simulado = simulados.findById(simuladoId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (!simulado.getTurmaId().equals(turmaId)) {
			throw new AccessDeniedException("Simulado de outra turma");
		}
		return simulado;
	}

	@Transactional(readOnly = true)
	public boolean temTentativas(Long simuladoId) {
		return tentativas.existsBySimuladoId(simuladoId);
	}

	/** Questões escolhidas (modo manual), na ordem. */
	@Transactional(readOnly = true)
	public List<Questao> questoesEscolhidas(Simulado simulado) {
		List<Questao> lista = new ArrayList<>();
		for (Long id : simulado.getQuestaoIds()) {
			lista.add(questoes.usavelPor(id, turmas.buscar(simulado.getTurmaId()).getProfessorId()));
		}
		return lista;
	}

	@Transactional(readOnly = true)
	public List<ItemComOpcoes> regrasComOpcoes(Simulado simulado) {
		Long professorId = turmas.buscar(simulado.getTurmaId()).getProfessorId();
		Map<Long, String> caminhos = categorias.caminhos();
		Map<ItemRegra, List<Questao>> opcoes = sorteio.opcoes(professorId, simulado.getRegras(), simulado.isUsarBancoGeral());
		List<ItemComOpcoes> lista = new ArrayList<>();
		for (int i = 0; i < simulado.getRegras().size(); i++) {
			ItemRegra item = simulado.getRegras().get(i);
			lista.add(new ItemComOpcoes(i, item, caminhos.getOrDefault(item.getCategoriaId(), "?"), opcoes.get(item).size()));
		}
		return lista;
	}

	/** O que impede a publicação (vazio = pode publicar). Também usado como aviso na tela. */
	@Transactional(readOnly = true)
	public List<String> pendencias(Simulado simulado) {
		List<String> problemas = new ArrayList<>();
		Long professorId = turmas.buscar(simulado.getTurmaId()).getProfessorId();
		if (simulado.getModo() == ModoSimulado.MANUAL) {
			if (simulado.getQuestaoIds().isEmpty()) {
				problemas.add("Escolha pelo menos uma questão.");
			} else if (questoesEscolhidas(simulado).stream().anyMatch(Questao::isArquivada)) {
				problemas.add("Há questões arquivadas no simulado. Remova-as ou reative-as no banco de questões.");
			}
		} else if (simulado.getRegras().isEmpty()) {
			problemas.add("Adicione pelo menos um item à regra de sorteio.");
		} else {
			for (ItemComOpcoes item : regrasComOpcoes(simulado)) {
				if (item.isFalta()) {
					problemas.add("Faltam questões em " + item.categoria()
							+ (item.item().getDificuldade() == null ? "" : " (" + item.item().getDificuldade().getRotulo() + ")")
							+ ": o item pede " + item.item().getQuantidade() + " e há " + item.disponiveis() + ".");
				}
			}
			if (problemas.isEmpty() && sorteio.sortear(professorId, simulado.getRegras(), simulado.isUsarBancoGeral(), new Random()) == null) {
				problemas.add("Os itens da regra disputam as mesmas questões e não há questões suficientes para todos ao mesmo tempo.");
			}
		}
		return problemas;
	}

	// ---------- Alterações ----------

	@Transactional
	public Simulado criar(Long turmaId, Long professorId, DadosSimulado dados) {
		turmas.ativaDaEquipe(turmaId, professorId);
		return simulados.save(Simulado.novo(turmaId, dados));
	}

	@Transactional
	public void editar(Long turmaId, Long simuladoId, Long professorId, DadosSimulado dados) {
		Simulado simulado = editavel(turmaId, simuladoId, professorId);
		if (dados.modo() != simulado.getModo()) {
			exigirSemTentativas(simulado);
			simulado.getQuestaoIds().clear();
			simulado.getRegras().clear();
			simulado.trocarModo(dados.modo());
			simulado.publicar(false, clock.instant());
		}
		simulado.alterar(dados);
	}

	@Transactional
	public int adicionarQuestoes(Long turmaId, Long simuladoId, Long professorId, List<Long> questaoIds) {
		Simulado simulado = composicaoEditavel(turmaId, simuladoId, professorId, ModoSimulado.MANUAL);
		// O simulado usa o banco do professor responsável, também quando quem monta é um assistente.
		Long dono = turmas.buscar(turmaId).getProfessorId();
		int adicionadas = 0;
		for (Long id : questaoIds) {
			Questao questao = questoes.usavelPor(id, dono);
			if (questao.isArquivada()) {
				throw new RegraNegocioException("Questão arquivada não pode entrar no simulado.");
			}
			if (!simulado.getQuestaoIds().contains(id)) {
				simulado.getQuestaoIds().add(id);
				adicionadas++;
			}
		}
		return adicionadas;
	}

	@Transactional
	public void removerQuestao(Long turmaId, Long simuladoId, Long professorId, Long questaoId) {
		Simulado simulado = composicaoEditavel(turmaId, simuladoId, professorId, ModoSimulado.MANUAL);
		simulado.getQuestaoIds().remove(questaoId);
		despublicarSePendente(simulado);
	}

	@Transactional
	public void adicionarRegra(Long turmaId, Long simuladoId, Long professorId, Long categoriaId, Dificuldade dificuldade,
			Integer quantidade) {
		Simulado simulado = composicaoEditavel(turmaId, simuladoId, professorId, ModoSimulado.REGRA);
		if (categoriaId == null) {
			throw new RegraNegocioException("Escolha a categoria.");
		}
		categorias.buscar(categoriaId);
		if (quantidade == null || quantidade < 1 || quantidade > 100) {
			throw new RegraNegocioException("A quantidade deve ficar entre 1 e 100.");
		}
		simulado.getRegras().add(new ItemRegra(categoriaId, dificuldade, quantidade));
		despublicarSePendente(simulado);
	}

	@Transactional
	public void removerRegra(Long turmaId, Long simuladoId, Long professorId, int indice) {
		Simulado simulado = composicaoEditavel(turmaId, simuladoId, professorId, ModoSimulado.REGRA);
		if (indice >= 0 && indice < simulado.getRegras().size()) {
			simulado.getRegras().remove(indice);
		}
		despublicarSePendente(simulado);
	}

	@Transactional
	public void publicar(Long turmaId, Long simuladoId, Long professorId, boolean publicar) {
		Simulado simulado = editavel(turmaId, simuladoId, professorId);
		if (publicar) {
			List<String> problemas = pendencias(simulado);
			if (!problemas.isEmpty()) {
				throw new RegraNegocioException("Ainda não dá para publicar. " + String.join(" ", problemas));
			}
		}
		boolean primeira = publicar && simulado.getPublicadoEm() == null;
		simulado.publicar(publicar, clock.instant());
		if (primeira) {
			avisos.paraAlunos(turmas.buscar(turmaId), PreferenciasEmail.Evento.NOVO_SIMULADO, TipoNotificacao.NOVO_SIMULADO,
					"Novo Simulado: " + simulado.getTitulo(), "Já está disponível para você fazer.",
					"/aluno/turmas/" + turmaId + "/simulados/" + simuladoId, null);
		}
	}

	/** Só exclui simulado sem tentativas (as tentativas são histórico do aluno). */
	@Transactional
	public void excluir(Long turmaId, Long simuladoId, Long professorId) {
		Simulado simulado = editavel(turmaId, simuladoId, professorId);
		if (tentativas.existsBySimuladoId(simuladoId)) {
			throw new RegraNegocioException("O simulado já tem tentativas e não pode ser excluído. Volte-o para rascunho se quiser escondê-lo dos alunos.");
		}
		simulados.delete(simulado);
	}

	private Simulado editavel(Long turmaId, Long simuladoId, Long professorId) {
		turmas.ativaDaEquipe(turmaId, professorId);
		return naTurma(turmaId, simuladoId);
	}

	private Simulado composicaoEditavel(Long turmaId, Long simuladoId, Long professorId, ModoSimulado modo) {
		Simulado simulado = editavel(turmaId, simuladoId, professorId);
		if (simulado.getModo() != modo) {
			throw new RegraNegocioException("Esta ação não vale para o modo do simulado.");
		}
		exigirSemTentativas(simulado);
		return simulado;
	}

	private void exigirSemTentativas(Simulado simulado) {
		if (tentativas.existsBySimuladoId(simulado.getId())) {
			throw new RegraNegocioException("O simulado já tem tentativas, então as questões não mudam mais. Para outra composição, crie um novo simulado.");
		}
	}

	/** Composição mudou e deixou de fechar (vazia ou faltando questão): volta para rascunho. */
	private void despublicarSePendente(Simulado simulado) {
		if (simulado.isPublicado() && !pendencias(simulado).isEmpty()) {
			simulado.publicar(false, clock.instant());
		}
	}
}
