package volvet.educahub.compartilhado.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import volvet.educahub.BancoTesteConfig;

@SpringBootTest
@ActiveProfiles("test")
@Import(BancoTesteConfig.class)
class EmailServiceFalhaTest {

	@MockitoBean
	JavaMailSender mailSender;

	@Autowired
	EmailService emailService;

	@Autowired
	RegistroEnvioEmailRepository registros;

	@Test
	void lancaExcecaoComCausaERegistraFalha() {
		registros.deleteAll();
		given(mailSender.createMimeMessage()).willReturn(new MimeMessage((Session) null));
		willThrow(new MailSendException("servidor indisponível")).given(mailSender).send(any(MimeMessage.class));

		assertThatThrownBy(() -> emailService
				.enviar(new MensagemEmail("aluno@teste.local", "Assunto", "texto", "<p>html</p>")))
				.isInstanceOf(EmailEnvioException.class)
				.hasMessageContaining("servidor indisponível")
				.hasMessageNotContaining("aluno@teste.local");

		var registro = registros.findAll().getFirst();
		assertThat(registro.getSituacao()).isEqualTo(SituacaoEnvioEmail.FALHA);
		assertThat(registro.getErro()).contains("servidor indisponível");
		assertThat(registro.getEnviadoEm()).isNull();
	}
}
