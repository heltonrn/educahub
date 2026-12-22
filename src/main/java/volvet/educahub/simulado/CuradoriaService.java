package volvet.educahub.simulado;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.usuario.Usuario;
import volvet.educahub.identidade.usuario.UsuarioRepository;

/**
 * Curadoria do ADMIN sobre as questões dos professores (Fase 6). Promover cria uma CÓPIA no banco geral,
 * com a origem registrada; original e cópia seguem independentes.
 */
@Service
@RequiredArgsConstructor
public class CuradoriaService {

	private final QuestaoRepository questoes;
	private final QuestaoService banco;
	private final CategoriaService categorias;
	private final UsuarioRepository usuarios;
	private final Clock clock;

	public record FiltroCuradoria(Curadoria situacao, Long professorId, Long categoriaId, Dificuldade dificuldade) {
	}

	public record ItemCuradoria(Questao questao, String professor) {
	}

	public record Resumo(long naoRevisadas, long noBancoGeral) {
	}

	/** Questões ativas dos professores, das mais novas para as mais antigas. */
	@Transactional(readOnly = true)
	public List<ItemCuradoria> fila(FiltroCuradoria filtro) {
		Set<Long> cats = filtro.categoriaId() == null ? null : categorias.comDescendentes(filtro.categoriaId());
		List<Questao> lista = questoes.findByGeralFalseOrderByIdDesc().stream()
				.filter(q -> !q.isArquivada())
				.filter(q -> filtro.situacao() == null || q.getCuradoria() == filtro.situacao())
				.filter(q -> filtro.professorId() == null || filtro.professorId().equals(q.getProfessorId()))
				.filter(q -> cats == null || cats.contains(q.getCategoriaId()))
				.filter(q -> filtro.dificuldade() == null || q.getDificuldade() == filtro.dificuldade())
				.toList();
		Map<Long, String> nomes = nomes(lista.stream().map(Questao::getProfessorId).collect(Collectors.toSet()));
		return lista.stream().map(q -> new ItemCuradoria(q, nomes.getOrDefault(q.getProfessorId(), "?"))).toList();
	}

	/** Professores que têm questões (para o filtro). */
	@Transactional(readOnly = true)
	public List<Usuario> autores() {
		Set<Long> ids = questoes.findByGeralFalseOrderByIdDesc().stream().map(Questao::getProfessorId).collect(Collectors.toSet());
		return usuarios.findAllById(ids).stream().sorted((a, b) -> a.getNome().compareToIgnoreCase(b.getNome())).toList();
	}

	/** Nome dos professores de origem das questões do banco geral. */
	@Transactional(readOnly = true)
	public Map<Long, String> nomes(Set<Long> ids) {
		return usuarios.findAllById(ids.stream().filter(java.util.Objects::nonNull).toList()).stream()
				.collect(Collectors.toMap(Usuario::getId, Usuario::getNome, (a, b) -> a));
	}

	@Transactional(readOnly = true)
	public Resumo resumo() {
		return new Resumo(questoes.countByGeralFalseAndArquivadaFalseAndCuradoria(Curadoria.NAO_REVISADA),
				questoes.countByGeralTrueAndArquivadaFalse());
	}

	@Transactional
	public Questao promover(Long questaoId, Long adminId) {
		Questao original = deProfessor(questaoId);
		if (original.getCuradoria() == Curadoria.PROMOVIDA) {
			throw new RegraNegocioException("Esta questão já foi promovida ao banco geral.");
		}
		if (original.isArquivada()) {
			throw new RegraNegocioException("A questão foi arquivada pelo professor e não pode ser promovida.");
		}
		Questao copia = questoes.save(original.copiarParaGeral());
		original.marcarCuradoria(Curadoria.PROMOVIDA, adminId, clock.instant());
		return copia;
	}

	@Transactional
	public void descartar(Long questaoId, Long adminId) {
		Questao questao = deProfessor(questaoId);
		if (questao.getCuradoria() == Curadoria.PROMOVIDA) {
			throw new RegraNegocioException("Esta questão já está no banco geral. Para tirá-la de lá, arquive a cópia no banco geral.");
		}
		questao.marcarCuradoria(Curadoria.DESCARTADA, adminId, clock.instant());
	}

	/** Volta uma questão descartada para a fila de revisão. */
	@Transactional
	public void reabrir(Long questaoId, Long adminId) {
		Questao questao = deProfessor(questaoId);
		if (questao.getCuradoria() != Curadoria.DESCARTADA) {
			throw new RegraNegocioException("Só questões descartadas voltam para a revisão.");
		}
		questao.marcarCuradoria(Curadoria.NAO_REVISADA, adminId, clock.instant());
	}

	private Questao deProfessor(Long questaoId) {
		Questao questao = banco.buscar(questaoId);
		if (questao.isGeral()) {
			throw new RegraNegocioException("A curadoria vale só para questões dos professores.");
		}
		return questao;
	}
}
