package volvet.educahub.perfil;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;

/** Catálogo de tecnologias: o ADMIN mantém, qualquer usuário sugere. */
@Service
@RequiredArgsConstructor
public class TecnologiaService {

	/** Sugestões em aberto por pessoa, para não virar texto livre por outro caminho. */
	static final int MAXIMO_SUGESTOES_PENDENTES = 5;

	private final TecnologiaRepository tecnologias;

	public record Grupo(GrupoTecnologia grupo, List<Tecnologia> itens) {
	}

	public record ItemAdmin(Tecnologia tecnologia, long usos) {
	}

	/** Itens ativos agrupados, na ordem dos grupos e por nome. */
	@Transactional(readOnly = true)
	public List<Grupo> catalogo() {
		Map<GrupoTecnologia, List<Tecnologia>> mapa = new EnumMap<>(GrupoTecnologia.class);
		for (Tecnologia t : tecnologias.findBySituacaoOrderByNomeAsc(SituacaoTecnologia.ATIVA)) {
			mapa.computeIfAbsent(t.getGrupo(), g -> new ArrayList<>()).add(t);
		}
		return mapa.entrySet().stream().map(e -> new Grupo(e.getKey(), e.getValue())).toList();
	}

	@Transactional(readOnly = true)
	public Map<Long, Tecnologia> porId(Collection<Long> ids) {
		return tecnologias.findAllById(ids).stream().collect(Collectors.toMap(Tecnologia::getId, Function.identity()));
	}

	/** Só itens ativos podem entrar num perfil. */
	@Transactional(readOnly = true)
	public List<Long> filtrarAtivas(Collection<Long> ids) {
		return tecnologias.findAllById(ids).stream().filter(Tecnologia::isAtiva).map(Tecnologia::getId).toList();
	}

	@Transactional
	public Tecnologia sugerir(Long usuarioId, String nome, GrupoTecnologia grupo) {
		String limpo = nomeValido(nome);
		var existente = tecnologias.porNome(limpo);
		if (existente.isPresent()) {
			throw new RegraNegocioException(switch (existente.get().getSituacao()) {
				case ATIVA -> "\"" + existente.get().getNome() + "\" já está no catálogo.";
				case SUGERIDA -> "\"" + existente.get().getNome() + "\" já foi sugerida e aguarda o administrador.";
				case INATIVA -> "\"" + existente.get().getNome() + "\" foi retirada do catálogo pelo administrador.";
			});
		}
		long pendentes = tecnologias.findBySituacaoOrderByNomeAsc(SituacaoTecnologia.SUGERIDA).stream()
				.filter(t -> usuarioId.equals(t.getSugeridaPor())).count();
		if (pendentes >= MAXIMO_SUGESTOES_PENDENTES) {
			throw new RegraNegocioException("Você já tem " + MAXIMO_SUGESTOES_PENDENTES
					+ " sugestões aguardando o administrador. Espere a análise para sugerir outras.");
		}
		return tecnologias.save(Tecnologia.sugerida(limpo, grupo == null ? GrupoTecnologia.OUTROS : grupo, usuarioId));
	}

	// ---------- ADMIN ----------

	@Transactional(readOnly = true)
	public List<ItemAdmin> todas() {
		return tecnologias.findAllByOrderByNomeAsc().stream().map(t -> new ItemAdmin(t, tecnologias.usos(t.getId()))).toList();
	}

	@Transactional(readOnly = true)
	public long sugestoesPendentes() {
		return tecnologias.countBySituacao(SituacaoTecnologia.SUGERIDA);
	}

	@Transactional
	public Tecnologia criar(String nome, GrupoTecnologia grupo) {
		String limpo = nomeValido(nome);
		if (tecnologias.porNome(limpo).isPresent()) {
			throw new RegraNegocioException("Já existe um item com esse nome no catálogo.");
		}
		return tecnologias.save(Tecnologia.ativa(limpo, exigirGrupo(grupo)));
	}

	@Transactional
	public void alterar(Long id, String nome, GrupoTecnologia grupo) {
		Tecnologia t = buscar(id);
		String limpo = nomeValido(nome);
		tecnologias.porNome(limpo).filter(o -> !o.getId().equals(id)).ifPresent(o -> {
			throw new RegraNegocioException("Já existe um item com esse nome no catálogo.");
		});
		t.alterar(limpo, exigirGrupo(grupo));
	}

	/** Sugestão aprovada entra no catálogo; o nome e o grupo podem ser corrigidos antes, em alterar. */
	@Transactional
	public void aprovar(Long id) {
		Tecnologia t = buscar(id);
		if (t.getSituacao() != SituacaoTecnologia.SUGERIDA) {
			throw new RegraNegocioException("Só sugestões podem ser aprovadas.");
		}
		t.mudarSituacao(SituacaoTecnologia.ATIVA);
	}

	/** Some do catálogo, mas continua nos perfis que já a tinham (não aparece no cartão). */
	@Transactional
	public void desativar(Long id) {
		Tecnologia t = buscar(id);
		if (t.getSituacao() != SituacaoTecnologia.ATIVA) {
			throw new RegraNegocioException("Só itens ativos podem ser desativados.");
		}
		t.mudarSituacao(SituacaoTecnologia.INATIVA);
	}

	@Transactional
	public void reativar(Long id) {
		Tecnologia t = buscar(id);
		if (t.getSituacao() != SituacaoTecnologia.INATIVA) {
			throw new RegraNegocioException("Só itens desativados podem ser reativados.");
		}
		t.mudarSituacao(SituacaoTecnologia.ATIVA);
	}

	/** Recusar uma sugestão ou excluir um item que ninguém usa. */
	@Transactional
	public void excluir(Long id) {
		Tecnologia t = buscar(id);
		if (tecnologias.usos(id) > 0) {
			throw new RegraNegocioException("\"" + t.getNome() + "\" está em uso em perfis. Desative em vez de excluir.");
		}
		tecnologias.delete(t);
	}

	private Tecnologia buscar(Long id) {
		return tecnologias.findById(id).orElseThrow(() -> new RegraNegocioException("Item do catálogo não encontrado."));
	}

	private static String nomeValido(String nome) {
		String limpo = Campos.texto(nome, 60, "Nome");
		if (limpo == null || limpo.length() < 1) {
			throw new RegraNegocioException("Informe o nome da tecnologia.");
		}
		return limpo;
	}

	private static GrupoTecnologia exigirGrupo(GrupoTecnologia grupo) {
		if (grupo == null) {
			throw new RegraNegocioException("Escolha o grupo.");
		}
		return grupo;
	}
}
