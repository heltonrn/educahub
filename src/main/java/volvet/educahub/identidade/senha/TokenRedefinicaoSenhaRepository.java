package volvet.educahub.identidade.senha;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TokenRedefinicaoSenhaRepository extends JpaRepository<TokenRedefinicaoSenha, Long> {

	Optional<TokenRedefinicaoSenha> findByTokenHash(String tokenHash);

	/** Invalida os links ainda não usados do usuário (um pedido novo vale sozinho). */
	@Modifying
	@Query("update TokenRedefinicaoSenha t set t.usadoEm = :quando where t.usuarioId = :usuarioId and t.usadoEm is null")
	int invalidarAbertos(Long usuarioId, Instant quando);
}
