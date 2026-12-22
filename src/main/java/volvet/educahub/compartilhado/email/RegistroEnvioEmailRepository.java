package volvet.educahub.compartilhado.email;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RegistroEnvioEmailRepository extends JpaRepository<RegistroEnvioEmail, Long> {

	/** Consulta do ADMIN (especificação 11.1): mais recentes primeiro. O corpo do e-mail não é guardado. */
	@Query("""
			select r from RegistroEnvioEmail r
			where (:termo is null or r.destinatario like :termo or lower(r.assunto) like :termo)
			  and (:situacao is null or r.situacao = :situacao)
			order by r.criadoEm desc, r.id desc""")
	Page<RegistroEnvioEmail> buscar(String termo, SituacaoEnvioEmail situacao, Pageable paginacao);

	long countBySituacao(SituacaoEnvioEmail situacao);
}
