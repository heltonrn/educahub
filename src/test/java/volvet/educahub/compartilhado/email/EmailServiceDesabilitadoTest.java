package volvet.educahub.compartilhado.email;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;

import volvet.educahub.BancoTesteConfig;

@SpringBootTest(properties = "educahub.email.habilitado=false")
@ActiveProfiles("test")
@Import(BancoTesteConfig.class)
class EmailServiceDesabilitadoTest {

	@RegisterExtension
	static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP);

	@Autowired
	EmailService emailService;

	@Autowired
	RegistroEnvioEmailRepository registros;

	@Test
	void naoEnviaERegistraComoDesabilitado() {
		registros.deleteAll();

		var resultado = emailService.enviar(new MensagemEmail("aluno@teste.local", "Assunto", "texto", "<p>html</p>"));

		assertThat(resultado).isEqualTo(ResultadoEnvioEmail.DESABILITADO);
		assertThat(greenMail.getReceivedMessages()).isEmpty();
		var registro = registros.findAll().getFirst();
		assertThat(registro.getSituacao()).isEqualTo(SituacaoEnvioEmail.DESABILITADO);
		assertThat(registro.getTentativas()).isZero();
	}
}
