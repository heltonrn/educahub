package volvet.educahub.identidade.usuario;

import java.time.Clock;

import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

/** Reage aos eventos de login: contagem de falhas e data do último acesso. */
@Component
@RequiredArgsConstructor
public class EventosLogin {

	private final TentativasLogin tentativas;
	private final UsuarioRepository usuarios;
	private final Clock clock;

	@EventListener
	public void aoFalhar(AuthenticationFailureBadCredentialsEvent evento) {
		tentativas.registrarFalha(evento.getAuthentication().getName());
	}

	@EventListener
	@Transactional
	public void aoEntrar(AuthenticationSuccessEvent evento) {
		if (evento.getAuthentication().getPrincipal() instanceof UsuarioAutenticado usuario) {
			tentativas.registrarSucesso(usuario.getEmail());
			usuarios.registrarAcesso(usuario.getId(), clock.instant());
		}
	}
}
