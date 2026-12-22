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

/** Texto anterior de um conteúdo editado (auditoria interna; não aparece aos participantes). */
@Getter
@Entity
@Table(name = "versao_conteudo")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VersaoConteudo {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "alvo_tipo", nullable = false, length = 15)
	private TipoAlvo alvoTipo;

	@Column(name = "alvo_id", nullable = false)
	private Long alvoId;

	@Column(length = 150)
	private String titulo;

	@Column(nullable = false, length = 10000)
	private String texto;

	@Column(name = "substituida_em", nullable = false)
	private Instant substituidaEm;

	@Column(name = "substituida_por", nullable = false)
	private Long substituidaPor;

	static VersaoConteudo de(TipoAlvo tipo, Long alvoId, String titulo, String texto, Long por, Instant quando) {
		var v = new VersaoConteudo();
		v.alvoTipo = tipo;
		v.alvoId = alvoId;
		v.titulo = titulo;
		v.texto = texto;
		v.substituidaPor = por;
		v.substituidaEm = quando;
		return v;
	}
}
