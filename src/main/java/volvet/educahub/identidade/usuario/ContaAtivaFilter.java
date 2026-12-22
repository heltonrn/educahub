package volvet.educahub.identidade.usuario;

import java.io.IOException;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.CookieClearingLogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Conta desativada perde o acesso na hora (especificação 4.3): a cada requisição de quem está
 * logado, confere a situação da conta e, se inativa, encerra a sessão e apaga o "Lembrar de mim".
 * Não é um bean de propósito: é registrado só na cadeia do Spring Security.
 */
public class ContaAtivaFilter extends OncePerRequestFilter {

	private final ContaService contas;
	private final CookieClearingLogoutHandler apagarCookies;

	public ContaAtivaFilter(ContaService contas, String... cookies) {
		this.contas = contas;
		this.apagarCookies = new CookieClearingLogoutHandler(cookies);
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String caminho = request.getRequestURI().substring(request.getContextPath().length());
		return caminho.startsWith("/css/") || caminho.startsWith("/js/") || caminho.startsWith("/img/")
				|| caminho.equals("/favicon.ico");
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		var autenticacao = SecurityContextHolder.getContext().getAuthentication();
		if (autenticacao != null && autenticacao.getPrincipal() instanceof UsuarioAutenticado usuario
				&& !contas.ativa(usuario.getId())) {
			new SecurityContextLogoutHandler().logout(request, response, autenticacao);
			apagarCookies.logout(request, response, autenticacao);
			response.sendRedirect(request.getContextPath() + "/login?desativada");
			return;
		}
		chain.doFilter(request, response);
	}
}
