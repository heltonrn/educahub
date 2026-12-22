package volvet.educahub.perfil;

import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import volvet.educahub.compartilhado.auditoria.EntidadeAuditavel;

/**
 * Perfil do usuário (1:1). Tudo opcional. Experiências, formações e cursos ficam em tabelas próprias.
 * Visível para qualquer usuário logado (decisão de 15/12).
 */
@Getter
@Entity
@Table(name = "perfil")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Perfil extends EntidadeAuditavel {

	@Id
	@Column(name = "usuario_id")
	private Long usuarioId;

	private String apelido;
	private String sobre;
	private String cidade;
	private String telefone;
	private String linkedin;
	private String github;
	private String portfolio;

	@Enumerated(EnumType.STRING)
	@Column(name = "situacao_profissional")
	private SituacaoProfissional situacaoProfissional;

	@Enumerated(EnumType.STRING)
	@Column(name = "tempo_experiencia")
	private TempoExperiencia tempoExperiencia;

	private String cargo;
	private String empresa;

	@Enumerated(EnumType.STRING)
	private AreaAtuacao area;

	@Enumerated(EnumType.STRING)
	private NivelCarreira nivel;

	@Column(name = "faz_hoje")
	private String fazHoje;

	@Column(name = "apresentacao_pendente", nullable = false)
	private boolean apresentacaoPendente;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "perfil_tecnologia", joinColumns = @JoinColumn(name = "usuario_id"))
	private Set<TecnologiaPerfil> tecnologias = new LinkedHashSet<>();

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "perfil_interesse", joinColumns = @JoinColumn(name = "usuario_id"))
	@Column(name = "tecnologia_id", nullable = false)
	private Set<Long> interesses = new HashSet<>();

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "perfil_objetivo", joinColumns = @JoinColumn(name = "usuario_id"))
	@Column(name = "objetivo", nullable = false, length = 30)
	@Enumerated(EnumType.STRING)
	private Set<Objetivo> objetivos = EnumSet.noneOf(Objetivo.class);

	static Perfil novo(Long usuarioId) {
		var perfil = new Perfil();
		perfil.usuarioId = usuarioId;
		return perfil;
	}

	void dadosPessoais(String apelido, String sobre, String cidade, String telefone, String linkedin, String github,
			String portfolio) {
		this.apelido = apelido;
		this.sobre = sobre;
		this.cidade = cidade;
		this.telefone = telefone;
		this.linkedin = linkedin;
		this.github = github;
		this.portfolio = portfolio;
	}

	void momentoAtual(SituacaoProfissional situacao, TempoExperiencia tempo, String cargo, String empresa,
			AreaAtuacao area, NivelCarreira nivel, String fazHoje) {
		this.situacaoProfissional = situacao;
		this.tempoExperiencia = tempo;
		this.cargo = cargo;
		this.empresa = empresa;
		boolean atua = situacao != null && situacao.atuaEmTi();
		this.area = atua ? area : null;
		this.nivel = atua ? nivel : null;
		this.fazHoje = fazHoje;
	}

	/** Usado pela apresentação rápida: mexe só no que ela mostra. */
	void apresentacao(SituacaoProfissional situacao, String cargo, String sobre) {
		this.situacaoProfissional = situacao;
		if (situacao == null || !situacao.atuaEmTi()) {
			this.area = null;
			this.nivel = null;
		}
		this.cargo = cargo;
		this.sobre = sobre;
	}

	void trocarTecnologias(Collection<TecnologiaPerfil> novas) {
		tecnologias.clear();
		tecnologias.addAll(novas);
	}

	void trocarInteresses(Collection<Long> ids) {
		interesses.clear();
		interesses.addAll(ids);
	}

	void trocarObjetivos(Collection<Objetivo> novos) {
		objetivos.clear();
		objetivos.addAll(novos);
	}

	void marcarApresentacaoPendente() {
		this.apresentacaoPendente = true;
	}

	void concluirApresentacao() {
		this.apresentacaoPendente = false;
	}
}
