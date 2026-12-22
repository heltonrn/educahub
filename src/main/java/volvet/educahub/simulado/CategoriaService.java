package volvet.educahub.simulado;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;

/**
 * Árvore única de categorias (especificação 9.1). Professores e ADMIN criam; só o ADMIN renomeia,
 * move e exclui (a restrição de papel fica nas rotas: /admin/**).
 */
@Service
@RequiredArgsConstructor
public class CategoriaService {

	static final int MAX_NOME = 100;
	private static final Collator ORDEM = Collator.getInstance(Locale.of("pt", "BR"));

	private final CategoriaRepository categorias;
	private final JdbcTemplate jdbc;

	/** Categoria já posicionada na árvore: nível (0 = raiz) e caminho completo ("Banco de Dados > SQL"). */
	public record NoCategoria(Long id, String nome, Long paiId, int nivel, String caminho, boolean temFilhas) {
		/** Nome com recuo, para listas de seleção. */
		public String comRecuo() {
			return "\u00A0\u00A0\u00A0".repeat(nivel) + (nivel > 0 ? "› " : "") + nome;
		}
	}

	/** Toda a árvore, em ordem de leitura (cada categoria seguida das suas filhas, em ordem alfabética). */
	@Transactional(readOnly = true)
	public List<NoCategoria> arvore() {
		List<Categoria> todas = categorias.findAll();
		Map<Long, List<Categoria>> filhas = new HashMap<>();
		for (Categoria c : todas) {
			filhas.computeIfAbsent(c.getPaiId() == null ? 0L : c.getPaiId(), k -> new ArrayList<>()).add(c);
		}
		filhas.values().forEach(l -> l.sort(Comparator.comparing(Categoria::getNome, ORDEM)));
		List<NoCategoria> saida = new ArrayList<>();
		percorrer(0L, 0, "", filhas, saida);
		return saida;
	}

	private void percorrer(Long paiId, int nivel, String prefixo, Map<Long, List<Categoria>> filhas, List<NoCategoria> saida) {
		for (Categoria c : filhas.getOrDefault(paiId, List.of())) {
			String caminho = prefixo.isEmpty() ? c.getNome() : prefixo + " › " + c.getNome();
			saida.add(new NoCategoria(c.getId(), c.getNome(), c.getPaiId(), nivel, caminho, filhas.containsKey(c.getId())));
			percorrer(c.getId(), nivel + 1, caminho, filhas, saida);
		}
	}

	@Transactional(readOnly = true)
	public Map<Long, String> caminhos() {
		Map<Long, String> mapa = new HashMap<>();
		arvore().forEach(n -> mapa.put(n.id(), n.caminho()));
		return mapa;
	}

	/** Quantas questões (de todos os professores, arquivadas inclusive) há diretamente em cada categoria. */
	@Transactional(readOnly = true)
	public Map<Long, Integer> questoesPorCategoria() {
		Map<Long, Integer> mapa = new HashMap<>();
		jdbc.query("SELECT categoria_id, count(*) FROM questao GROUP BY categoria_id",
				rs -> { mapa.put(rs.getLong(1), rs.getInt(2)); });
		return mapa;
	}

	/** A categoria e todas as descendentes. */
	@Transactional(readOnly = true)
	public Set<Long> comDescendentes(Long categoriaId) {
		Set<Long> ids = new HashSet<>(jdbc.queryForList("""
				WITH RECURSIVE sub(id) AS (
				  SELECT id FROM categoria WHERE id = ?
				  UNION ALL
				  SELECT c.id FROM categoria c JOIN sub ON c.pai_id = sub.id
				) SELECT id FROM sub""", Long.class, categoriaId));
		if (ids.isEmpty()) {
			throw new RegraNegocioException("Categoria não encontrada.");
		}
		return ids;
	}

	@Transactional(readOnly = true)
	public Categoria buscar(Long id) {
		return categorias.findById(id).orElseThrow(() -> new RegraNegocioException("Categoria não encontrada."));
	}

	@Transactional
	public Categoria criar(String nome, Long paiId) {
		String limpo = validarNome(nome);
		if (paiId != null) {
			buscar(paiId);
		}
		return salvar(Categoria.nova(limpo, paiId));
	}

	@Transactional
	public void renomear(Long id, String nome) {
		Categoria categoria = buscar(id);
		categoria.renomear(validarNome(nome));
		salvar(categoria);
	}

	@Transactional
	public void mover(Long id, Long novoPaiId) {
		Categoria categoria = buscar(id);
		if (novoPaiId != null) {
			buscar(novoPaiId);
			if (comDescendentes(id).contains(novoPaiId)) {
				throw new RegraNegocioException("Uma categoria não pode ficar dentro dela mesma ou de uma das suas subcategorias.");
			}
		}
		categoria.mover(novoPaiId);
		salvar(categoria);
	}

	/** Só exclui categoria vazia: sem subcategorias, sem questões e sem uso em regras de simulado. */
	@Transactional
	public void excluir(Long id) {
		Categoria categoria = buscar(id);
		if (categorias.existsByPaiId(id)) {
			throw new RegraNegocioException("A categoria tem subcategorias. Mova ou exclua as subcategorias antes.");
		}
		Integer usos = jdbc.queryForObject("SELECT (SELECT count(*) FROM questao WHERE categoria_id = ?) "
				+ "+ (SELECT count(*) FROM simulado_regra WHERE categoria_id = ?)", Integer.class, id, id);
		if (usos != null && usos > 0) {
			throw new RegraNegocioException("A categoria tem questões ou é usada em simulados. Mova as questões para outra categoria antes.");
		}
		categorias.delete(categoria);
	}

	private Categoria salvar(Categoria categoria) {
		try {
			return categorias.saveAndFlush(categoria);
		} catch (DataIntegrityViolationException ex) {
			throw new RegraNegocioException("Já existe uma categoria com esse nome nesse nível.");
		}
	}

	private static String validarNome(String nome) {
		String limpo = nome == null ? "" : nome.strip().replaceAll("\\s+", " ");
		if (limpo.isEmpty()) {
			throw new RegraNegocioException("Informe o nome da categoria.");
		}
		if (limpo.length() > MAX_NOME) {
			throw new RegraNegocioException("O nome da categoria pode ter até " + MAX_NOME + " caracteres.");
		}
		return limpo;
	}
}
