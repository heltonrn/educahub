package volvet.educahub.compartilhado.email;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;

import volvet.educahub.BancoTesteConfig;

@SpringBootTest
@ActiveProfiles("test")
@Import(BancoTesteConfig.class)
class EmailServiceTest {

	@RegisterExtension
	static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP);

	@Autowired
	EmailService emailService;

	@Autowired
	RegistroEnvioEmailRepository registros;

	@BeforeEach
	void limpar() {
		registros.deleteAll();
	}

	@Test
	void enviaPorSmtpComTextoEHtmlERegistraComoEnviado() throws Exception {
		var resultado = emailService.enviar(new MensagemEmail("aluno@teste.local", "Assunto de teste",
				"Corpo em texto", "<p>Corpo em HTML</p>"));

		assertThat(resultado).isEqualTo(ResultadoEnvioEmail.ENVIADO);
		assertThat(greenMail.getReceivedMessages()).hasSize(1);
		var recebido = greenMail.getReceivedMessages()[0];
		assertThat(recebido.getSubject()).isEqualTo("Assunto de teste");
		assertThat(recebido.getAllRecipients()[0].toString()).isEqualTo("aluno@teste.local");
		assertThat(recebido.getFrom()[0].toString()).contains("EducaHub").contains("teste@educahub.local");

		var registro = registros.findAll().getFirst();
		assertThat(registro.getSituacao()).isEqualTo(SituacaoEnvioEmail.ENVIADO);
		assertThat(registro.getDestinatario()).isEqualTo("aluno@teste.local");
		assertThat(registro.getEnviadoEm()).isNotNull();
		assertThat(registro.getTentativas()).isEqualTo(1);
	}
}
