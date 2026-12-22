package volvet.educahub.conteudo;

import java.net.URI;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.conteudo.armazenamento.Arquivo;
import volvet.educahub.conteudo.armazenamento.ArquivoService;
import volvet.educahub.notificacao.AvisosTurma;
import volvet.educahub.notificacao.TipoNotificacao;
import volvet.educahub.turma.MatriculaService;
import volvet.educahub.turma.PreferenciasEmail;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/**
 * Tópicos e materiais da turma. Só o professor responsável altera, e só com a turma ativa.
 * O aluno vê apenas o que está publicado (tópico e material).
 */
@Service
@RequiredArgsConstructor
public class ConteudoService {

	static final int MAX_TEXTO = 100_000;

	private final TopicoRepository topicos;
	private final MaterialRepository materiais;
	private final TurmaService turmas;
	private final MatriculaService matriculas;
	private final ArquivoService arquivos;
	private final SanitizadorHtml sanitizador;
	private final AvisosTurma avisos;
	private final Clock clock;

	/** Tópico com os seus materiais, já na ordem. */
	public record TopicoComMateriais(Topico topico, List<Material> materiais) {
	}

	// ---------- Leitura ----------

	/** Linha da lista "Materiais": o material e o título do tópico. */
	public record MaterialRecente(Material material, String topico) {
	}

	/**
	 * Materiais recentes das turmas informadas (a autorização das turmas é de quem chama).
	 * @param todos true para a equipe (inclui rascunhos); false para alunos
	 */
	@Transactional(readOnly = true)
	public List<MaterialRecente> recentes(java.util.Collection<Long> turmaIds, boolean todos, int limite) {
		if (turmaIds.isEmpty()) {
			return List.of();
		}
		List<Material> lista = materiais.recentes(turmaIds, todos, org.springframework.data.domain.PageRequest.of(0, limite));
		Map<Long, String> titulos = new java.util.HashMap<>();
		topicos.findAllById(lista.stream().map(Material::getTopicoId).collect(java.util.stream.Collectors.toSet()))
				.forEach(t -> titulos.put(t.getId(), t.getTitulo()));
		return lista.stream().map(m -> new MaterialRecente(m, titulos.get(m.getTopicoId()))).toList();
	}

	@Transactional(readOnly = true)
	public List<TopicoComMateriais> doProfessor(Long turmaId, Long professorId) {
		turmas.daEquipe(turmaId, professorId);
		return montar(topicos.findByTurmaIdOrderByOrdemAscIdAsc(turmaId), materiais.findByTurmaIdOrderByOrdemAscIdAsc(turmaId), false);
	}

	/** Conteúdo publicado, para quem tem acesso de aluno (inclusive em turma encerrada). */
	@Transactional(readOnly = true)
	public List<TopicoComMateriais> publicado(Long turmaId) {
		return montar(topicos.findByTurmaIdAndPublicadoTrueOrderByOrdemAscIdAsc(turmaId),
				materiais.findByTurmaIdOrderByOrdemAscIdAsc(turmaId), true);
	}

	@Transactional(readOnly = true)
	public Map<Long, Arquivo> arquivosDe(List<TopicoComMateriais> conteudo) {
		return conteudo.stream().flatMap(t -> t.materiais().stream())
				.filter(m -> m.getArquivoId() != null)
				.collect(Collectors.toMap(Material::getArquivoId, m -> arquivos.buscar(m.getArquivoId())));
	}

	@Transactional(readOnly = true)
	public Topico topico(Long turmaId, Long topicoId, Long professorId) {
		turmas.daEquipe(turmaId, professorId);
		return topicoDaTurma(turmaId, topicoId);
	}

	@Transactional(readOnly = true)
	public Material material(Long turmaId, Long materialId, Long professorId) {
		turmas.daEquipe(turmaId, professorId);
		return materialDaTurma(turmaId, materialId);
	}

