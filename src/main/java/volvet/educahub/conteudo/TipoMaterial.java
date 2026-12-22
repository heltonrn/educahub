package volvet.educahub.conteudo;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum TipoMaterial {

	ARQUIVO("Arquivo", "file-text"),
	VIDEO("Vídeo", "play"),
	LINK("Link", "link"),
	TEXTO("Texto", "align-left");

	private final String rotulo;
	/** Nome do ícone em fragments/icone.html. */
	private final String icone;
}
