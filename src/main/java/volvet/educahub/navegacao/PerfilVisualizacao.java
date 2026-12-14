package volvet.educahub.navegacao;

import java.util.Arrays;
import java.util.Optional;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Perfis de visualização (dashboards), na ordem de prioridade da especificação (seção 5.1).
 * A visualização é só navegação: cada operação continua verificando a autorização.
 */
@Getter
@RequiredArgsConstructor
public enum PerfilVisualizacao {

	ADMIN("Administrador", "admin"),
	PROFESSOR("Professor", "professor"),
	ASSISTENTE("Assistente", "assistente"),
	ALUNO("Aluno", "aluno");

	private final String rotulo;
	private final String caminho;

	/** Papel do Spring Security correspondente (ex.: ROLE_PROFESSOR). */
	public String autoridade() {
		return "ROLE_" + name();
	}

	public String url() {
		return "/dashboard/" + caminho;
	}

	public static Optional<PerfilVisualizacao> porCaminho(String caminho) {
		return Arrays.stream(values()).filter(p -> p.caminho.equals(caminho)).findFirst();
	}
}
