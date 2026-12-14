package volvet.educahub.compartilhado.email;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MascaraEmailTest {

	@Test
	void mascaraParteDoUsuario() {
		assertThat(MascaraEmail.mascarar("helton@exemplo.com")).isEqualTo("h****n@exemplo.com");
		assertThat(MascaraEmail.mascarar("ab@exemplo.com")).isEqualTo("a***@exemplo.com");
		assertThat(MascaraEmail.mascarar("invalido")).isEqualTo("***");
		assertThat(MascaraEmail.mascarar(null)).isEqualTo("(vazio)");
	}

	@Test
	void mensagemNaoExpoeDestinatarioNemCorpoNoToString() {
		var mensagem = new MensagemEmail("aluno@teste.local", "Assunto", "link secreto", "<p>link secreto</p>");
		assertThat(mensagem.toString()).doesNotContain("aluno@teste.local").doesNotContain("link secreto");
	}
}
