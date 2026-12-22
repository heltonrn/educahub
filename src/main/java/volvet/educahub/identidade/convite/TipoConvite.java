package volvet.educahub.identidade.convite;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import volvet.educahub.identidade.usuario.Papel;

@Getter
@RequiredArgsConstructor
public enum TipoConvite {

	/** Criado na partida a partir de educahub.admin.email, enquanto não existe nenhum ADMIN. */
	ADMIN_INICIAL(Papel.ADMIN, "administrador"),

	/** Criado por um ADMIN. */
	PROFESSOR(Papel.PROFESSOR, "professor"),

	/**
	 * Ingresso em turma regular: convite individual do professor ou confirmação de e-mail de quem
	 * usou o link da turma. Não dá papel global: o aceite gera uma solicitação de matrícula.
	 */
	ALUNO(null, "aluno");

	/** Papel global concedido no aceite; nulo para ALUNO. */
	private final Papel papel;
	private final String descricao;
}
