package br.com.player.obrigacoes.obrigacao;

import br.com.player.obrigacoes.obrigacao.dto.ObrigacaoFiltro;
import br.com.player.obrigacoes.shared.persistence.Criterios;
import java.time.LocalDate;
import java.util.Objects;
import java.util.stream.Stream;
import org.springframework.data.jpa.domain.Specification;

/**
 * Critérios da listagem de obrigações. Cada método devolve {@code null} quando o filtro não foi informado, e
 * {@link #doFiltro} combina com AND apenas os informados (nenhum informado = todas as obrigações). Empresa e
 * responsável são comparados pela chave estrangeira, sem join.
 */
final class ObrigacaoSpecs {

    private ObrigacaoSpecs() {
    }

    static Specification<Obrigacao> doFiltro(ObrigacaoFiltro filtro) {
        return Specification.allOf(Stream.of(
                        tituloContem(filtro.titulo()),
                        descricaoContem(filtro.descricao()),
                        vencimentoDesde(filtro.dataVencimentoDe()),
                        vencimentoAte(filtro.dataVencimentoAte()),
                        status(filtro.status()),
                        empresa(filtro.empresaId()),
                        responsavel(filtro.responsavelId()),
                        criadoDesde(filtro.criadoEmDe()),
                        criadoAte(filtro.criadoEmAte()))
                .filter(Objects::nonNull)
                .toList());
    }

    static Specification<Obrigacao> tituloContem(String titulo) {
        return Criterios.vazio(titulo) ? null : (raiz, consulta, cb) ->
                cb.like(cb.lower(raiz.get("titulo")), Criterios.padraoContem(titulo), Criterios.ESCAPE);
    }

    static Specification<Obrigacao> descricaoContem(String descricao) {
        return Criterios.vazio(descricao) ? null : (raiz, consulta, cb) ->
                cb.like(cb.lower(raiz.get("descricao")), Criterios.padraoContem(descricao), Criterios.ESCAPE);
    }

    static Specification<Obrigacao> vencimentoDesde(LocalDate data) {
        return data == null ? null : (raiz, consulta, cb) ->
                cb.greaterThanOrEqualTo(raiz.get("dataVencimento"), data);
    }

    static Specification<Obrigacao> vencimentoAte(LocalDate data) {
        return data == null ? null : (raiz, consulta, cb) -> cb.lessThanOrEqualTo(raiz.get("dataVencimento"), data);
    }

    static Specification<Obrigacao> status(StatusObrigacao status) {
        return status == null ? null : (raiz, consulta, cb) -> cb.equal(raiz.get("status"), status);
    }

    static Specification<Obrigacao> empresa(Long empresaId) {
        return empresaId == null ? null : (raiz, consulta, cb) ->
                cb.equal(raiz.get("empresa").get("id"), empresaId);
    }

    static Specification<Obrigacao> responsavel(Long responsavelId) {
        return responsavelId == null ? null : (raiz, consulta, cb) ->
                cb.equal(raiz.get("responsavel").get("id"), responsavelId);
    }

    static Specification<Obrigacao> criadoDesde(LocalDate data) {
        return data == null ? null : (raiz, consulta, cb) ->
                cb.greaterThanOrEqualTo(raiz.get("criadoEm"), Criterios.inicioDoDia(data));
    }

    static Specification<Obrigacao> criadoAte(LocalDate data) {
        return data == null ? null : (raiz, consulta, cb) ->
                cb.lessThan(raiz.get("criadoEm"), Criterios.inicioDoDiaSeguinte(data));
    }
}
