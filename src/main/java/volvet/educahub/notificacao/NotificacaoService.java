package volvet.educahub.notificacao;

import java.time.Clock;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import volvet.educahub.compartilhado.excecao.RegraNegocioException;

/** Caixa de notificações (sino): registrar, listar, abrir e marcar como lidas. */
@Service
@RequiredArgsConstructor
public class NotificacaoService {

	/** Quantas aparecem na tela; as mais antigas continuam guardadas. */
	public static final int LIMITE_LISTA = 100;

	private final NotificacaoRepository notificacoes;
	private final Clock clock;

	@Transactional
	public void registrar(Collection<Long> usuarios, TipoNotificacao tipo, Long turmaId, String titulo, String texto,
			String link) {
		var agora = clock.instant();
		for (Long usuarioId : new LinkedHashSet<>(usuarios)) {
			notificacoes.save(Notificacao.nova(usuarioId, tipo, turmaId, titulo, texto, link, agora));
		}
	}

	@Transactional(readOnly = true)
	public List<Notificacao> recentes(Long usuarioId) {
		return notificacoes.findByUsuarioIdOrderByCriadaEmDescIdDesc(usuarioId, PageRequest.of(0, LIMITE_LISTA));
	}

	@Transactional(readOnly = true)
	public long naoLidas(Long usuarioId) {
		return notificacoes.countByUsuarioIdAndLidaEmIsNull(usuarioId);
	}

	/** Marca como lida e devolve o link de destino (ou a própria caixa, se não houver). */
	@Transactional
	public String abrir(Long notificacaoId, Long usuarioId) {
		Notificacao n = notificacoes.findById(notificacaoId)
				.filter(x -> x.getUsuarioId().equals(usuarioId))
				.orElseThrow(() -> new RegraNegocioException("Notificação não encontrada."));
		n.ler(clock.instant());
		return n.getLink() == null ? "/notificacoes" : n.getLink();
	}

	@Transactional
	public int lerTodas(Long usuarioId) {
		return notificacoes.lerTodas(usuarioId, clock.instant());
	}
}
