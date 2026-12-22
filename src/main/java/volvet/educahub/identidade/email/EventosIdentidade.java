package volvet.educahub.identidade.email;

import java.time.Instant;

import volvet.educahub.identidade.convite.TipoConvite;
import volvet.educahub.identidade.usuario.Papel;

/**
 * Eventos que geram e-mail. São publicados dentro da transação e tratados depois do commit
 * (ver EmailsIdentidade). O token puro só existe aqui, em memória, até virar o link do e-mail.
 */
public final class EventosIdentidade {

	private EventosIdentidade() {
	}

	/**
	 * @param turma          nome da turma (só convites de aluno)
	 * @param contaExistente o e-mail já tem conta: o link leva ao login em vez do cadastro
	 */
	public record ConviteEmitido(String email, String nome, TipoConvite tipo, String token, Instant expiraEm,
			String turma, boolean contaExistente) {

		public ConviteEmitido(String email, String nome, TipoConvite tipo, String token, Instant expiraEm) {
			this(email, nome, tipo, token, expiraEm, null, false);
		}

		@Override
		public String toString() {
			return "ConviteEmitido[tipo=" + tipo + "]";
		}
	}

	public record PapelConcedido(String email, String nome, Papel papel) {
	}

	public record RedefinicaoSolicitada(String email, String nome, String token, Instant expiraEm) {
		@Override
		public String toString() {
			return "RedefinicaoSolicitada[]";
		}
	}

	public record SenhaAlterada(String email, String nome) {
	}
}
