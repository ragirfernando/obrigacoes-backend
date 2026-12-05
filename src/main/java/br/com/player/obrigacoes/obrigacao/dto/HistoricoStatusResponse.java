package br.com.player.obrigacoes.obrigacao.dto;

import br.com.player.obrigacoes.obrigacao.HistoricoStatus;
import br.com.player.obrigacoes.obrigacao.StatusObrigacao;
import java.time.Instant;

public record HistoricoStatusResponse(StatusObrigacao statusAnterior, StatusObrigacao statusNovo,
        Instant alteradoEm) {

    public static HistoricoStatusResponse from(HistoricoStatus historico) {
        return new HistoricoStatusResponse(historico.getStatusAnterior(), historico.getStatusNovo(),
                historico.getAlteradoEm());
    }
}
