package volvet.educahub.simulado;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Embeddable
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Alternativa {

	@Column(nullable = false, length = 1000)
	private String texto;

	@Column(nullable = false)
	private boolean correta;
}
