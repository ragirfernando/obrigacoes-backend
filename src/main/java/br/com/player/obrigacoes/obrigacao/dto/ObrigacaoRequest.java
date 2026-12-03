package br.com.player.obrigacoes.obrigacao.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record ObrigacaoRequest(
        @NotBlank(message = "O título é obrigatório")
        @Size(max = 150, message = "O título deve ter no máximo 150 caracteres")
        String titulo,

        @Size(max = 5000, message = "A descrição deve ter no máximo 5000 caracteres")
        String descricao,

        @NotNull(message = "A data de vencimento é obrigatória")
        LocalDate dataVencimento,

        @NotNull(message = "A empresa é obrigatória")
        @Positive(message = "O id da empresa deve ser um número positivo")
        Long empresaId,

        @NotNull(message = "O responsável é obrigatório")
        @Positive(message = "O id do responsável deve ser um número positivo")
        Long responsavelId) {
}