	/**
	 * Arquivo de um material, se o usuário pode baixá-lo: o professor da turma, ou quem tem acesso
	 * de aluno a um material publicado de tópico publicado. Nos demais casos, 404.
	 */
	@Transactional(readOnly = true)
	public Arquivo arquivoParaBaixar(Long materialId, Long usuarioId) {
		Material material = materiais.findById(materialId).filter(m -> m.getTipo() == TipoMaterial.ARQUIVO)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		Turma turma = turmas.buscar(material.getTurmaId());
		boolean professor = turma.getProfessorId().equals(usuarioId) || turmas.ehAssistente(turma.getId(), usuarioId);
		boolean aluno = material.isPublicado()
				&& topicos.findById(material.getTopicoId()).map(Topico::isPublicado).orElse(false)
				&& matriculas.temAcesso(turma.getId(), usuarioId);
		if (!professor && !aluno) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		}
		return arquivos.buscar(material.getArquivoId());
	}

	// ---------- Tópicos ----------

	@Transactional
	public Topico criarTopico(Long turmaId, Long professorId, String titulo, String descricao) {
		turmas.ativaDaEquipe(turmaId, professorId);
		return topicos.save(Topico.novo(turmaId, tituloTopico(titulo), opcional(descricao, 500, "A descrição"),
				topicos.maiorOrdem(turmaId) + 1));
	}

	@Transactional
	public void editarTopico(Long turmaId, Long topicoId, Long professorId, String titulo, String descricao) {
		turmas.ativaDaEquipe(turmaId, professorId);
		Topico topico = topicoDaTurma(turmaId, topicoId);
		topico.alterar(tituloTopico(titulo), opcional(descricao, 500, "A descrição"));
		topicos.save(topico);
	}

	@Transactional
	public void publicarTopico(Long turmaId, Long topicoId, Long professorId, boolean publicar) {
		turmas.ativaDaEquipe(turmaId, professorId);
		Topico topico = topicoDaTurma(turmaId, topicoId);
		boolean primeira = publicar && topico.getPublicadoEm() == null;
		topico.publicar(publicar, clock.instant());
		topicos.save(topico);
		if (primeira) {
			avisos.paraAlunos(turmas.buscar(turmaId), PreferenciasEmail.Evento.NOVO_MATERIAL, TipoNotificacao.NOVO_MATERIAL,
					"Novo Tópico: " + topico.getTitulo(), "Há conteúdo novo na turma.", "/aluno/turmas/" + turmaId, null);
		}
	}

	@Transactional
	public void moverTopico(Long turmaId, Long topicoId, Long professorId, boolean subir) {
		turmas.ativaDaEquipe(turmaId, professorId);
		topicoDaTurma(turmaId, topicoId);
		mover(topicos.findByTurmaIdOrderByOrdemAscIdAsc(turmaId), topicoId, subir, Topico::getId);
	}

	/** Só exclui tópico vazio: os materiais precisam ser removidos antes, um a um. */
	@Transactional
	public void excluirTopico(Long turmaId, Long topicoId, Long professorId) {
		turmas.ativaDaEquipe(turmaId, professorId);
		Topico topico = topicoDaTurma(turmaId, topicoId);
		if (materiais.countByTopicoId(topicoId) > 0) {
			throw new RegraNegocioException("Remova os materiais do tópico antes de excluí-lo.");
		}
		topicos.delete(topico);
	}

	// ---------- Materiais ----------

	@Transactional
	public Material criarMaterial(Long turmaId, Long topicoId, Long professorId, TipoMaterial tipo, DadosMaterial dados,
			MultipartFile arquivo, boolean publicar) {
		Turma turma = turmas.ativaDaEquipe(turmaId, professorId);
		Topico topico = topicoDaTurma(turmaId, topicoId);
		if (tipo == null) {
			throw new RegraNegocioException("Escolha o tipo de material.");
		}
		Material material = Material.novo(turmaId, topicoId, tipo, materiais.maiorOrdem(topicoId) + 1);
		aplicar(material, dados);
		if (tipo == TipoMaterial.ARQUIVO) {
			material.definirArquivo(arquivos.receber(turmaId, turma.getProfessorId(), arquivo).getId());
		}
		material.publicar(publicar, clock.instant());
		Material salvo = materiais.save(material);
		if (publicar && topico.isPublicado()) {
			avisarNovoMaterial(turma, salvo);
		}
		return salvo;
	}

	@Transactional
	public void editarMaterial(Long turmaId, Long materialId, Long professorId, DadosMaterial dados, MultipartFile novoArquivo) {
		Turma turma = turmas.ativaDaEquipe(turmaId, professorId);
		Material material = materialDaTurma(turmaId, materialId);
		aplicar(material, dados);
		if (material.getTipo() == TipoMaterial.ARQUIVO && novoArquivo != null && !novoArquivo.isEmpty()) {
			Long anterior = material.getArquivoId();
			material.definirArquivo(arquivos.receber(turmaId, turma.getProfessorId(), novoArquivo).getId());
			materiais.saveAndFlush(material);
			arquivos.remover(anterior);
			avisarAlteracao(turma, material);
			return;
		}
		materiais.save(material);
		avisarAlteracao(turma, material);
	}

	@Transactional
	public void publicarMaterial(Long turmaId, Long materialId, Long professorId, boolean publicar) {
		turmas.ativaDaEquipe(turmaId, professorId);
		Material material = materialDaTurma(turmaId, materialId);
		boolean primeira = publicar && material.getPublicadoEm() == null;
		material.publicar(publicar, clock.instant());
		materiais.save(material);
		if (primeira && topicoDaTurma(turmaId, material.getTopicoId()).isPublicado()) {
			avisarNovoMaterial(turmas.buscar(turmaId), material);
		}
	}

	@Transactional
	public void moverMaterial(Long turmaId, Long materialId, Long professorId, boolean subir) {
		turmas.ativaDaEquipe(turmaId, professorId);
		Material material = materialDaTurma(turmaId, materialId);
		mover(materiais.findByTopicoIdOrderByOrdemAscIdAsc(material.getTopicoId()), materialId, subir, Material::getId);
	}

	/** Exclui o material; se for arquivo, o espaço é liberado. */
	@Transactional
	public void excluirMaterial(Long turmaId, Long materialId, Long professorId) {
		turmas.ativaDaEquipe(turmaId, professorId);
		Material material = materialDaTurma(turmaId, materialId);
		Long arquivoId = material.getArquivoId();
		materiais.delete(material);
		materiais.flush();
		if (arquivoId != null) {
			arquivos.remover(arquivoId);
		}
	}

	// ---------- Regras internas ----------

	private void avisarNovoMaterial(Turma turma, Material material) {
		avisos.paraAlunos(turma, PreferenciasEmail.Evento.NOVO_MATERIAL, TipoNotificacao.NOVO_MATERIAL,
				"Novo Material: " + material.getTitulo(), "Disponível na turma " + turma.getNome() + ".",
				"/aluno/turmas/" + turma.getId(), null);
	}

	/** Só avisa alteração do que o aluno já vê (material e tópico publicados). */
	private void avisarAlteracao(Turma turma, Material material) {
		if (material.isPublicado() && topicoDaTurma(turma.getId(), material.getTopicoId()).isPublicado()) {
			avisos.paraAlunos(turma, PreferenciasEmail.Evento.MATERIAL_ALTERADO, TipoNotificacao.MATERIAL_ALTERADO,
					"Material Atualizado: " + material.getTitulo(), "O material foi atualizado pela equipe da turma.",
					"/aluno/turmas/" + turma.getId(), null);
		}
	}

	private void aplicar(Material material, DadosMaterial dados) {
		String titulo = dados.titulo() == null ? "" : dados.titulo().strip();
		if (titulo.isEmpty()) {
			throw new RegraNegocioException("Informe o título do material.");
		}
		if (titulo.length() > 200) {
			throw new RegraNegocioException("O título pode ter até 200 caracteres.");
		}
		material.alterarDados(titulo, opcional(dados.descricao(), 500, "A descrição"));
		switch (material.getTipo()) {
			case LINK -> material.definirUrl(urlValida(dados.url()), null);
			case VIDEO -> {
				String url = urlValida(dados.url());
				material.definirUrl(url, VideoYoutube.idDoVideo(url).orElse(null));
			}
			case TEXTO -> material.definirTexto(textoValido(dados.conteudo()));
			case ARQUIVO -> {
				// o arquivo é tratado à parte
			}
		}
	}

	private String textoValido(String html) {
		String limpo = sanitizador.limpar(html);
		if (!sanitizador.temTexto(limpo)) {
			throw new RegraNegocioException("Escreva o conteúdo do texto.");
		}
		if (limpo.length() > MAX_TEXTO) {
			throw new RegraNegocioException("O texto ficou grande demais. Divida em mais de um material.");
		}
		return limpo;
	}

	static String urlValida(String url) {
		String valor = url == null ? "" : url.strip();
		if (valor.isEmpty()) {
			throw new RegraNegocioException("Informe o endereço (URL).");
		}
		if (valor.length() > 2000) {
			throw new RegraNegocioException("O endereço pode ter até 2000 caracteres.");
		}
		try {
			URI uri = URI.create(valor);
			String esquema = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
			if ((esquema.equals("http") || esquema.equals("https")) && uri.getHost() != null) {
				return valor;
			}
		} catch (RuntimeException ex) {
			// cai na mensagem abaixo
		}
		throw new RegraNegocioException("Informe um endereço completo, começando com https://");
	}

	private static String tituloTopico(String titulo) {
		String valor = titulo == null ? "" : titulo.strip();
		if (valor.isEmpty()) {
			throw new RegraNegocioException("Informe o título do tópico.");
		}
		if (valor.length() > 150) {
			throw new RegraNegocioException("O título pode ter até 150 caracteres.");
		}
		return valor;
	}

	private static String opcional(String texto, int maximo, String campo) {
		if (texto == null || texto.isBlank()) {
			return null;
		}
		String valor = texto.strip();
		if (valor.length() > maximo) {
			throw new RegraNegocioException(campo + " pode ter até " + maximo + " caracteres.");
		}
		return valor;
	}

	private Topico topicoDaTurma(Long turmaId, Long topicoId) {
		return topicos.findById(topicoId).filter(t -> t.getTurmaId().equals(turmaId))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}

	private Material materialDaTurma(Long turmaId, Long materialId) {
		return materiais.findById(materialId).filter(m -> m.getTurmaId().equals(turmaId))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}

	/** Troca a posição com o vizinho e renumera a lista (1, 2, 3...). */
	private static <T extends Ordenavel> void mover(List<T> lista, Long id, boolean subir, java.util.function.Function<T, Long> idDe) {
		List<T> ordem = new ArrayList<>(lista);
		int i = 0;
		while (i < ordem.size() && !idDe.apply(ordem.get(i)).equals(id)) {
			i++;
		}
		int j = subir ? i - 1 : i + 1;
		if (i >= ordem.size() || j < 0 || j >= ordem.size()) {
			return;
		}
		T item = ordem.remove(i);
		ordem.add(j, item);
		for (int k = 0; k < ordem.size(); k++) {
			ordem.get(k).setOrdem(k + 1);
		}
	}

	private static List<TopicoComMateriais> montar(List<Topico> lista, List<Material> todos, boolean soPublicados) {
		Map<Long, List<Material>> porTopico = todos.stream()
				.filter(m -> !soPublicados || m.isPublicado())
				.collect(Collectors.groupingBy(Material::getTopicoId));
		return lista.stream().map(t -> new TopicoComMateriais(t, porTopico.getOrDefault(t.getId(), List.of()))).toList();
	}
}
