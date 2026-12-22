package volvet.educahub.identidade.usuario;

import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import volvet.educahub.compartilhado.auditoria.EntidadeAuditavel;
import volvet.educahub.identidade.Email;
import volvet.educahub.navegacao.PerfilVisualizacao;

/**
 * Usuário único da plataforma. Nome e e-mail são imutáveis por enquanto (decisão de 14/12).
 * Só nasce pelo aceite de um convite.
 */
@Getter
@Entity
@Table(name = "usuario")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Usuario extends EntidadeAuditavel {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 150, updatable = false)
	private String nome;

	@Column(nullable = false, length = 320, updatable = false)
	private String email;

	@Getter(AccessLevel.NONE)
	@Column(name = "senha_hash", nullable = false, length = 100)
	private String senhaHash;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private SituacaoUsuario situacao;

	@Enumerated(EnumType.STRING)
	@Column(name = "ultimo_perfil", length = 20)
	private PerfilVisualizacao ultimoPerfil;

	@Column(name = "ultimo_acesso_em")
	private Instant ultimoAcessoEm;

	@Column(name = "desativada_em")
	private Instant desativadaEm;

	@Enumerated(EnumType.STRING)
	@Column(name = "motivo_desativacao", length = 20)
	private MotivoDesativacao motivoDesativacao;

	@Getter(AccessLevel.NONE)
	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "usuario_papel", joinColumns = @JoinColumn(name = "usuario_id"))
	@Column(name = "papel", nullable = false, length = 20)
	@Enumerated(EnumType.STRING)
	private Set<Papel> papeis = EnumSet.noneOf(Papel.class);

	/** @param papel papel global; nulo para quem entra só como aluno de turma */
	public static Usuario novo(String nome, String email, String senhaHash, Papel papel) {
		var usuario = new Usuario();
		usuario.nome = nome.strip();
		usuario.email = Email.normalizar(email);
		usuario.senhaHash = senhaHash;
		usuario.situacao = SituacaoUsuario.ATIVO;
		if (papel != null) {
			usuario.papeis.add(papel);
		}
		return usuario;
	}

	/** Papéis na ordem do enum (ADMIN antes de PROFESSOR). */
	public Set<Papel> getPapeis() {
		return papeis.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(papeis));
	}

	public boolean temPapel(Papel papel) {
		return papeis.contains(papel);
	}

	public boolean isAtivo() {
		return situacao == SituacaoUsuario.ATIVO;
	}

	/** Uso restrito ao login: o hash nunca sai do pacote de identidade. */
	String senhaHash() {
		return senhaHash;
	}

	public void concederPapel(Papel papel) {
		papeis.add(papel);
	}

	public void alterarSenha(String novoHash) {
		this.senhaHash = novoHash;
	}

	/** Conta inativa: não entra, não recebe e-mails informativos; dados e histórico ficam. */
	void desativar(MotivoDesativacao motivo, Instant quando) {
		this.situacao = SituacaoUsuario.INATIVO;
		this.motivoDesativacao = motivo;
		this.desativadaEm = quando;
	}

	void reativar() {
		this.situacao = SituacaoUsuario.ATIVO;
		this.motivoDesativacao = null;
		this.desativadaEm = null;
	}

	public void registrarAcesso(Instant quando) {
		this.ultimoAcessoEm = quando;
	}

	public void lembrarPerfil(PerfilVisualizacao perfil) {
		this.ultimoPerfil = perfil;
	}
}
