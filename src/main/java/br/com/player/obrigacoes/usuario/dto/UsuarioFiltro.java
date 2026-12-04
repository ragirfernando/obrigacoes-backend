package br.com.player.obrigacoes.usuario.dto;

import br.com.player.obrigacoes.shared.domain.Situacao;
import br.com.player.obrigacoes.shared.persistence.Criterios;
import java.time.LocalDate;

/**
 * Filtros opcionais da listagem de usuários; qualquer combinação é aceita, inclusive nenhum. As datas delimitam o
 * dia de cadastro (ambas inclusivas).
 */
public record UsuarioFiltro(Situacao situacao, String nome, String email, LocalDate criadoEmDe,
        LocalDate criadoEmAte) {

    public UsuarioFiltro {
        Criterios.validarPeriodo(criadoEmDe, criadoEmAte, "criadoEmAte",
                "A data final do cadastro deve ser igual ou posterior à data inicial");
    }

    public static UsuarioFiltro semFiltro() {
        return new UsuarioFiltro(null, null, null, null, null);
    }
}
