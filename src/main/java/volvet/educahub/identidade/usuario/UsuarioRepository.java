package volvet.educahub.identidade.usuario;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import volvet.educahub.navegacao.PerfilVisualizacao;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

	/** O e-mail deve chegar já normalizado (ver Email.normalizar). */
	Optional<Usuario> findByEmail(String email);

	boolean existsByEmail(String email);

	@Query("select count(u) > 0 from Usuario u join u.papeis p where p = :papel")
	boolean existeComPapel(Papel papel);

	/** Atualizações pontuais sem passar pela auditoria (não são alterações de cadastro). */
	@Modifying
	@Query("update Usuario u set u.ultimoAcessoEm = :quando where u.id = :id")
	void registrarAcesso(Long id, Instant quando);

	@Modifying
	@Query("update Usuario u set u.ultimoPerfil = :perfil where u.id = :id")
	void lembrarPerfil(Long id, PerfilVisualizacao perfil);

	@Query("select u.situacao from Usuario u where u.id = :id")
	Optional<SituacaoUsuario> situacao(Long id);

	@Query("""
			select u from Usuario u
			where (:termo is null or lower(u.nome) like :termo or u.email like :termo)
			  and (:situacao is null or u.situacao = :situacao)""")
	Page<Usuario> buscarTodos(String termo, SituacaoUsuario situacao, Pageable paginacao);

	@Query("""
			select u from Usuario u
			where :papel member of u.papeis
			  and (:termo is null or lower(u.nome) like :termo or u.email like :termo)
			  and (:situacao is null or u.situacao = :situacao)""")
	Page<Usuario> buscarComPapel(String termo, SituacaoUsuario situacao, Papel papel, Pageable paginacao);

	@Query("""
			select u from Usuario u
			where u.papeis is empty
			  and (:termo is null or lower(u.nome) like :termo or u.email like :termo)
			  and (:situacao is null or u.situacao = :situacao)""")
	Page<Usuario> buscarSemPapel(String termo, SituacaoUsuario situacao, Pageable paginacao);
}
