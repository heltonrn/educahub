package volvet.educahub.perfil;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.usuario.Papel;
import volvet.educahub.identidade.usuario.Usuario;
import volvet.educahub.identidade.usuario.UsuarioRepository;
import volvet.educahub.navegacao.LayoutAdvice;
import volvet.educahub.perfil.CartaoPerfil.ItemTecnologia;

/**
 * Perfil do usuário: dados pessoais, profissional, acadêmico, apresentação rápida e cartão.
 * Tudo opcional. Qualquer usuário logado pode ver o cartão de qualquer usuário ativo.
 */
@Service
@RequiredArgsConstructor
public class PerfilService {

	static final int MAXIMO_TECNOLOGIAS = 30;
	static final int MAXIMO_INTERESSES = 10;
	static final int MAXIMO_OBJETIVOS = 3;
	static final int MAXIMO_EXPERIENCIAS = 20;
	static final int MAXIMO_FORMACOES = 10;
	static final int MAXIMO_CURSOS = 50;
	private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

	private final PerfilRepository perfis;
	private final ExperienciaRepository experiencias;
	private final FormacaoRepository formacoes;
	private final CursoLivreRepository cursos;
	private final TecnologiaService tecnologias;
	private final UsuarioRepository usuarios;
	private final Clock clock;

	public record DadosPessoais(String apelido, String sobre, String cidade, String telefone, String linkedin,
			String github, String portfolio) {
	}

	public record MomentoAtual(SituacaoProfissional situacao, TempoExperiencia tempoExperiencia, String cargo,
			String empresa, AreaAtuacao area, NivelCarreira nivel, String fazHoje) {
	}

	public record DadosExperiencia(String cargo, String empresa, String inicio, String fim, Boolean atual,
			String descricao) {
	}

	public record DadosFormacao(NivelFormacao nivel, String curso, String instituicao, SituacaoFormacao situacao,
			Short anoInicio, Short anoConclusao, Short semestreAtual) {
	}

	public record DadosCurso(TipoCurso tipo, String nome, String instituicao, Short ano, Short cargaHoraria,
			String linkCredencial) {
	}

	public record DadosApresentacao(SituacaoProfissional situacao, String cargo, String curso, String sobre,
			List<Long> tecnologias) {
	}

	// ---------- leitura ----------

	@Transactional(readOnly = true)
	public Optional<Perfil> buscar(Long usuarioId) {
		return perfis.findById(usuarioId);
	}

	@Transactional(readOnly = true)
	public List<Experiencia> experiencias(Long usuarioId) {
		return experiencias.doUsuario(usuarioId);
	}

	@Transactional(readOnly = true)
	public List<Formacao> formacoes(Long usuarioId) {
		return formacoes.findByUsuarioIdOrderByAnoInicioDescIdDesc(usuarioId);
	}

	@Transactional(readOnly = true)
	public List<CursoLivre> cursos(Long usuarioId) {
		return cursos.findByUsuarioIdOrderByAnoDescIdDesc(usuarioId);
	}

	/** Percentual de seções preenchidas (10 itens), para a barra de Meu Perfil. */
	@Transactional(readOnly = true)
	public int completude(Long usuarioId) {
		Perfil p = perfis.findById(usuarioId).orElse(null);
		int feitos = 0;
		if (p != null) {
			feitos += p.getSobre() != null ? 1 : 0;
			feitos += p.getCidade() != null || p.getTelefone() != null ? 1 : 0;
			feitos += p.getLinkedin() != null || p.getGithub() != null || p.getPortfolio() != null ? 1 : 0;
			feitos += p.getSituacaoProfissional() != null ? 1 : 0;
			feitos += !p.getTecnologias().isEmpty() ? 1 : 0;
			feitos += !p.getInteresses().isEmpty() ? 1 : 0;
			feitos += !p.getObjetivos().isEmpty() ? 1 : 0;
		}
		feitos += experiencias.countByUsuarioId(usuarioId) > 0 ? 1 : 0;
		feitos += formacoes.countByUsuarioId(usuarioId) > 0 ? 1 : 0;
		feitos += cursos.countByUsuarioId(usuarioId) > 0 ? 1 : 0;
		return feitos * 10;
	}

