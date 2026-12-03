package br.com.player.obrigacoes.obrigacao.dto;

import br.com.player.obrigacoes.obrigacao.StatusObrigacao;
import jakarta.validation.constraints.NotNull;

public record AlterarStatusRequest(
        @NotNull(message = "O status é obrigatório")
        StatusObrigacao status) {
}
