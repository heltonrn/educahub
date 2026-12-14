package volvet.educahub;

import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/** Recria o esquema do banco de teste a cada subida do contexto. */
@TestConfiguration(proxyBeanMethods = false)
public class BancoTesteConfig {

	@Bean
	FlywayMigrationStrategy limparEMigrar() {
		return flyway -> {
			flyway.clean();
			flyway.migrate();
		};
	}
}