	// ---------- abas ----------

	@Transactional
	public void salvarDadosPessoais(Long usuarioId, DadosPessoais d) {
		Perfil p = perfilOuNovo(usuarioId);
		p.dadosPessoais(Campos.texto(d.apelido(), 40, "Como prefere ser chamado(a)"),
				Campos.texto(d.sobre(), 500, "Sobre mim"),
				Campos.texto(d.cidade(), 80, "Cidade"),
				Campos.telefone(d.telefone()),
				Campos.url(d.linkedin(), "LinkedIn", Set.of("linkedin.com")),
				Campos.url(d.github(), "GitHub", Set.of("github.com")),
				Campos.url(d.portfolio(), "Portfólio ou site", Set.of()));
		perfis.save(p);
	}

	@Transactional
	public void salvarMomentoAtual(Long usuarioId, MomentoAtual d) {
		Perfil p = perfilOuNovo(usuarioId);
		p.momentoAtual(d.situacao(), d.tempoExperiencia(), Campos.texto(d.cargo(), 80, "Cargo ou função"),
				Campos.texto(d.empresa(), 100, "Empresa"), d.area(), d.nivel(),
				Campos.texto(d.fazHoje(), 500, "O que faço hoje"));
		perfis.save(p);
	}

	/** Troca a lista inteira: o que veio marcado no catálogo, com o nível e o "posso ajudar" de cada item. */
	@Transactional
	public void salvarTecnologias(Long usuarioId, Collection<Long> marcadas, Map<Long, NivelHabilidade> niveis,
			Set<Long> podeAjudar) {
		List<Long> ativas = tecnologias.filtrarAtivas(new LinkedHashSet<>(marcadas));
		if (ativas.size() > MAXIMO_TECNOLOGIAS) {
			throw new RegraNegocioException("Escolha até " + MAXIMO_TECNOLOGIAS + " tecnologias.");
		}
		Perfil p = perfilOuNovo(usuarioId);
		// Itens que o ADMIN desativou continuam guardados, mas não aparecem mais na tela.
		Map<Long, Tecnologia> atuais = tecnologias.porId(p.getTecnologias().stream().map(TecnologiaPerfil::getTecnologiaId).toList());
		List<TecnologiaPerfil> novas = new ArrayList<>(p.getTecnologias().stream()
				.filter(t -> atuais.get(t.getTecnologiaId()) != null && !atuais.get(t.getTecnologiaId()).isAtiva())
				.toList());
		for (Long id : ativas) {
			novas.add(new TecnologiaPerfil(id, niveis.get(id), podeAjudar.contains(id)));
		}
		p.trocarTecnologias(novas);
		perfis.save(p);
	}

	@Transactional
	public void removerTecnologia(Long usuarioId, Long tecnologiaId) {
		perfis.findById(usuarioId).ifPresent(p -> {
			p.trocarTecnologias(p.getTecnologias().stream().filter(t -> !t.getTecnologiaId().equals(tecnologiaId)).toList());
			perfis.save(p);
		});
	}

	@Transactional
	public void salvarObjetivosEInteresses(Long usuarioId, Collection<Objetivo> objetivos, Collection<Long> interesses) {
		Set<Objetivo> objs = objetivos == null || objetivos.isEmpty() ? EnumSet.noneOf(Objetivo.class) : EnumSet.copyOf(objetivos);
		if (objs.size() > MAXIMO_OBJETIVOS) {
			throw new RegraNegocioException("Marque até " + MAXIMO_OBJETIVOS + " objetivos.");
		}
		List<Long> ativas = tecnologias.filtrarAtivas(new LinkedHashSet<>(interesses == null ? List.of() : interesses));
		if (ativas.size() > MAXIMO_INTERESSES) {
			throw new RegraNegocioException("Escolha até " + MAXIMO_INTERESSES + " itens em Quero Aprender.");
		}
		Perfil p = perfilOuNovo(usuarioId);
		p.trocarObjetivos(objs);
		p.trocarInteresses(ativas);
		perfis.save(p);
	}

