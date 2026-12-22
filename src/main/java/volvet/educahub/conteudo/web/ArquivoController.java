package volvet.educahub.conteudo.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import lombok.RequiredArgsConstructor;
import volvet.educahub.conteudo.ConteudoService;
import volvet.educahub.conteudo.armazenamento.Arquivo;
import volvet.educahub.conteudo.armazenamento.ArquivoService;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;

/**
 * Entrega o arquivo de um material. A permissão é conferida em ConteudoService.arquivoParaBaixar:
 * professor da turma ou aluno com acesso a um material publicado.
 */
@Controller
@RequiredArgsConstructor
public class ArquivoController {

	private final ConteudoService conteudo;
	private final ArquivoService arquivos;

	@GetMapping("/materiais/{materialId}/arquivo")
	public ResponseEntity<InputStreamResource> baixar(@PathVariable Long materialId,
			@AuthenticationPrincipal UsuarioAutenticado eu) throws IOException {
		Arquivo arquivo = conteudo.arquivoParaBaixar(materialId, eu.getId());
		ContentDisposition disposicao = (arquivo.getFormato().isAbreNoNavegador() ? ContentDisposition.inline()
				: ContentDisposition.attachment()).filename(arquivo.getNomeOriginal(), StandardCharsets.UTF_8).build();
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(arquivo.getFormato().getTipoMime()))
				.contentLength(arquivo.getTamanho())
				.header(HttpHeaders.CONTENT_DISPOSITION, disposicao.toString())
				.header(HttpHeaders.CACHE_CONTROL, "private, no-store")
				.body(new InputStreamResource(arquivos.abrir(arquivo)));
	}
}
