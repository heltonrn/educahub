package volvet.educahub.identidade.usuario;

import java.io.Serial;
import java.util.Collection;
import java.util.List;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import volvet.educahub.navegacao.PerfilVisualizacao;

/**
 * Usuário logado (principal do Spring Security). Fica na sessão: guarda só o necessário, e a
 * senha é apagada depois do login.
 */
public final class UsuarioAutenticado implements UserDetails, CredentialsContainer {

	@Serial
	private static final long serialVersionUID = 1L;

	private final Long id;
	private final String nome;
	private final String email;
	private String senhaHash;
	private final boolean ativo;
	private final boolean bloqueado;
	private final PerfilVisualizacao ultimoPerfil;
	private final List<GrantedAuthority> autoridades;

	UsuarioAutenticado(Usuario usuario, boolean bloqueado) {
		this.id = usuario.getId();
		this.nome = usuario.getNome();
		this.email = usuario.getEmail();
		this.senhaHash = usuario.senhaHash();
		this.ativo = usuario.isAtivo();
		this.bloqueado = bloqueado;
		this.ultimoPerfil = usuario.getUltimoPerfil();
		this.autoridades = usuario.getPapeis().stream()
				.sorted()
				.<GrantedAuthority>map(p -> new SimpleGrantedAuthority(p.autoridade()))
				.toList();
	}

	public Long getId() {
		return id;
	}

	public String getNome() {
		return nome;
	}

	public String getEmail() {
		return email;
	}

	public PerfilVisualizacao getUltimoPerfil() {
		return ultimoPerfil;
	}

	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return autoridades;
	}

	@Override
	public String getPassword() {
		return senhaHash;
	}

	@Override
	public String getUsername() {
		return email;
	}

	@Override
	public boolean isAccountNonLocked() {
		return !bloqueado;
	}

	@Override
	public boolean isEnabled() {
		return ativo;
	}

	@Override
	public void eraseCredentials() {
		this.senhaHash = null;
	}

	/** Dois logins do mesmo usuário são iguais (usado pelo controle de sessões). */
	@Override
	public boolean equals(Object outro) {
		return outro instanceof UsuarioAutenticado u && email.equals(u.email);
	}

	@Override
	public int hashCode() {
		return email.hashCode();
	}

	@Override
	public String toString() {
		return "UsuarioAutenticado[id=" + id + "]";
	}
}