	@Transactional
	public void salvarExperiencia(Long usuarioId, Long id, DadosExperiencia d) {
		Experiencia e = id == null ? novoItem(experiencias.countByUsuarioId(usuarioId), MAXIMO_EXPERIENCIAS,
				"experiências", () -> Experiencia.nova(usuarioId)) : propria(experiencias.findById(id), usuarioId);
		LocalDate inicio = Campos.mes(d.inicio(), "Início", true);
		LocalDate fim = Boolean.TRUE.equals(d.atual()) ? null : Campos.mes(d.fim(), "Fim", true);
		if (fim != null && fim.isBefore(inicio)) {
			throw new RegraNegocioException("O fim não pode ser antes do início.");
		}
		if (inicio.isAfter(LocalDate.now(clock.withZone(FUSO)))) {
			throw new RegraNegocioException("O início não pode estar no futuro.");
		}
		e.preencher(Campos.obrigatorio(d.cargo(), 80, "Cargo ou função"), Campos.obrigatorio(d.empresa(), 100, "Empresa"),
				inicio, fim, Campos.texto(d.descricao(), 500, "O que fazia"));
		experiencias.save(e);
	}

	@Transactional
	public void removerExperiencia(Long usuarioId, Long id) {
		experiencias.delete(propria(experiencias.findById(id), usuarioId));
	}

	@Transactional
	public void salvarFormacao(Long usuarioId, Long id, DadosFormacao d) {
		Formacao f = id == null ? novoItem(formacoes.countByUsuarioId(usuarioId), MAXIMO_FORMACOES, "formações",
				() -> Formacao.nova(usuarioId)) : propria(formacoes.findById(id), usuarioId);
		if (d.nivel() == null || d.situacao() == null) {
			throw new RegraNegocioException("Escolha o nível e a situação da formação.");
		}
		int ano = anoAtual();
		Short inicio = Campos.ano(d.anoInicio(), "Ano de início", ano);
		Short conclusao = Campos.ano(d.anoConclusao(), "Ano de conclusão", ano);
		if (inicio != null && conclusao != null && conclusao < inicio) {
			throw new RegraNegocioException("A conclusão não pode ser antes do início.");
		}
		Short semestre = d.semestreAtual();
		if (semestre != null && (semestre < 1 || semestre > 20)) {
			throw new RegraNegocioException("Semestre atual: de 1 a 20.");
		}
		f.preencher(d.nivel(), Campos.obrigatorio(d.curso(), 120, "Curso"), Campos.texto(d.instituicao(), 120, "Instituição"),
				d.situacao(), inicio, conclusao, semestre);
		formacoes.save(f);
	}

	@Transactional
	public void removerFormacao(Long usuarioId, Long id) {
		formacoes.delete(propria(formacoes.findById(id), usuarioId));
	}

	@Transactional
	public void salvarCurso(Long usuarioId, Long id, DadosCurso d) {
		CursoLivre c = id == null ? novoItem(cursos.countByUsuarioId(usuarioId), MAXIMO_CURSOS, "cursos e certificações",
				() -> CursoLivre.novo(usuarioId)) : propria(cursos.findById(id), usuarioId);
		if (d.tipo() == null) {
			throw new RegraNegocioException("Escolha se é curso livre ou certificação.");
		}
		Short carga = d.cargaHoraria();
		if (carga != null && (carga < 1 || carga > 5000)) {
			throw new RegraNegocioException("Carga horária: de 1 a 5000 horas.");
		}
		c.preencher(d.tipo(), Campos.obrigatorio(d.nome(), 150, "Nome"),
				Campos.obrigatorio(d.instituicao(), 120, "Instituição ou plataforma"),
				Campos.ano(d.ano(), "Ano", anoAtual()), carga,
				Campos.url(d.linkCredencial(), "Link da credencial", Set.of()));
		cursos.save(c);
	}

	@Transactional
	public void removerCurso(Long usuarioId, Long id) {
		cursos.delete(propria(cursos.findById(id), usuarioId));
	}

	// ---------- apresentação rápida (depois do aceite do convite) ----------

