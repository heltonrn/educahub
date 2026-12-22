package volvet.educahub.identidade.usuario;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import volvet.educahub.identidade.Email;

/**
 * Bloqueio temporário contra força bruta: 5 falhas seguidas no mesmo e-mail bloqueiam o login
 * por 15 minutos. Um login certo zera a contagem.
 *
 * Fica em memória de propósito (simples, sem tabela). Limitações conhecidas: zera quando a
 * aplicação reinicia e não é compartilhado entre instâncias. Para o tamanho do EducaHub isso basta.
 */
@Component
public class TentativasLogin {

	static final int MAXIMO_FALHAS = 5;
	static final Duration BLOQUEIO = Duration.ofMinutes(15);
	private static final int LIMITE_ENTRADAS = 10_000;

	private record Registro(int falhas, Instant ultimaFalha) {
	}

	private final Map<String, Registro> registros = new ConcurrentHashMap<>();
	private final Clock clock;

	public TentativasLogin(Clock clock) {
		this.clock = clock;
	}

	public boolean bloqueado(String email) {
		Registro registro = registros.get(Email.normalizar(email));
		if (registro == null || registro.falhas() < MAXIMO_FALHAS) {
			return false;
		}
		if (expirou(registro)) {
			registros.remove(Email.normalizar(email), registro);
			return false;
		}
		return true;
	}

	public void registrarFalha(String email) {
		if (registros.size() >= LIMITE_ENTRADAS) {
			registros.values().removeIf(this::expirou);
		}
		registros.compute(Email.normalizar(email), (chave, atual) -> {
			int falhas = atual == null || expirou(atual) ? 1 : atual.falhas() + 1;
			return new Registro(falhas, clock.instant());
		});
	}

	public void registrarSucesso(String email) {
		registros.remove(Email.normalizar(email));
	}

	private boolean expirou(Registro registro) {
		return registro.ultimaFalha().plus(BLOQUEIO).isBefore(clock.instant());
	}
}
