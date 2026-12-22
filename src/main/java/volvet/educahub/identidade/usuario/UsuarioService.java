package volvet.educahub.identidade.usuario;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;
import volvet.educahub.identidade.PoliticaSenha;
import volvet.educahub.identidade.email.EventosIdentidade.SenhaAlterada;
import volvet.educahub.navegacao.PerfilVisualizacao;

@Service
@RequiredArgsConstructor
public class UsuarioService {

	private final UsuarioRepository usuarios;
	private final PasswordEncoder passwordEncoder;
	private final PersistentTokenRepository lembrarDeMim;
	private final ApplicationEventPublisher eventos;

	@Transactional(readOnly = true)
	public Usuario buscar(Long id) {
		return usuarios.findById(id).orElseThrow(() -> new RegraNegocioException("Usuário não encontrado."));
	}

	/**
	 * Troca a senha de quem está logado. Exige a senha atual. Os outros dispositivos com
	 * "Lembrar de mim" deixam de valer e a pessoa recebe um aviso por e-mail.
	 */
	@Transactional
	public void trocarSenha(Long id, String senhaAtual, String novaSenha, String confirmacao) {
		Usuario usuario = buscar(id);
		if (senhaAtual == null || !passwordEncoder.matches(senhaAtual, usuario.senhaHash())) {
			throw new RegraNegocioException("A senha atual não confere.");
		}
		PoliticaSenha.validar(novaSenha, confirmacao);
		definirSenha(usuario, novaSenha);
	}

	/** Grava a nova senha, derruba o "Lembrar de mim" e avisa por e-mail. */
	@Transactional
	public void definirSenha(Usuario usuario, String novaSenha) {
		usuario.alterarSenha(passwordEncoder.encode(novaSenha));
		usuarios.save(usuario);
		lembrarDeMim.removeUserTokens(usuario.getEmail());
		eventos.publishEvent(new SenhaAlterada(usuario.getEmail(), usuario.getNome()));
	}

	public String codificarSenha(String senha) {
		return passwordEncoder.encode(senha);
	}

	@Transactional
	public void lembrarPerfil(Long id, PerfilVisualizacao perfil) {
		usuarios.lembrarPerfil(id, perfil);
	}
}