	/** Chamado no aceite do convite pela tela: no primeiro acesso, a pessoa vê a apresentação rápida. */
	@Transactional
	public void marcarApresentacaoPendente(Long usuarioId) {
		Perfil p = perfilOuNovo(usuarioId);
		p.marcarApresentacaoPendente();
		perfis.save(p);
	}

	@Transactional(readOnly = true)
	public boolean apresentacaoPendente(Long usuarioId) {
		return perfis.findById(usuarioId).map(Perfil::isApresentacaoPendente).orElse(false);
	}

	@Transactional
	public void concluirApresentacao(Long usuarioId, DadosApresentacao d) {
		Perfil p = perfilOuNovo(usuarioId);
		p.apresentacao(d.situacao(), Campos.texto(d.cargo(), 80, "Cargo ou função"), Campos.texto(d.sobre(), 500, "Sobre mim"));
		List<Long> ativas = tecnologias.filtrarAtivas(new LinkedHashSet<>(d.tecnologias() == null ? List.of() : d.tecnologias()));
		if (ativas.size() > MAXIMO_TECNOLOGIAS) {
			throw new RegraNegocioException("Escolha até " + MAXIMO_TECNOLOGIAS + " tecnologias.");
		}
		Map<Long, TecnologiaPerfil> atuais = p.getTecnologias().stream()
				.collect(Collectors.toMap(TecnologiaPerfil::getTecnologiaId, Function.identity()));
		p.trocarTecnologias(ativas.stream()
				.map(id -> atuais.getOrDefault(id, new TecnologiaPerfil(id, NivelHabilidade.BASICO, false))).toList());
		String curso = Campos.texto(d.curso(), 120, "Curso atual");
		if (curso != null && formacoes.countByUsuarioId(usuarioId) == 0) {
			Formacao f = Formacao.nova(usuarioId);
			f.preencher(NivelFormacao.GRADUACAO, curso, null, SituacaoFormacao.EM_ANDAMENTO, null, null, null);
			formacoes.save(f);
		}
		p.concluirApresentacao();
		perfis.save(p);
	}

	@Transactional
	public void pularApresentacao(Long usuarioId) {
		perfis.findById(usuarioId).ifPresent(p -> {
			p.concluirApresentacao();
			perfis.save(p);
		});
	}

	// ---------- cartão ----------

	/** Cartão de um usuário ativo. Vazio se ele não preencheu nada. */
	@Transactional(readOnly = true)
	public Optional<CartaoPerfil> cartao(Long usuarioId) {
		return usuarios.findById(usuarioId).filter(Usuario::isAtivo).map(this::montarCartao);
	}

	private CartaoPerfil montarCartao(Usuario u) {
		Long id = u.getId();
		Perfil p = perfis.findById(id).orElse(null);
		List<Formacao> forms = formacoes(id);
		List<CursoLivre> todos = cursos(id);
		List<ItemTecnologia> ajuda = new ArrayList<>();
		List<ItemTecnologia> conhece = new ArrayList<>();
		List<String> aprender = new ArrayList<>();
		if (p != null) {
			Set<Long> ids = new HashSet<>(p.getInteresses());
			p.getTecnologias().forEach(t -> ids.add(t.getTecnologiaId()));
			Map<Long, Tecnologia> mapa = tecnologias.porId(ids);
			p.getTecnologias().stream()
					.filter(t -> mapa.containsKey(t.getTecnologiaId()) && mapa.get(t.getTecnologiaId()).isAtiva())
					.sorted(Comparator.comparing((TecnologiaPerfil t) -> t.getNivel()).reversed()
							.thenComparing(t -> mapa.get(t.getTecnologiaId()).getNome()))
					.forEach(t -> (t.isPodeAjudar() ? ajuda : conhece)
							.add(new ItemTecnologia(mapa.get(t.getTecnologiaId()).getNome(), t.getNivel())));
			p.getInteresses().stream().map(mapa::get).filter(t -> t != null && t.isAtiva()).map(Tecnologia::getNome)
					.sorted().forEach(aprender::add);
		}
		return new CartaoPerfil(id, u.getNome(), LayoutAdvice.iniciais(u.getNome()), u.temPapel(Papel.PROFESSOR),
				titulo(p, forms), p == null ? null : p.getCidade(), p == null ? null : p.getSobre(), ajuda, conhece, aprender,
				experiencias(id), forms,
				todos.stream().filter(c -> c.getTipo() == TipoCurso.CERTIFICACAO).toList(),
				todos.stream().filter(c -> c.getTipo() == TipoCurso.CURSO).toList(),
				p == null ? List.of() : p.getObjetivos().stream().sorted().toList(),
				u.getEmail(), p == null ? null : p.getTelefone(), p == null ? null : p.getLinkedin(),
				p == null ? null : p.getGithub(), p == null ? null : p.getPortfolio());
	}

