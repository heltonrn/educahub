package volvet.educahub.identidade.convite;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.config.EducahubProperties;

/**
 * Na partida: enquanto não existe nenhum ADMIN, garante um convite para o e-mail de
 * educahub.admin.email (ou EDUCAHUB_ADMIN_EMAIL). Pode rodar a cada subida sem duplicar nada.
 */
@Component
@RequiredArgsConstructor
public class ConviteAdminInicial {

	private final ConviteService convites;
	private final EducahubProperties props;

	@EventListener(ApplicationReadyEvent.class)
	public void aoSubir() {
		if (props.admin() != null && props.admin().email() != null) {
			convites.garantirConviteAdminInicial(props.admin().email());
		}
	}
}
