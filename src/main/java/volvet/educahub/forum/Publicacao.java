package volvet.educahub.forum;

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

/** Publicação da linha do tempo do fórum. Exclusão é lógica: some da tela, fica para auditoria. */
@Getter
@Entity
@Table(name = "publicacao")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Publicacao extends EntidadeAuditavel {

	public static final int MAX_TITULO = 150;
	public static final int MAX_TEXTO = 10000;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "turma_id", nullable = false, updatable = false)
	private Long turmaId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 15, updatable = false)
	private TipoPublicacao tipo;

	@Column(nullable = false, length = MAX_TITULO)
	private String titulo;

	@Column(nullable = false, length = MAX_TEXTO)
	private String texto;

	@Column(name = "autor_id", nullable = false, updatable = false)
	private Long autorId;

	@Column(nullable = false)
	private boolean fixada;

	@Column(name = "editada_em")
	private Instant editadaEm;

	@Column(name = "editada_por")
	private Long editadaPor;

	@Column(name = "excluida_em")
	private Instant excluidaEm;

	@Column(name = "excluida_por")
	private Long excluidaPor;

	static Publicacao nova(Long turmaId, TipoPublicacao tipo, String titulo, String texto, Long autorId) {
		var p = new Publicacao();
		p.turmaId = turmaId;
		p.tipo = tipo;
		p.titulo = titulo;
		p.texto = texto;
		p.autorId = autorId;
		return p;
	}

	void editar(String titulo, String texto, Long por, Instant quando) {
		this.titulo = titulo;
		this.texto = texto;
		this.editadaPor = por;
		this.editadaEm = quando;
	}

	void excluir(Long por, Instant quando) {
		this.excluidaPor = por;
		this.excluidaEm = quando;
		this.fixada = false;
	}

	void fixar(boolean fixar) {
		this.fixada = fixar;
	}

	public boolean isComunicado() {
		return tipo == TipoPublicacao.COMUNICADO;
	}

	public boolean isEditada() {
		return editadaEm != null;
	}

	public boolean isExcluida() {
		return excluidaEm != null;
	}
}