	/** "Estagiária de Testes na Softway · Ciência da Computação, 4º semestre". */
	static String titulo(Perfil p, List<Formacao> forms) {
		List<String> partes = new ArrayList<>();
		if (p != null && p.getCargo() != null) {
			partes.add(p.getCargo() + (p.getEmpresa() != null ? " na " + p.getEmpresa() : ""));
		} else if (p != null && p.getSituacaoProfissional() != null) {
			partes.add(p.getSituacaoProfissional().getResumo());
		}
		forms.stream().filter(Formacao::isEmAndamento).findFirst().ifPresent(f -> partes.add(f.getCurso()
				+ (f.getSemestreAtual() != null ? ", " + f.getSemestreAtual() + "º semestre" : "")));
		return partes.isEmpty() ? null : String.join(" · ", partes);
	}

	// ---------- resumo da turma (equipe) ----------

	public record Contagem(String rotulo, long quantidade, int percentual) {
	}

	public record LinhaAluno(Long usuarioId, String nome, String situacao, String atuacao, List<ItemTecnologia> tecnologias,
			List<String> interesses, Instant atualizadoEm) {
	}

	public record ResumoTurma(int total, int preenchidos, List<Contagem> situacoes, List<Contagem> tecnologias,
			List<Contagem> interesses, List<Contagem> objetivos, List<LinhaAluno> alunos) {

		public int getPercentualPreenchido() {
			return total == 0 ? 0 : Math.round(preenchidos * 100f / total);
		}
	}

	/**
	 * Resumo do que os alunos declararam. Os filtros (ids do catálogo) restringem só a lista de alunos.
	 * @param alunos id e nome dos alunos da turma
	 */
	@Transactional(readOnly = true)
	public ResumoTurma resumoTurma(Map<Long, String> alunos, Long filtroSabe, Long filtroAprender,
			SituacaoProfissional filtroSituacao) {
		Map<Long, Perfil> porUsuario = perfis.findByUsuarioIdIn(alunos.keySet()).stream()
				.collect(Collectors.toMap(Perfil::getUsuarioId, Function.identity()));
		Set<Long> ids = new HashSet<>();
		porUsuario.values().forEach(p -> {
			p.getTecnologias().forEach(t -> ids.add(t.getTecnologiaId()));
			ids.addAll(p.getInteresses());
		});
		Map<Long, Tecnologia> mapa = tecnologias.porId(ids);
		var preenchidos = porUsuario.values().stream().filter(PerfilService::preenchido).toList();
		int base = preenchidos.size();

		Map<String, Long> situacoes = new LinkedHashMap<>();
		for (SituacaoProfissional s : SituacaoProfissional.values()) {
			long n = preenchidos.stream().filter(p -> p.getSituacaoProfissional() == s).count();
			if (n > 0) {
				situacoes.put(s.getResumo(), n);
			}
		}
		Map<String, Long> tecs = contarNomes(preenchidos.stream()
				.flatMap(p -> p.getTecnologias().stream().map(TecnologiaPerfil::getTecnologiaId)), mapa);
		Map<String, Long> inter = contarNomes(preenchidos.stream().flatMap(p -> p.getInteresses().stream()), mapa);
		Map<String, Long> objs = new LinkedHashMap<>();
		for (Objetivo o : Objetivo.values()) {
			long n = preenchidos.stream().filter(p -> p.getObjetivos().contains(o)).count();
			if (n > 0) {
				objs.put(o.getRotulo(), n);
			}
		}

		List<LinhaAluno> linhas = alunos.entrySet().stream()
				.filter(e -> {
					Perfil p = porUsuario.get(e.getKey());
					if (filtroSituacao != null && (p == null || p.getSituacaoProfissional() != filtroSituacao)) {
						return false;
					}
					if (filtroSabe != null && (p == null || p.getTecnologias().stream().noneMatch(t -> t.getTecnologiaId().equals(filtroSabe)))) {
						return false;
					}
					return filtroAprender == null || (p != null && p.getInteresses().contains(filtroAprender));
				})
				.map(e -> linha(e.getKey(), e.getValue(), porUsuario.get(e.getKey()), mapa))
				.sorted(Comparator.comparing(LinhaAluno::nome, String.CASE_INSENSITIVE_ORDER))
				.toList();
		return new ResumoTurma(alunos.size(), base, ordenadas(situacoes, base, false), ordenadas(tecs, base, true),
				ordenadas(inter, base, true), ordenadas(objs, base, true), linhas);
	}

