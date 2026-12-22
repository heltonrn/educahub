package volvet.educahub.identidade.usuario;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.identidade.Email;

/**
 * Login pelo e-mail, sem diferenciar maiúsculas. Usuário inativo ou bloqueado por tentativas não
 * entra; a tela mostra sempre a mesma mensagem genérica.
 */
@Service
@RequiredArgsConstructor
public class UsuarioDetailsService implements UserDetailsService {

	private final UsuarioRepository usuarios;
	private final TentativasLogin tentativas;

	@Override
	@Transactional(readOnly = true)
	public UserDetails loadUserByUsername(String email) {
		String normalizado = Email.normalizar(email);
		Usuario usuario = usuarios.findByEmail(normalizado)
				.orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado"));
		return new UsuarioAutenticado(usuario, tentativas.bloqueado(normalizado));
	}
}
