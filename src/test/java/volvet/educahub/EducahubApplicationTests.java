package volvet.educahub;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(BancoTesteConfig.class)
class EducahubApplicationTests {

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void contextoSobeEFlywayAplicaV1() {
		Integer versoes = jdbc.queryForObject(
				"select count(*) from flyway_schema_history where version = '1' and success", Integer.class);
		assertThat(versoes).isEqualTo(1);
	}
}
