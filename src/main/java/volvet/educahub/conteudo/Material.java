package volvet.educahub.conteudo;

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

/**
 * Recurso didático de um tópico: arquivo, vídeo, link ou texto.
 * O aluno só vê o material publicado de um tópico publicado.
 */
@Getter
@Entity
@Table(name = "material")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Material extends EntidadeAuditavel implements Ordenavel {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "topico_id", nullable = false)
	private Long topicoId;

	@Column(name = "turma_id", nullable = false, updatable = false)
	private Long turmaId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20, updatable = false)
	private TipoMaterial tipo;

	@Column(nullable = false, length = 200)
	private String titulo;

	@Column(length = 500)
	private String descricao;

	/** VIDEO e LINK. */
	@Column(length = 2000)
	private String url;

	/** VIDEO do YouTube: id do vídeo, para incorporar sem cookies. Nulo para outros serviços. */
	@Column(name = "video_id", length = 20)
	private String videoId;

	/** TEXTO: HTML já sanitizado. */
	@Column(name = "conteudo_html")
	private String conteudoHtml;

	/** ARQUIVO. */
	@Column(name = "arquivo_id")
	private Long arquivoId;

	@Column(nullable = false)
	private int ordem;

	@Column(nullable = false)
	private boolean publicado;

	@Column(name = "publicado_em")
	private Instant publicadoEm;

	static Material novo(Long turmaId, Long topicoId, TipoMaterial tipo, int ordem) {
		var material = new Material();
		material.turmaId = turmaId;
		material.topicoId = topicoId;
		material.tipo = tipo;
		material.ordem = ordem;
		return material;
	}

	void alterarDados(String titulo, String descricao) {
		this.titulo = titulo;
		this.descricao = descricao;
	}

	void definirUrl(String url, String videoId) {
		this.url = url;
		this.videoId = videoId;
	}

	void definirTexto(String html) {
		this.conteudoHtml = html;
	}

	void definirArquivo(Long arquivoId) {
		this.arquivoId = arquivoId;
	}

	void publicar(boolean publicar, Instant quando) {
		if (publicar && !this.publicado) {
			this.publicadoEm = quando;
		}
		this.publicado = publicar;
	}

	public String getUrlIncorporada() {
		return videoId == null ? null : VideoYoutube.urlIncorporada(videoId);
	}

	@Override
	public void setOrdem(int ordem) {
		this.ordem = ordem;
	}
}
