package br.com.player.obrigacoes.obrigacao;

import static br.com.player.obrigacoes.obrigacao.StatusObrigacao.CONCLUIDA;
import static br.com.player.obrigacoes.obrigacao.StatusObrigacao.EM_ANDAMENTO;
import static br.com.player.obrigacoes.obrigacao.StatusObrigacao.PENDENTE;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StatusObrigacaoTest {

    @ParameterizedTest(name = "{0} -> {1} é permitido")
    @CsvSource({
        "PENDENTE, EM_ANDAMENTO",
        "EM_ANDAMENTO, CONCLUIDA"
    })
    void transicoesValidas(StatusObrigacao origem, StatusObrigacao destino) {
        assertThat(origem.podeAvancarPara(destino)).isTrue();
    }

    @ParameterizedTest(name = "{0} -> {1} é proibido")
    @CsvSource({
        "PENDENTE, PENDENTE",
        "PENDENTE, CONCLUIDA",
        "EM_ANDAMENTO, PENDENTE",
        "EM_ANDAMENTO, EM_ANDAMENTO",
        "CONCLUIDA, PENDENTE",
        "CONCLUIDA, EM_ANDAMENTO",
        "CONCLUIDA, CONCLUIDA"
    })
    void transicoesInvalidas(StatusObrigacao origem, StatusObrigacao destino) {
        assertThat(origem.podeAvancarPara(destino)).isFalse();
    }

    @Test
    void destinoNuloNuncaEPermitido() {
        for (StatusObrigacao origem : StatusObrigacao.values()) {
            assertThat(origem.podeAvancarPara(null)).isFalse();
        }
    }

    @Test
    void proximoSegueOFluxo() {
        assertThat(PENDENTE.proximo()).contains(EM_ANDAMENTO);
        assertThat(EM_ANDAMENTO.proximo()).contains(CONCLUIDA);
        assertThat(CONCLUIDA.proximo()).isEqualTo(Optional.empty());
    }
}
