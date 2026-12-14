package volvet.educahub;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class EducahubApplication {

	public static void main(String[] args) {
		SpringApplication.run(EducahubApplication.class, args);
	}

}
