package volvet.educahub.compartilhado.auditoria;

import java.time.Instant;

import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;

/**
 * Auditoria leve: quem criou/alterou e quando.
 * Os campos são preenchidos automaticamente pelo Spring Data JPA.
 * criadoPor/alteradoPor guardam o id do usuário (FK a partir da Fase 1).
 */
@Getter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class EntidadeAuditavel {

	@CreatedBy
	@Column(name = "criado_por", updatable = false)
	private Long criadoPor;

	@CreatedDate
	@Column(name = "criado_em", nullable = false, updatable = false)
	private Instant criadoEm;

	@LastModifiedBy
	@Column(name = "alterado_por")
	private Long alteradoPor;

	@LastModifiedDate
	@Column(name = "alterado_em", nullable = false)
	private Instant alteradoEm;
}
