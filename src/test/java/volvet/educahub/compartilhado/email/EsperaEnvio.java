package volvet.educahub.compartilhado.email;

import java.time.Duration;
import java.time.Instant;

/** O envio é assíncrono: aguarda o registro chegar à situação esperada. */
final class EsperaEnvio {

	private EsperaEnvio() {
	}

	static RegistroEnvioEmail ate(RegistroEnvioEmailRepository registros, Long id, SituacaoEnvioEmail esperada,
			Duration limite) throws InterruptedException {
		Instant fim = Instant.now().plus(limite);
		while (Instant.now().isBefore(fim)) {
			var registro = registros.findById(id).orElseThrow();
			if (registro.getSituacao() == esperada) {
				return registro;
			}
			Thread.sleep(100);
		}
		throw new AssertionError("Registro " + id + " não chegou a " + esperada + " em " + limite);
	}
}
