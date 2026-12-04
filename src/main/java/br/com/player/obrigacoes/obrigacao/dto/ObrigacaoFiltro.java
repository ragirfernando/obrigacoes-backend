package br.com.player.obrigacoes.obrigacao.dto;

import br.com.player.obrigacoes.obrigacao.StatusObrigacao;
import br.com.player.obrigacoes.shared.persistence.Criterios;
import java.time.LocalDate;

/**
 * Filtros opcionais da listagem de obrigações; qualquer combinação é aceita, inclusive nenhum. Título e descrição
 * buscam por "contém", sem diferenciar maiúsculas. Os períodos (vencimento e cadastro) têm as duas datas inclusivas.
 */
public record ObrigacaoFiltro(String titulo, String descricao, LocalDate dataVencimentoDe,
        LocalDate dataVencimentoAte, StatusObrigacao status, Long empresaId, Long responsavelId,
        LocalDate criadoEmDe, LocalDate criadoEmAte) {

    public ObrigacaoFiltro {
        Criterios.validarPeriodo(dataVencimentoDe, dataVencimentoAte, "dataVencimentoAte",
                "A data final do vencimento deve ser igual ou posterior à data inicial");
        Criterios.validarPeriodo(criadoEmDe, criadoEmAte, "criadoEmAte",
                "A data final do cadastro deve ser igual ou posterior à data inicial");
    }

    public static ObrigacaoFiltro semFiltro() {
        return new ObrigacaoFiltro(null, null, null, null, null, null, null, null, null);
    }
}
