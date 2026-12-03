package br.com.player.obrigacoes.anexo;

import org.springframework.core.io.Resource;

/** Metadados do anexo junto com o conteúdo do arquivo, para o download. */
public record ArquivoAnexo(Anexo anexo, Resource conteudo) {
}
