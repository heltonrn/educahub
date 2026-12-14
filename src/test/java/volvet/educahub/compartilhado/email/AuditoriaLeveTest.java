package volvet.educahub.compartilhado.email;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.BDDMockito.given;

import volvet.educahub.BancoTesteConfig;

/** Auditoria leve na entidade base, usando RegistroEnvioEmail como exemplo concreto. */
@SpringBootTest
@ActiveProfiles("test")
@Import(BancoTesteConfig.class)
class AuditoriaLeveTest {

	private static final Instant CRIACAO = Instant.parse("2026-12-14T12:00:00Z");
	private static final Instant ALTERACAO = Instant.parse("2026-12-14T13:30:00Z");

	@MockitoBean
	Clock clock;

	@Autowired
	RegistroEnvioEmailRepository registros;

	@Test
	void preencheCriacaoEAlteracaoComORelogioDaAplicacao() {
		given(clock.instant()).willReturn(CRIACAO);
		given(clock.getZone()).willReturn(ZoneOffset.UTC);
		var salvo = registros.saveAndFlush(RegistroEnvioEmail.desabilitado("a@teste.local", "Assunto"));

		assertThat(salvo.getCriadoEm()).isEqualTo(CRIACAO);
		assertThat(salvo.getAlteradoEm()).isEqualTo(CRIACAO);
		assertThat(salvo.getCriadoPor()).isNull(); // Fase 0: ainda sem usuário persistido

		given(clock.instant()).willReturn(ALTERACAO);
		ReflectionTestUtils.setField(salvo, "erro", "teste de alteração");
		var alterado = registros.saveAndFlush(salvo);

		assertThat(alterado.getCriadoEm()).isEqualTo(CRIACAO);
		assertThat(alterado.getAlteradoEm()).isEqualTo(ALTERACAO);
	}
}
