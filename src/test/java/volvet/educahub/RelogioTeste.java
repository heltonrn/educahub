package volvet.educahub;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Relógio controlável nos testes (validade de convites e links, bloqueio de login). */
public class RelogioTeste extends Clock {

	private Instant agora = Instant.now();

	public void reiniciar() {
		agora = Instant.now();
	}

	public void avancar(Duration duracao) {
		agora = agora.plus(duracao);
	}

	@Override
	public Instant instant() {
		return agora;
	}

	@Override
	public ZoneId getZone() {
		return ZoneOffset.UTC;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		return this;
	}
}
