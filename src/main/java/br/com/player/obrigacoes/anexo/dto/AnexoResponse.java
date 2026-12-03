package br.com.player.obrigacoes.anexo.dto;

import br.com.player.obrigacoes.anexo.Anexo;
import java.time.Instant;

public record AnexoResponse(
        Long id,
        Long obrigacaoId,
        String nomeOriginal,
        String contentType,
        long tamanhoBytes,
        Instant criadoEm,
        String urlDownload) {

    public static AnexoResponse from(Anexo anexo, Long obrigacaoId) {
        return new AnexoResponse(
                anexo.getId(),
                obrigacaoId,
                anexo.getNomeOriginal(),
                anexo.getContentType(),
                anexo.getTamanhoBytes(),
                anexo.getCriadoEm(),
                "/api/obrigacoes/" + obrigacaoId + "/anexos/" + anexo.getId() + "/download");
    }
}
