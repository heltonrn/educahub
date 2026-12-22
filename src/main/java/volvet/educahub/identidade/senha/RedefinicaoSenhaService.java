package volvet.educahub.identidade.senha;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.identidade.Email;
import volvet.educahub.identidade.PoliticaSenha;
import volvet.educahub.identidade.TokenSeguro;
import volvet.educahub.identidade.email.EventosIdentidade.RedefinicaoSolicitada;
import volvet.educahub.identidade.usuario.Usuario;
import volvet.educahub.identidade.usuario.UsuarioRepository;
import volvet.educahub.identidade.usuario.UsuarioService;

/**
 * Recuperação de senha só por link (decisão de 14/12). O link vale 1 hora e uma vez só. A resposta
 * ao pedido é sempre a mesma, exista a conta ou não, para não revelar quais e-mails têm cadastro.
 */
@Service
@RequiredArgsConstructor
public class RedefinicaoSenhaService {

	public static final Duration VALIDADE = Duration.ofHours(1);

	private final TokenRedefinicaoSenhaRepository tokens;
	private final UsuarioRepository usuarios;
	private final UsuarioService usuarioService;
	private final ApplicationEventPublisher eventos;
	private final Clock clock;

	@Transactional
	public void solicitar(String email) {
		String normalizado = Email.normalizar(email);
		if (!Email.valido(normalizado)) {
			return;
		}
		usuarios.findByEmail(normalizado).filter(Usuario::isAtivo).ifPresent(usuario -> {
			Instant agora = clock.instant();
			tokens.invalidarAbertos(usuario.getId(), agora);
			String token = TokenSeguro.gerar();
			Instant expiraEm = agora.plus(VALIDADE);
			tokens.save(TokenRedefinicaoSenha.novo(usuario.getId(), token, agora, expiraEm));
			eventos.publishEvent(new RedefinicaoSolicitada(usuario.getEmail(), usuario.getNome(), token, expiraEm));
		});
	}

	@Transactional(readOnly = true)
	public boolean linkValido(String token) {
		return buscarValido(token).isPresent();
	}

	/** Grava a nova senha e invalida o link. Devolve false se o link não vale mais. */
	@Transactional
	public boolean redefinir(String token, String senha, String confirmacao) {
		Optional<TokenRedefinicaoSenha> registro = buscarValido(token);
		if (registro.isEmpty()) {
			return false;
		}
		PoliticaSenha.validar(senha, confirmacao);
		Usuario usuario = usuarioService.buscar(registro.get().getUsuarioId());
		if (!usuario.isAtivo()) {
			return false;
		}
		tokens.invalidarAbertos(usuario.getId(), clock.instant());
		usuarioService.definirSenha(usuario, senha);
		return true;
	}

	private Optional<TokenRedefinicaoSenha> buscarValido(String token) {
		if (!TokenSeguro.formatoValido(token)) {
			return Optional.empty();
		}
		return tokens.findByTokenHash(TokenSeguro.hash(token)).filter(t -> t.valido(clock.instant()));
	}
}
