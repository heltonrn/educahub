package volvet.educahub.turma;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import volvet.educahub.compartilhado.auditoria.EntidadeAuditavel;

/** Turma: unidade central. Tem exatamente um professor responsável (quem criou). */
@Getter
@Entity
@Table(name = "turma")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Turma extends EntidadeAuditavel {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20, updatable = false)
	private TipoTurma tipo;

	@Column(nullable = false, length = 150)
	private String nome;

	@Column(nullable = false, length = 150)
	private String disciplina;

	@Column(length = 30)
	private String codigo;

	@Column(length = 2000)
	private String descricao;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private CorTurma cor;

	@Column(name = "professor_id", nullable = false, updatable = false)
	private Long professorId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private SituacaoTurma situacao;

	@Column(name = "encerrada_em")
	private Instant encerradaEm;

	@Column(name = "encerrada_por")
	private Long encerradaPor;

	@Column(name = "email_novo_material", nullable = false)
	private boolean emailNovoMaterial = true;

	@Column(name = "email_material_alterado", nullable = false)
	private boolean emailMaterialAlterado;

	@Column(name = "email_novo_simulado", nullable = false)
	private boolean emailNovoSimulado = true;

	@Column(name = "email_novo_comunicado", nullable = false)
	private boolean emailNovoComunicado = true;

	@Column(name = "email_nova_publicacao", nullable = false)
	private boolean emailNovaPublicacao;

	@Column(name = "email_novo_comentario", nullable = false)
	private boolean emailNovoComentario;

	public PreferenciasEmail getPreferenciasEmail() {
		return new PreferenciasEmail(emailNovoMaterial, emailMaterialAlterado, emailNovoSimulado, emailNovoComunicado,
				emailNovaPublicacao, emailNovoComentario);
	}

	void definirPreferencias(PreferenciasEmail p) {
		this.emailNovoMaterial = p.novoMaterial();
		this.emailMaterialAlterado = p.materialAlterado();
		this.emailNovoSimulado = p.novoSimulado();
		this.emailNovoComunicado = p.novoComunicado();
		this.emailNovaPublicacao = p.novaPublicacao();
		this.emailNovoComentario = p.novoComentario();
	}

	static Turma regular(DadosTurma dados, Long professorId) {
		return nova(TipoTurma.REGULAR, dados, professorId);
	}

	static Turma nova(TipoTurma tipo, DadosTurma dados, Long professorId) {
		var turma = new Turma();
		turma.tipo = tipo;
		turma.professorId = professorId;
		turma.situacao = SituacaoTurma.ATIVA;
		turma.aplicar(dados);
		return turma;
	}

	void aplicar(DadosTurma dados) {
		this.nome = dados.nome();
		this.disciplina = dados.disciplina();
		this.codigo = dados.codigo();
		this.descricao = dados.descricao();
		this.cor = dados.cor();
	}

	void encerrar(Long usuarioId, Instant quando) {
		this.situacao = SituacaoTurma.ENCERRADA;
		this.encerradaPor = usuarioId;
		this.encerradaEm = quando;
	}

	public boolean isComplementar() {
		return tipo == TipoTurma.COMPLEMENTAR;
	}

	public boolean isAtiva() {
		return situacao == SituacaoTurma.ATIVA;
	}
}
