package volvet.educahub.simulado;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;

/**
 * Bancos de questões. Banco do professor (Fase 4): cada professor vê e altera só as suas.
 * Banco geral (Fase 6): mantido pelo ADMIN; professores só usam (leitura e simulados).
 */
@Service
@RequiredArgsConstructor
public class QuestaoService {

	private final QuestaoRepository questoes;
	private final CategoriaService categorias;
	private final JdbcTemplate jdbc;

	/** Filtro da lista: categoria (inclui subcategorias), dificuldade e se mostra arquivadas. */
	public record Filtro(Long categoriaId, Dificuldade dificuldade, boolean arquivadas) {
	}

	// ---------- Banco do professor ----------

	@Transactional(readOnly = true)
	public List<Questao> doProfessor(Long professorId, Filtro filtro) {
		return filtrar(questoes.findByProfessorIdOrderByIdDesc(professorId), filtro);
	}

	@Transactional(readOnly = true)
	public Questao doProfessor(Long questaoId, Long professorId) {
		Questao questao = buscar(questaoId);
		if (questao.isGeral() || !questao.getProfessorId().equals(professorId)) {
			throw new AccessDeniedException("Questão de outro professor");
		}
		return questao;
	}

	/** Questão que o professor pode pôr num simulado: dele ou do banco geral. */
	@Transactional(readOnly = true)
	public Questao usavelPor(Long questaoId, Long professorId) {
		Questao questao = buscar(questaoId);
		if (!questao.isGeral() && !professorId.equals(questao.getProfessorId())) {
			throw new AccessDeniedException("Questão de outro professor");
		}
		return questao;
	}

	@Transactional
	public Questao criar(Long professorId, DadosQuestao dados) {
		categorias.buscar(dados.categoriaId());
		return questoes.save(Questao.nova(professorId, dados));
	}

	/** Editar não muda tentativas já feitas nem a cópia promovida ao banco geral. */
	@Transactional
	public void editar(Long questaoId, Long professorId, DadosQuestao dados) {
		Questao questao = doProfessor(questaoId, professorId);
		categorias.buscar(dados.categoriaId());
		questao.alterar(dados);
	}

	@Transactional
	public void arquivar(Long questaoId, Long professorId, boolean arquivar) {
		doProfessor(questaoId, professorId).arquivar(arquivar);
	}

	/** Já usada (em simulado ou tentativa): é arquivada. Nunca usada: é apagada. Devolve true se apagou. */
	@Transactional
	public boolean excluir(Long questaoId, Long professorId) {
		return excluir(doProfessor(questaoId, professorId));
	}

	// ---------- Banco geral ----------

	@Transactional(readOnly = true)
	public List<Questao> doBancoGeral(Filtro filtro) {
		return filtrar(questoes.findByGeralTrueOrderByIdDesc(), filtro);
	}

	@Transactional(readOnly = true)
	public Questao doBancoGeral(Long questaoId) {
		Questao questao = buscar(questaoId);
		if (!questao.isGeral()) {
			throw new RegraNegocioException("Questão não encontrada no banco geral.");
		}
		return questao;
	}

	@Transactional
	public Questao criarNoBancoGeral(DadosQuestao dados) {
		categorias.buscar(dados.categoriaId());
		return questoes.save(Questao.doBancoGeral(dados));
	}

	@Transactional
	public void editarNoBancoGeral(Long questaoId, DadosQuestao dados) {
		Questao questao = doBancoGeral(questaoId);
		categorias.buscar(dados.categoriaId());
		questao.alterar(dados);
	}

	@Transactional
	public void arquivarNoBancoGeral(Long questaoId, boolean arquivar) {
		doBancoGeral(questaoId).arquivar(arquivar);
	}

	@Transactional
	public boolean excluirDoBancoGeral(Long questaoId) {
		return excluir(doBancoGeral(questaoId));
	}

	// ---------- Comum ----------

	@Transactional(readOnly = true)
	public boolean foiUsada(Long questaoId) {
		Boolean usada = jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM simulado_questao WHERE questao_id = ?) "
				+ "OR EXISTS (SELECT 1 FROM tentativa_questao WHERE questao_id = ?)", Boolean.class, questaoId, questaoId);
		return Boolean.TRUE.equals(usada);
	}

	/** Questões ativas do professor numa categoria (com subcategorias). */
	@Transactional(readOnly = true)
	public List<Questao> disponiveis(Long professorId, Long categoriaId, Dificuldade dificuldade) {
		return disponiveis(professorId, categoriaId, dificuldade, false);
	}

	/** Questões ativas numa categoria (com subcategorias): do professor e, se pedido, do banco geral. */
	@Transactional(readOnly = true)
	public List<Questao> disponiveis(Long professorId, Long categoriaId, Dificuldade dificuldade, boolean incluirGeral) {
		return questoes.disponiveis(professorId, categorias.comDescendentes(categoriaId), dificuldade, incluirGeral);
	}

	Questao buscar(Long questaoId) {
		return questoes.findById(questaoId).orElseThrow(() -> new RegraNegocioException("Questão não encontrada."));
	}

	private boolean excluir(Questao questao) {
		if (foiUsada(questao.getId())) {
			questao.arquivar(true);
			return false;
		}
		questoes.delete(questao);
		return true;
	}

	List<Questao> filtrar(List<Questao> lista, Filtro filtro) {
		Set<Long> cats = filtro.categoriaId() == null ? null : categorias.comDescendentes(filtro.categoriaId());
		Predicate<Questao> naCategoria = q -> cats == null || cats.contains(q.getCategoriaId());
		return lista.stream()
				.filter(q -> filtro.arquivadas() == q.isArquivada())
				.filter(naCategoria)
				.filter(q -> filtro.dificuldade() == null || q.getDificuldade() == filtro.dificuldade())
				.toList();
	}
}
