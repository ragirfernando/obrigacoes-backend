package br.com.player.obrigacoes.shared.persistence;

import br.com.player.obrigacoes.shared.exception.FiltroInvalidoException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Apoio para montar critérios de filtro (Specifications) das listagens. */
public final class Criterios {

    /** Fuso em que as datas informadas nos filtros são interpretadas (os instantes são gravados em UTC). */
    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    /** Caractere de escape do LIKE. Não é a barra invertida, que o MySQL trata como escape dentro de literais. */
    public static final char ESCAPE = '!';

    private Criterios() {
    }

    public static boolean vazio(String valor) {
        return valor == null || valor.isBlank();
    }

    /**
     * Padrão "contém" para LIKE, em minúsculas e com {@code %} e {@code _} escapados, para que o texto digitado
     * seja buscado literalmente.
     */
    public static String padraoContem(String valor) {
        String literal = valor.trim().toLowerCase()
                .replace(String.valueOf(ESCAPE), "" + ESCAPE + ESCAPE)
                .replace("%", ESCAPE + "%")
                .replace("_", ESCAPE + "_");
        return "%" + literal + "%";
    }

    /** Mantém só os dígitos (ex.: CNPJ digitado com máscara); devolve {@code null} se não sobrar nenhum. */
    public static String somenteDigitos(String valor) {
        if (valor == null) {
            return null;
        }
        String digitos = valor.replaceAll("\\D", "");
        return digitos.isEmpty() ? null : digitos;
    }

    /**
     * Garante que o início de um período não é posterior ao fim; o erro aponta o {@code campoFim} no mapa
     * {@code erros} da resposta 400.
     */
    public static <T extends Comparable<? super T>> void validarPeriodo(T inicio, T fim, String campoFim,
            String mensagem) {
        if (inicio != null && fim != null && inicio.compareTo(fim) > 0) {
            throw new FiltroInvalidoException(campoFim, mensagem);
        }
    }

    /** Primeiro instante do dia, no fuso dos filtros. */
    public static Instant inicioDoDia(LocalDate data) {
        return data.atStartOfDay(FUSO).toInstant();
    }

    /** Primeiro instante do dia seguinte, para usar como limite exclusivo de um período que inclui {@code data}. */
    public static Instant inicioDoDiaSeguinte(LocalDate data) {
        return inicioDoDia(data.plusDays(1));
    }
}
