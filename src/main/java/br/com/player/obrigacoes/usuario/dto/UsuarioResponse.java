package br.com.player.obrigacoes.usuario.dto;

import br.com.player.obrigacoes.shared.domain.Situacao;
import br.com.player.obrigacoes.usuario.Usuario;
import java.time.Instant;

public record UsuarioResponse(
        Long id,
        String nome,
        String email,
        Situacao situacao,
        Instant criadoEm,
        Instant atualizadoEm) {

    public static UsuarioResponse from(Usuario usuario) {
        return new UsuarioResponse(usuario.getId(), usuario.getNome(), usuario.getEmail(),
                usuario.getSituacao(), usuario.getCriadoEm(), usuario.getAtualizadoEm());
    }
}