	private static boolean preenchido(Perfil p) {
		return p.getSituacaoProfissional() != null || !p.getTecnologias().isEmpty() || !p.getInteresses().isEmpty()
				|| !p.getObjetivos().isEmpty();
	}

	private static Map<String, Long> contarNomes(java.util.stream.Stream<Long> ids, Map<Long, Tecnologia> mapa) {
		return ids.map(mapa::get).filter(t -> t != null && t.isAtiva())
				.collect(Collectors.groupingBy(Tecnologia::getNome, Collectors.counting()));
	}

	private static List<Contagem> ordenadas(Map<String, Long> mapa, int base, boolean ordenar) {
		var stream = mapa.entrySet().stream();
		if (ordenar) {
			stream = stream.sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()));
		}
		return stream.limit(8).map(e -> new Contagem(e.getKey(), e.getValue(),
				base == 0 ? 0 : Math.round(e.getValue() * 100f / base))).toList();
	}

	private static LinhaAluno linha(Long id, String nome, Perfil p, Map<Long, Tecnologia> mapa) {
		if (p == null) {
			return new LinhaAluno(id, nome, null, null, List.of(), List.of(), null);
		}
		String atuacao = p.getArea() == null ? null
				: p.getArea().getRotulo() + (p.getNivel() != null ? " · " + p.getNivel().getRotulo() : "");
		List<ItemTecnologia> tecs = p.getTecnologias().stream()
				.filter(t -> mapa.containsKey(t.getTecnologiaId()) && mapa.get(t.getTecnologiaId()).isAtiva())
				.sorted(Comparator.comparing(TecnologiaPerfil::getNivel).reversed())
				.limit(4).map(t -> new ItemTecnologia(mapa.get(t.getTecnologiaId()).getNome(), t.getNivel())).toList();
		List<String> inter = p.getInteresses().stream().map(mapa::get).filter(t -> t != null && t.isAtiva())
				.map(Tecnologia::getNome).sorted().limit(4).toList();
		return new LinhaAluno(id, nome, p.getSituacaoProfissional() == null ? null : p.getSituacaoProfissional().getResumo(),
				atuacao, tecs, inter, p.getAlteradoEm());
	}

	// ---------- apoio ----------

	private Perfil perfilOuNovo(Long usuarioId) {
		return perfis.findById(usuarioId).orElseGet(() -> Perfil.novo(usuarioId));
	}

	private int anoAtual() {
		return LocalDate.now(clock.withZone(FUSO)).getYear();
	}

	private static <T> T novoItem(long quantos, int maximo, String nome, java.util.function.Supplier<T> criar) {
		if (quantos >= maximo) {
			throw new RegraNegocioException("Limite de " + maximo + " " + nome + " atingido.");
		}
		return criar.get();
	}

	private static <T> T propria(Optional<T> item, Long usuarioId) {
		return item.filter(i -> usuarioId.equals(dono(i)))
				.orElseThrow(() -> new RegraNegocioException("Item não encontrado."));
	}

	private static Long dono(Object item) {
		return switch (item) {
			case Experiencia e -> e.getUsuarioId();
			case Formacao f -> f.getUsuarioId();
			case CursoLivre c -> c.getUsuarioId();
			default -> null;
		};
	}
}
