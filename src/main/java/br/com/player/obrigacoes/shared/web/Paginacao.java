package br.com.player.obrigacoes.shared.web;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Regras de paginação das listagens: valores padrão, limite de tamanho e ordem fixa por data de criação decrescente
 * (mais recentes primeiro). O id decrescente desempata registros criados no mesmo instante, mantendo a ordem estável
 * entre páginas. Ordenação configurável fica como melhoria futura.
 */
public final class Paginacao {

    public static final Sort ORDENACAO = Sort.by(Sort.Order.desc("criadoEm"), Sort.Order.desc("id"));

    public static final String PAGINA_PADRAO = "0";
    public static final String TAMANHO_PADRAO = "20";
    public static final int TAMANHO_MAXIMO = 100;

    public static final String MSG_PAGINA = "A página deve ser maior ou igual a zero";
    public static final String MSG_TAMANHO = "O tamanho da página deve estar entre 1 e " + TAMANHO_MAXIMO;

    private Paginacao() {
    }

    public static Pageable de(int pagina, int tamanho) {
        return PageRequest.of(pagina, tamanho, ORDENACAO);
    }
}
