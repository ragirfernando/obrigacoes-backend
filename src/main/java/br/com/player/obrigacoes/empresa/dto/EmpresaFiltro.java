package br.com.player.obrigacoes.empresa.dto;

import br.com.player.obrigacoes.shared.domain.Situacao;
import br.com.player.obrigacoes.shared.persistence.Criterios;
import java.time.LocalDate;

/**
 * Filtros opcionais da listagem de empresas; qualquer combinação é aceita, inclusive nenhum. Os textos buscam por
 * "contém", sem diferenciar maiúsculas; o CNPJ ignora a máscara. As datas delimitam o dia de cadastro (ambas
 * inclusivas).
 */
public record EmpresaFiltro(String razaoSocial, String email, String cnpj, Situacao situacao,
        LocalDate criadoEmDe, LocalDate criadoEmAte) {

    public EmpresaFiltro {
        Criterios.validarPeriodo(criadoEmDe, criadoEmAte, "criadoEmAte",
                "A data final do cadastro deve ser igual ou posterior à data inicial");
    }

    public static EmpresaFiltro semFiltro() {
        return new EmpresaFiltro(null, null, null, null, null, null);
    }
}
