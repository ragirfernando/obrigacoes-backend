package br.com.player.obrigacoes.obrigacao;

import java.util.Optional;

/**
 * Status da obrigação. A ordem de declaração define o fluxo permitido:
 * PENDENTE → EM_ANDAMENTO → CONCLUIDA.
 */
public enum StatusObrigacao {
    PENDENTE("Pendente"),
    EM_ANDAMENTO("Em andamento"),
    CONCLUIDA("Concluída");

    private final String descricao;

    StatusObrigacao(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }

    /** Próximo status do fluxo; vazio quando já é o último (CONCLUIDA). */
    public Optional<StatusObrigacao> proximo() {
        StatusObrigacao[] todos = values();
        if (ordinal() + 1 < todos.length) {
            return Optional.of(todos[ordinal() + 1]);
        }
        return Optional.empty();
    }

    /** Só é permitido avançar exatamente para o próximo status do fluxo. */
    public boolean podeAvancarPara(StatusObrigacao destino) {
        return proximo().filter(proximo -> proximo == destino).isPresent();
    }
}
